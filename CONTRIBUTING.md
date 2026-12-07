# Contributing to velora-common

`velora-common` is a shared Java 17 Maven multi-module library published to GitHub Packages. Changes affect multiple VELORA microservices, so every Pull Request targeting `main` passes through deterministic CI quality gates and an advisory AI code review before human approval.

## Java Coding Conventions

- **Target:** Java 17 (`--release 17`, UTF-8).
- **Formatting:** Google Java Format (managed by Spotless, `google-java-format 1.28.0`), unused imports removed, standard import order.
- **Types:** Plain classes, abstract classes, interfaces and enums. Do **not** use `record` or `sealed` / `permits`.
- **Immutability:** Response, error and pagination value classes are immutable (`private final` fields, constructor validation, no setters). Lombok (`@Getter`, `@EqualsAndHashCode`, `@ToString`, `@RequiredArgsConstructor`, `@Slf4j`) is allowed with `<scope>provided</scope>` and `<optional>true</optional>`.
- **Null & string checks:** Prefer `java.util.Objects` (`Objects.isNull`, `Objects.equals`, `Objects.requireNonNull*`) and `com.velora.common.core.util.StringUtils`.
- **Module boundaries:**
  - `velora-common-core`: zero framework dependencies.
  - `velora-common-web`: response contracts only; `jackson-annotations` is `provided`.
  - `velora-common-validation`: Jakarta Validation only; depends on `core`. Must not depend on `web`.
  - `velora-common-web-mvc`: Spring MVC adapter; Spring/Servlet/SLF4J are `provided`.
- **Javadoc:** All public and protected APIs must have accurate Javadoc (`-Xdoclint:all` with warnings treated as errors). Compiler warnings (`-Xlint:all,-processing`) also fail the build.

## Local Commands

Run these before committing (use `./mvnw` on Git Bash / Linux / macOS):

```powershell
# Format all Java files (Google Java Format)
.\mvnw.cmd spotless:apply

# Check formatting without modifying files
.\mvnw.cmd spotless:check

# Full local verification (enforcer, compile, unit tests, Javadoc, spotless:check)
.\mvnw.cmd clean verify

# Validate branch name and POM version consistency
python .github/scripts/validate_branch.py branch --branch fix/v1.0.3/my-fix
python .github/scripts/validate_branch.py versions

# Scan tracked files for accidental hardcoded secrets
python .github/scripts/scan_secrets.py
```

## Branch Naming & Pull Request Workflow

1. Create a branch from `main` using `<type>/v<MAJOR.MINOR.PATCH>/<kebab-case-description>`:
   - Allowed types: `feature`, `fix`, `hotfix`, `breaking`, `refactor`, `chore`, `docs`.
   - Example: `git switch -c fix/v1.0.3/api-response-null-handling`.
2. Explicitly update the Maven release version across the root POM, BOM and module parents (except `docs/*` branches, which do not require a release):
   ```powershell
   .\mvnw.cmd versions:set -DnewVersion=1.0.3 -DgenerateBackupPoms=false
   ```
3. Format and verify locally (`.\mvnw.cmd spotless:apply` then `.\mvnw.cmd clean verify`).
4. Open a Pull Request targeting `main`.
   - Pull Requests **never** publish packages and **never** auto-merge.
   - All deterministic CI checks must pass, AI review findings should be checked, and a human reviewer must approve before merge.
5. After merge to `main`, `.github/workflows/publish.yml` verifies version consistency, refuses to overwrite existing `v<version>` tags, deploys to GitHub Packages, and creates the release tag.

## Quality Gates

Every Pull Request targeting `main` runs:

