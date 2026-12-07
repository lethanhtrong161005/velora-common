#!/usr/bin/env python3
"""Scans tracked text files for hardcoded credentials. Exit 1 when a likely secret is found.

Deliberately small and dependency-free; it complements (does not replace) GitHub secret scanning.
Suppress a reviewed false positive by adding 'secret-scan:allow' on the same line.
"""
import re
import subprocess
import sys

PATTERNS = {
    "GitHub token": re.compile(r"\b(ghp|gho|ghu|ghs|ghr)_[A-Za-z0-9]{30,}\b|\bgithub_pat_[A-Za-z0-9_]{50,}\b"),
    "AWS access key": re.compile(r"\bAKIA[0-9A-Z]{16}\b"),
    "Private key": re.compile(r"-----BEGIN (RSA |EC |OPENSSH |DSA |PGP )?PRIVATE KEY-----"),
    "OpenAI-style key": re.compile(r"\bsk-[A-Za-z0-9_-]{32,}\b"),
    "Hardcoded password/secret": re.compile(
        r"""(?i)\b(password|passwd|secret|api[_-]?key|token)\b\s*[:=]\s*["'][^"'${}\s]{8,}["']"""),
}
SKIP_SUFFIXES = (".png", ".jpg", ".jar", ".class", ".zip", ".gz")


def main() -> int:
    files = subprocess.run(["git", "ls-files"], capture_output=True, text=True, check=True).stdout.splitlines()
    hits = []
    for path in files:
        if path.endswith(SKIP_SUFFIXES) or path.endswith("scan_secrets.py"):
            continue
        try:
            with open(path, encoding="utf-8") as fh:
                for n, line in enumerate(fh, 1):
                    if "secret-scan:allow" in line:
                        continue
                    for name, rx in PATTERNS.items():
                        if rx.search(line):
                            hits.append(f"{path}:{n}: possible {name}")
        except (UnicodeDecodeError, OSError):
            continue
    if hits:
        print("Possible hardcoded secrets found:\n" + "\n".join(hits), file=sys.stderr)
        print("\nRemove the secret and rotate it. Use GitHub Secrets or environment variables.", file=sys.stderr)
        return 1
    print(f"OK: no hardcoded secrets detected in {len(files)} tracked files.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
