#!/usr/bin/env python3
"""Advisory AI code review for Pull Requests targeting main.

Reads the PR diff from the GitHub API, asks an OpenAI-compatible chat completions endpoint for
structured findings, and publishes ONE summary comment (updated in place; never an approval and
never a merge). Credentials come only from environment variables / GitHub Secrets.

Required env: GITHUB_TOKEN, GITHUB_REPOSITORY, PR_NUMBER, OPENAI_API_KEY
Optional env: OPENAI_MODEL (default gpt-4o-mini), OPENAI_BASE_URL (default https://api.openai.com/v1),
              AI_REVIEW_FAIL_ON (comma list of severities that fail the job; default CRITICAL;
              empty = never fail), AI_REVIEW_MAX_DIFF_CHARS (default 120000)
"""
import json
import os
import sys
import urllib.error
import urllib.request

SEVERITIES = ("CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO")
MARKER = "<!-- velora-ai-review -->"
REVIEWED_SUFFIXES = (".java", ".xml", ".yml", ".yaml", ".md", ".properties", ".imports")

SYSTEM_PROMPT = """You are a senior Java reviewer for the VELORA Common Maven multi-module library (Java 17).
Review ONLY the changed lines of the supplied unified diff (use surrounding context only when it is
directly relevant). Do not invent issues, do not report subjective preferences as defects, avoid
duplicates, and do not suggest large unrelated refactors.

Module boundaries to respect:
- velora-common-core: framework-independent (no Spring, Jackson, servlet or persistence types).
- velora-common-web: shared web response contracts; Jackson annotations only (provided scope).
- velora-common-validation: reusable Jakarta Validation components; depends only on core.
- velora-common-web-mvc: Spring MVC integrations. web and validation must not depend on each other.
Project rules: Lombok is allowed; no records/sealed types; value classes are immutable; the JSON
response contract is public API; no unnecessary abstractions (do not demand SOLID mechanically).

Checklist: A coding style, B clean code, C SOLID/OOP, D exception handling (no swallowed exceptions,
causes preserved), E API design (visibility, nullability, backward compatibility), F architecture,
G security (secrets, logging of credentials/PII, injection, unsafe data handling), H testing (missing
tests, edge cases, null handling), I documentation (Javadoc completeness/accuracy).

Severity: CRITICAL = critical security/severe correctness; HIGH = significant bug, breaking API change,
major architecture violation; MEDIUM = maintainability/design/reliability; LOW = minor style/readability;
INFO = optional recommendation.

Respond with a single JSON object:
{"summary": "<1-3 sentences>", "findings": [{"file": "...", "line": <int or null>, "severity":
"CRITICAL|HIGH|MEDIUM|LOW|INFO", "problem": "...", "reason": "...", "suggestion": "..."}]}
Use an empty findings list when nothing is wrong. Be concise."""


def http(method, url, headers, body=None):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(url, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=120) as resp:
            return resp.read().decode()
    except urllib.error.HTTPError as exc:
        detail = exc.read().decode(errors="replace")[:500]
        raise SystemExit(f"HTTP {exc.code} for {method} {url}: {detail}") from exc


def gh(method, path, body=None, accept="application/vnd.github+json"):
    headers = {
        "Authorization": f"Bearer {os.environ['GITHUB_TOKEN']}",
        "Accept": accept,
        "X-GitHub-Api-Version": "2022-11-28",
        "Content-Type": "application/json",
    }
    return http(method, f"https://api.github.com{path}", headers, body)


def filtered_diff(diff: str, limit: int) -> str:
    """Keeps only reviewable files (skips lockfiles, binaries, generated output) and truncates."""
    chunks, current = [], []
    for line in diff.splitlines(keepends=True):
        if line.startswith("diff --git ") and current:
            chunks.append("".join(current))
            current = []
        current.append(line)
    if current:
        chunks.append("".join(current))
    kept = [c for c in chunks if c.split("\n", 1)[0].strip().endswith(REVIEWED_SUFFIXES)]
    text = "".join(kept)
    if len(text) > limit:
        text = text[:limit] + "\n[diff truncated]\n"
    return text


