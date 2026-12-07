# AGENTS.md — VELORA Common

Guidance for AI coding and review agents working in `velora-common`.

## Repository Purpose

`velora-common` is a Java 17 Maven multi-module shared library ecosystem published to GitHub Packages (`com.velora`). It is **not** a Spring Boot application or microservice.

## Module Boundaries

- `velora-common-bom`: centralizes versions of VELORA Common artifacts only. Never import Spring Boot BOM or force third-party versions (Jackson, Spring, Jakarta Validation, Lombok).
- `velora-common-core`: framework-independent foundation (`HttpException`, `ErrorDetail`, `StringUtils`). Must not depend on Spring, Jackson, Servlet API, or persistence frameworks.
- `velora-common-web`: HTTP response contracts (`ApiResponse`, `ErrorResponse`, `ApiError`, `Pagination` hierarchy). Depends on `core`; `jackson-annotations` is `provided`.
- `velora-common-validation`: Jakarta Validation abstractions (`ViolationMapper`, `DefaultViolationMapper`). Depends on `core` and `jakarta.validation-api` (`provided`). Must not depend on `web`.
- `velora-common-web-mvc`: Spring MVC adapter (`GlobalExceptionHandler`, `ResponseFactory`, `TraceIdProvider`, `VeloraWebMvcAutoConfiguration`). Spring/Servlet/SLF4J are `provided`.

## Coding & API Rules

- Java 17 target. No `record`, no `sealed` / `permits`.
- Immutable value objects; Lombok is allowed (`provided` + `optional`).
- Use `java.util.Objects` for null/equality checks and `StringUtils` from `core` for string checks.
- The JSON response contract is public API: breaking field renames/removals or discriminator changes require a MAJOR version bump.
- Every public/protected API requires valid Javadoc (`doclint=all`, warnings fail the build).
- Compiler warnings (`-Xlint:all,-processing`) fail the build; do not suppress warnings indiscriminately.
- Format all Java files with Google Java Format (`./mvnw spotless:apply`).

## CI/CD & Safety Rules

- Development branches must follow `<type>/v<MAJOR.MINOR.PATCH>/<kebab-case>`.
- Never auto-increment versions, never overwrite published versions, never publish from PRs or development branches, and never auto-merge PRs.
- Never hardcode or log secrets, tokens, or API keys.
- Run `./mvnw clean verify` (and `python .github/scripts/test_validate_branch.py` when editing CI scripts) before finishing changes.
