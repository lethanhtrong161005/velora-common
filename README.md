# velora-common

Reusable Java 17 libraries for the VELORA microservices platform, published to GitHub Packages. This is a library repository, not a Spring Boot application.

## Modules

| Module | Responsibility |
| --- | --- |
| `velora-common-bom` | Manages versions of all VELORA Common artifacts. Adds no dependencies. |
| `velora-common-core` | No dependencies. `HttpException`, `ErrorDetail`, `StringUtils`. |
| `velora-common-web` | Response contract (`ApiResponse`, `ErrorResponse`, pagination). `jackson-annotations` is `provided`. |
| `velora-common-validation` | `ViolationMapper` / `DefaultViolationMapper`: Jakarta violations to `ErrorDetail`. `jakarta.validation-api` is `provided`. |

| `velora-common-web-mvc` | Spring MVC adapter: `GlobalExceptionHandler`, `TraceIdProvider`/`MdcTraceIdProvider`, `ResponseFactory`, auto-configuration. Spring, Servlet API and SLF4J are `provided`. |

```mermaid
flowchart LR
    webmvc[web-mvc] --> web
    webmvc --> validation
    web --> core
    validation --> core
```

### Spring MVC adapter

Add `velora-common-web-mvc`; no handler code is needed in the service. Auto-configuration (servlet apps only) registers default beans with `@ConditionalOnMissingBean`; set `velora.web.exception-handler.enabled=false` to disable the handler. The handler has the lowest precedence, so a service's own `@RestControllerAdvice` wins.

| Exception | Status | `errors` |
| --- | --- | --- |
| `HttpException` | `getStatusCode()` | its own errors |
| `MethodArgumentNotValidException`, `BindException` | 400 | one per field error, sorted by field then message |
| `ConstraintViolationException` | 400 | `ViolationMapper` result |
| `HttpMessageNotReadableException` | 400 | `Malformed request body.` |
| `MissingServletRequestParameterException`, `MethodArgumentTypeMismatchException` | 400 | `Invalid request parameter.` (`field` = parameter name) |
| `HttpRequestMethodNotSupportedException` | 405 | `Method not allowed.` |
| `NoResourceFoundException` | 404 | `Resource not found.` |
| other `Exception` | 500 | `Internal server error.` (logged, never leaked) |

`path` is the request URI without query; `traceId` is read from MDC key `traceId` and omitted when absent. Controllers return `ResponseEntity` instances via static `ResponseFactory` methods (`ok`, `created`, `accepted`, `noContent`, `status`, and `page` with offset/cursor overloads), for example `ResponseFactory.ok("Done.", data)`. Spring Security filter errors and WebFlux are out of scope. The module is compiled against Spring Boot 3.5.16 (same as existing VELORA services), which is never imported into the exported BOM.

`web` and `validation` never depend on each other. The root POM (parent) holds build config; the BOM holds versions. Consumers do not inherit the parent.

## Requirements

Java 17, Maven 3.9+, Jakarta namespaces (Spring Boot 3.x). Jackson and Jakarta Validation versions are **not** managed by the BOM: consumers keep the versions from their own Spring Boot BOM (built against jackson-annotations 2.17.x, jakarta.validation-api 3.0.x).

## Build

Use the included Maven Wrapper (`.\mvnw.cmd` on Windows PowerShell, `./mvnw` on Git Bash / Linux / macOS) or a local Maven installation:

```
.\mvnw.cmd clean verify
.\mvnw.cmd clean install     # local install
.\mvnw.cmd javadoc:javadoc
```

## GitHub Packages

Required token scopes: `write:packages`, `read:packages`. The repository is private, so consumers need package read permission.

`%USERPROFILE%\.m2\settings.xml` (Maven 3.10+):

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.3.0"
          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
          xsi:schemaLocation="http://maven.apache.org/SETTINGS/1.3.0 https://maven.apache.org/xsd/settings-1.3.0.xsd">
  <servers>
    <server>
      <id>github</id>
      <username>YOUR_GITHUB_USERNAME</username>
      <password>${env.GITHUB_TOKEN}</password>
      <repositoryOrigins>
        <repositoryOrigin>https://maven.pkg.github.com</repositoryOrigin>
      </repositoryOrigins>
    </server>
  </servers>
</settings>
```

> Note for Maven 3.10+: GitHub Packages returns HTTP 422 when Maven probes `/.meta/prefixes.txt`. `.mvn/maven.config` disables prefix auto-discovery (`-Daether.remoteRepositoryFilter.prefixes=false`); add the same file to consuming repositories using Maven 3.10+.

Set the token — PowerShell: `$env:GITHUB_TOKEN = "ghp_..."`; Git Bash: `export GITHUB_TOKEN=ghp_...`. Never commit credentials.

Publish: `.\mvnw.cmd clean deploy` (or `./mvnw clean deploy`).

Consumers also need a `<repository>` with id `github` and url `https://maven.pkg.github.com/lethanhtrong161005/velora-common`.

