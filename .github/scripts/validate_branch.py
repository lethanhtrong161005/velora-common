#!/usr/bin/env python3
"""Validates VELORA Common branch names and Maven release version consistency.

Sub-commands:
  branch   --branch NAME [--root DIR]   Validate '<type>/v<version>/<description>' and,
                                        unless the type is 'docs', that <version> equals
                                        the Maven release version.
  versions [--root DIR]                 Validate that every POM declares one consistent
                                        release version (no SNAPSHOT, valid SemVer).
  version  [--root DIR]                 Print the root release version.

Exit code 0 on success, 1 on validation failure, 2 on usage/IO errors.
"""
import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ALLOWED_TYPES = ("feature", "fix", "hotfix", "breaking", "refactor", "chore", "docs")
VERSION_EXEMPT_TYPES = ("docs",)

SEMVER = r"(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)"
KEBAB = r"[a-z0-9]+(-[a-z0-9]+)*"
BRANCH_RE = re.compile(rf"^(?P<type>[a-z]+)/v(?P<version>{SEMVER})/(?P<desc>{KEBAB})$")
SEMVER_RE = re.compile(rf"^{SEMVER}$")
POM_NS = {"m": "http://maven.apache.org/POM/4.0.0"}
EXAMPLE = "fix/v1.0.3/api-response-null-handling"


class ValidationError(Exception):
    """A rule violation with an actionable message."""


def fail_branch(actual: str, reason: str) -> ValidationError:
    return ValidationError(
        "Branch validation failed.\n\n"
        f"Expected:\n<type>/v<MAJOR.MINOR.PATCH>/<kebab-case-description>  (e.g. {EXAMPLE})\n\n"
        f"Actual:\n{actual}\n\n"
        f"Reason:\n{reason}"
    )


def parse_branch(branch: str):
    """Returns (type, version, description) or raises ValidationError."""
    parts = branch.split("/")
    if len(parts) < 3:
        if len(parts) == 2 and re.fullmatch(rf"v{SEMVER}", parts[1]):
            raise fail_branch(branch, "Missing description segment.")
        raise fail_branch(branch, "Missing version segment (expected 'v<MAJOR.MINOR.PATCH>' as second segment).")
    if len(parts) > 3:
        raise fail_branch(branch, "Too many '/' segments; use exactly <type>/v<version>/<description>.")

    btype, vseg, desc = parts
    if not re.fullmatch(r"[a-z]+", btype):
        raise fail_branch(branch, f"Type '{btype}' must be lowercase letters only.")
    if btype not in ALLOWED_TYPES:
        raise fail_branch(branch, f"Type '{btype}' is not allowed. Allowed types: {', '.join(ALLOWED_TYPES)}.")
    if not vseg.startswith("v"):
        raise fail_branch(branch, f"Version segment '{vseg}' must start with 'v' (e.g. v1.0.3).")
    if not re.fullmatch(SEMVER, vseg[1:]):
        raise fail_branch(branch, f"Version '{vseg[1:]}' is not valid Semantic Versioning MAJOR.MINOR.PATCH (e.g. 1.0.3).")
    if not re.fullmatch(KEBAB, desc):
        raise fail_branch(branch, f"Description '{desc}' must be lowercase kebab-case (a-z, 0-9, single '-' separators; no spaces, underscores or uppercase).")

    m = BRANCH_RE.match(branch)
    assert m, "internal: parsed branch must match BRANCH_RE"
    return m.group("type"), m.group("version"), m.group("desc")


def _pom(path: Path) -> ET.Element:
    try:
        return ET.parse(path).getroot()
    except (OSError, ET.ParseError) as exc:
        raise SystemExit(f"error: cannot read {path}: {exc}") from exc


def _text(root: ET.Element, xpath: str):
    node = root.find(xpath, POM_NS)
    return node.text.strip() if node is not None and node.text else None


def collect_versions(root_dir: Path) -> dict:
    """Maps each POM path (relative) to the version it declares for itself or its parent."""
    root_pom = root_dir / "pom.xml"
    root = _pom(root_pom)
    versions = {"pom.xml": _text(root, "m:version")}
    for module in root.findall("m:modules/m:module", POM_NS):
        rel = f"{module.text.strip()}/pom.xml"
        mod = _pom(root_dir / rel)
        own = _text(mod, "m:version")
        parent = _text(mod, "m:parent/m:version")
        # Modules normally inherit; record both declarations when present.
        if parent is not None:
            versions[f"{rel} (parent)"] = parent
        if own is not None:
            versions[f"{rel} (own)"] = own
    return versions


def release_version(root_dir: Path) -> str:
    version = collect_versions(root_dir).get("pom.xml")
    if not version:
        raise ValidationError("Maven version check failed.\n\nReason:\nRoot pom.xml does not declare <version>.")
    return version


def check_versions(root_dir: Path) -> str:
    versions = collect_versions(root_dir)
    root_version = versions.get("pom.xml")
    problems = []
    if not root_version:
        problems.append("Root pom.xml does not declare <version>.")
    else:
        if not SEMVER_RE.match(root_version):
            problems.append(f"Root version '{root_version}' must be a release MAJOR.MINOR.PATCH (no SNAPSHOT/qualifier).")
        for where, v in versions.items():
            if v != root_version:
                problems.append(f"{where} declares '{v}' but root pom.xml declares '{root_version}'.")
        # BOM must use ${project.version} (or the same literal) for VELORA artifacts.
        bom = _pom(root_dir / "velora-common-bom" / "pom.xml")
        for dep in bom.findall("m:dependencyManagement/m:dependencies/m:dependency", POM_NS):
            if _text(dep, "m:groupId") == "com.velora":
                dv = _text(dep, "m:version")
                if dv not in ("${project.version}", root_version):
                    art = _text(dep, "m:artifactId")
                    problems.append(f"BOM manages {art} at '{dv}'; expected '${{project.version}}' or '{root_version}'.")
    if problems:
        raise ValidationError(
            "Maven version consistency failed.\n\nReason:\n" + "\n".join(f"- {p}" for p in problems)
        )
    return root_version


def check_branch(branch: str, root_dir: Path) -> str:
    btype, bversion, _ = parse_branch(branch)
    maven_version = check_versions(root_dir)
    if btype in VERSION_EXEMPT_TYPES:
        return (f"OK: '{branch}' is valid. Type '{btype}' is documentation-only; "
                f"branch version {bversion} is not required to match Maven version {maven_version}.")
    if bversion != maven_version:
        raise fail_branch(
            branch,
            f"Branch version {bversion} does not match the Maven release version {maven_version} "
            f"declared in pom.xml. Update the POM versions to {bversion} in this Pull Request "
            f"(root, BOM and all modules), or rename the branch to v{maven_version}.",
        )
    return f"OK: '{branch}' is valid and matches Maven release version {maven_version}."


def main(argv=None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="cmd", required=True)
    for name in ("branch", "versions", "version"):
        p = sub.add_parser(name)
        p.add_argument("--root", default=".", help="repository root (default: .)")
        if name == "branch":
            p.add_argument("--branch", required=True)
    args = parser.parse_args(argv)
    root = Path(args.root)
    try:
        if args.cmd == "branch":
            print(check_branch(args.branch, root))
        elif args.cmd == "versions":
            print(f"OK: all POMs declare release version {check_versions(root)}.")
        else:
            print(release_version(root))
    except ValidationError as exc:
        print(str(exc), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