1. **Branch & version check** (`validate-branch` in `.github/workflows/ci.yml`): validates branch naming, SemVer, kebab-case, POM version consistency, and branch-to-POM version match.
2. **Formatting check** (`format`): runs `./mvnw spotless:check` (fails on unformatted code; CI never silently reformats).
3. **Build, test & Javadoc** (`build`): runs `./mvnw clean verify` — Enforcer rules (Java 17+, Maven 3.9+, no duplicate POM dependencies, dependency convergence), `javac` with `-Xlint:all,-processing` and `-Werror`, Surefire unit tests (no integration tests exist currently), Javadoc with `doclint=all` and `failOnWarnings=true`, and Spotless check.
4. **Security** (`security`): runs `.github/scripts/scan_secrets.py` and `actions/dependency-review-action` (fails on newly introduced `high`+ vulnerabilities).
5. **AI Code Review** (`.github/workflows/ai-review.yml`): advisory PR diff review posted as a single updated PR comment.

## AI Code Review Behavior and Limitations

- Powered by `.github/scripts/ai_review.py` against an OpenAI-compatible Chat Completions API using the `OPENAI_API_KEY` repository secret (optional repository variables: `AI_REVIEW_MODEL` default `gpt-4o-mini`, `AI_REVIEW_BASE_URL` default `https://api.openai.com/v1`).
- Runs on `pull_request` (never `pull_request_target`) and **skips fork Pull Requests** so secrets are never exposed to untrusted code. If `OPENAI_API_KEY` is not configured, the job skips cleanly.
- Classifies findings as `CRITICAL`, `HIGH`, `MEDIUM`, `LOW`, or `INFO`. Only `CRITICAL` findings fail the job; `LOW`/`INFO`/`MEDIUM`/`HIGH` never block merging.
- **Limitations:** AI review is advisory only. It never approves or merges PRs, may miss cross-file runtime behavior, and truncates very large diffs (`120,000` chars). Human review remains mandatory for all significant changes.
- If your GitHub plan includes **GitHub Copilot Code Review**, you may also enable it in repository settings; it complements the deterministic CI gates.

## Recommended `main` Branch Protection (Manual Setup)

Configure manually in GitHub under **Settings → Branches → Branch protection rules → Add rule** (or **Settings → Rules → Rulesets**) for `main`:

1. Enable **Require a pull request before merging** (require at least 1 human approval for team repositories; dismiss stale approvals on new pushes).
2. Enable **Require status checks to pass before merging** and select the deterministic CI jobs:
   - `Branch name and release version`
   - `Java formatting (Google Java Format)`
   - `Compile, test, Javadoc, dependency rules`
   - `Secret scan and dependency review`
   *(Keep `AI PR Code Review (advisory)` optional unless you explicitly want `CRITICAL` AI findings to block merge.)*
3. Enable **Require conversation resolution before merging**.
4. Disable **Allow force pushes** and **Allow deletions**; restrict direct pushes to `main`.
5. Under **Settings → Code security**, enable **Dependency graph** (required for `dependency-review-action`) and **Secret scanning**.
6. Under **Settings → Secrets and variables → Actions**, add `OPENAI_API_KEY` to enable the AI review workflow.
7. Under **Settings → Actions → General**, set Workflow permissions to **Read and write** so `publish.yml` can push release tags.

## Resolving Common CI Failures

| Failed Check | How to Fix |
| --- | --- |
| `Branch name and release version` | Rename the branch to `<type>/v<MAJOR.MINOR.PATCH>/<kebab-case>` or update all POM versions to match the branch version. |
| `Java formatting (Google Java Format)` | Run `.\mvnw.cmd spotless:apply` (or `./mvnw spotless:apply`), review the diff, and commit. |
| `Compile, test, Javadoc, dependency rules` | Fix compiler warnings (`-Xlint:all`), failing Surefire tests, Javadoc warnings (`doclint=all`), or duplicate/divergent dependencies reported by Maven Enforcer. |
| `Secret scan and dependency review` | Remove hardcoded credentials and rotate them immediately; replace or upgrade vulnerable dependencies introduced in the PR. |
| `AI PR Code Review (advisory)` | Address any `CRITICAL` findings and review optional suggestions; respond to review comments before merge. |