## Consuming

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>com.velora</groupId>
      <artifactId>velora-common-bom</artifactId>
      <version>${velora-common.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <dependency><groupId>com.velora</groupId><artifactId>velora-common-core</artifactId></dependency>
  <dependency><groupId>com.velora</groupId><artifactId>velora-common-web</artifactId></dependency>
  <dependency><groupId>com.velora</groupId><artifactId>velora-common-validation</artifactId></dependency>
  <dependency><groupId>com.velora</groupId><artifactId>velora-common-web-mvc</artifactId></dependency>
</dependencies>
```

## Versioning and release

Semantic Versioning, one version for all modules, starting at `1.0.0`. The current release version is `1.0.1`. The JSON contract is public API: removing/renaming a field or changing discriminator values is MAJOR; adding an optional field is MINOR. Release: increment the version (`mvn versions:set`), run `mvn clean verify`, tag `vX.Y.Z`, then run `mvn clean deploy`. GitHub Packages does not allow redeploying an already-published version; if deploy returns HTTP 409, increment the version and deploy again. No `LATEST`, `RELEASE` or ranges.

## HttpException

```java
throw new HttpException(401, "Invalid username or password.");
throw new HttpException(409, "email", "Email already exists.");
throw new HttpException(400, List.of(new ErrorDetail("email", "Email is invalid.")));
```

Status must be 400–599. Every error response comes from an `HttpException`: validation failures become `new HttpException(400, mapper.map(violations))`, unexpected failures `new HttpException(500, "Internal server error.")`. The adapter replies with `ex.getStatusCode()` and `ErrorResponse.of(ex, path, traceId)`.

`path`, `traceId` and `time` are populated by `velora-common-web-mvc` (or another service-side adapter); `velora-common-web` never reads request or tracing context. `time` is an `Instant`; consumers must serialize it as ISO-8601 (Spring Boot does by default).

## API response contract

Two shapes, discriminated by `success`. The HTTP status carries the semantics and is not repeated in the body.

- Success: `message` (plain string), `data` (object, or array for lists; no `content` wrapper; empty list is `[]`), optional top-level `pagination`; never `errors`.
- Error: `errors` with at least one item (`field` omitted when not tied to a field, `message`); never `message`. Clients display `errors[0].message`. Order is deterministic.
- `page` is 1-based (`page` + `limit`). Cursors are opaque; cursor pagination has no totals and writes `previousCursor: null`.

```json
{ "success": true, "message": "User retrieved successfully.",
  "data": { "id": "3fa8...", "username": "john.doe" },
  "path": "/api/v1/users/3fa8...", "traceId": "a1b2...", "time": "2026-09-19T13:05:00Z" }
```
```json
{ "success": true, "message": "Users retrieved successfully.",
  "data": [ { "id": "3fa8...", "username": "john.doe" } ],
  "pagination": { "type": "OFFSET", "page": 1, "limit": 10, "totalItems": 45, "totalPages": 5, "hasNext": true, "hasPrevious": false },
  "path": "/api/v1/users", "traceId": "a1b2...", "time": "2026-09-19T13:05:00Z" }
```
```json
{ "success": true, "message": "Users retrieved successfully.",
  "data": [ { "id": "3fa8...", "username": "john.doe" } ],
  "pagination": { "type": "CURSOR", "limit": 10, "nextCursor": "eyJpZCI6IjEyMyJ9", "previousCursor": null, "hasNext": true },
  "path": "/api/v1/users", "traceId": "a1b2...", "time": "2026-09-19T13:05:00Z" }
```
```json
{ "success": false,
  "errors": [ { "field": "email", "message": "Email is invalid." }, { "field": "password", "message": "Password is invalid." } ],
  "path": "/api/v1/users", "traceId": "a1b2...", "time": "2026-09-19T13:05:00Z" }
```
```json
{ "success": false, "errors": [ { "message": "Invalid username or password." } ],
  "path": "/api/v1/auth/login", "traceId": "a1b2...", "time": "2026-09-19T13:05:00Z" }
```

## Client guidance (TypeScript)

```ts
interface ApiError { field?: string; message: string }
interface OffsetPagination { type: 'OFFSET'; page: number; limit: number; totalItems: number; totalPages: number; hasNext: boolean; hasPrevious: boolean }
interface CursorPagination { type: 'CURSOR'; limit: number; nextCursor: string | null; previousCursor: string | null; hasNext: boolean }
interface SuccessResponse<T> {
  success: true; message: string; data: T;
  pagination?: OffsetPagination | CursorPagination;
  path: string; traceId: string; time: string;
}
interface ErrorResponse {
  success: false;
  errors: [ApiError, ...ApiError[]];
  path: string; traceId: string; time: string;
}
type ApiResponse<T> = SuccessResponse<T> | ErrorResponse;

if (!res.success) toast(res.errors[0].message);
```