def ask_model(diff: str) -> dict:
    base = os.environ.get("OPENAI_BASE_URL", "https://api.openai.com/v1").rstrip("/")
    payload = {
        "model": os.environ.get("OPENAI_MODEL", "gpt-4o-mini"),
        "temperature": 0.1,
        "response_format": {"type": "json_object"},
        "messages": [
            {"role": "system", "content": SYSTEM_PROMPT},
            {"role": "user", "content": "Review this Pull Request diff:\n\n" + diff},
        ],
    }
    headers = {
        "Authorization": f"Bearer {os.environ['OPENAI_API_KEY']}",
        "Content-Type": "application/json",
    }
    raw = http("POST", f"{base}/chat/completions", headers, payload)
    content = json.loads(raw)["choices"][0]["message"]["content"]
    return json.loads(content)


def normalize(result: dict) -> list:
    findings = []
    for f in result.get("findings", []):
        sev = str(f.get("severity", "INFO")).upper()
        if sev not in SEVERITIES:
            sev = "INFO"
        findings.append({**f, "severity": sev})
    findings.sort(key=lambda f: SEVERITIES.index(f["severity"]))
    return findings


def render(summary: str, findings: list, fail_on: set) -> str:
    lines = [MARKER, "## AI Code Review (advisory)", "",
             "_Automated suggestions only. This is not an approval; a human review is still required._", ""]
    if summary:
        lines += [summary, ""]
    blocking = [f for f in findings if f["severity"] in fail_on]
    optional = [f for f in findings if f["severity"] not in fail_on]
    if not findings:
        lines.append("No issues found in the changed code.")
    for title, group in (("Blocking findings", blocking), ("Optional improvements", optional)):
        if not group:
            continue
        lines += [f"### {title}", ""]
        for f in group:
            loc = f"`{f.get('file', '?')}" + (f":{f['line']}`" if f.get("line") else "`")
            lines += [f"- **{f['severity']}** {loc} - {f.get('problem', '')}",
                      f"  - Why: {f.get('reason', '')}",
                      f"  - Suggestion: {f.get('suggestion', '')}"]
        lines.append("")
    return "\n".join(lines)


def upsert_comment(repo: str, pr: str, body: str) -> None:
    existing = json.loads(gh("GET", f"/repos/{repo}/issues/{pr}/comments?per_page=100"))
    for c in existing:
        if MARKER in c.get("body", ""):
            gh("PATCH", f"/repos/{repo}/issues/comments/{c['id']}", {"body": body})
            return
    gh("POST", f"/repos/{repo}/issues/{pr}/comments", {"body": body})


def main() -> int:
    if not os.environ.get("OPENAI_API_KEY"):
        print("OPENAI_API_KEY is not available (secret not configured or fork PR); skipping AI review.")
        return 0
    repo, pr = os.environ["GITHUB_REPOSITORY"], os.environ["PR_NUMBER"]
    limit = int(os.environ.get("AI_REVIEW_MAX_DIFF_CHARS", "120000"))
    fail_on = {s.strip().upper() for s in os.environ.get("AI_REVIEW_FAIL_ON", "CRITICAL").split(",") if s.strip()}

    diff = filtered_diff(gh("GET", f"/repos/{repo}/pulls/{pr}", accept="application/vnd.github.diff"), limit)
    if not diff.strip():
        print("No reviewable changes in this Pull Request.")
        return 0

    result = ask_model(diff)
    findings = normalize(result)
    upsert_comment(repo, pr, render(str(result.get("summary", "")), findings, fail_on))
    blocking = [f for f in findings if f["severity"] in fail_on]
    print(f"AI review published: {len(findings)} finding(s), {len(blocking)} blocking.")
    return 1 if blocking else 0


if __name__ == "__main__":
    sys.exit(main())
