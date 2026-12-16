# Design: API-First REST Exposure using OpenAPI Generator

## Context
See `proposal.md` for motivation. Each agent (`agent-sentinel`, `agent-diagnostic`, `agent-remediation`) currently uses manually annotated JAX-RS resource classes (`SentinelResource`, `DiagnosticTaskResource`, `RemediationTaskResource`, `HeadlessApprovalResource`). In addition, `A2aRemediationClientAdapter` in `agent-diagnostic` uses raw `java.net.http.HttpClient` with manual `StringBuilder` JSON serialization to call `agent-remediation`.

The project adheres to strict Hexagonal / Onion Architecture verified by ArchUnit (`ArchitectureTest.java`). This design incorporates patterns from [api-first-workshop](https://github.com/alexandre-touret/api-first-workshop):
1. Build-time server JAX-RS interface generation via `openapi-generator-maven-plugin` (`jaxrs-spec` / `quarkus`).
2. Build-time type-safe REST client generation injected via `@RestClient` into outbound adapters (e.g., `EbayDiscounterAdapter` reference).

## Goals / Non-Goals

**Goals:**
- Provide a dedicated, standalone OpenAPI 3.0 specification file for each module under `src/main/resources/openapi/<agent>-api.yaml`.
- Configure `openapi-generator-maven-plugin` and `build-helper-maven-plugin` in each agent module's `pom.xml`.
- Generate JAX-RS interfaces (`interfaceOnly=true`, `returnResponse=true`) and typed DTOs into package paths complying with ArchUnit rules.
- Implement the generated API interfaces in existing resource classes while removing all redundant JAX-RS annotations (`@Path`, `@GET`, `@POST`, `@Consumes`, `@Produces`).
- Generate REST client interfaces for outbound inter-agent calls, and refactor `A2aRemediationClientAdapter` in `agent-diagnostic` to inject and use `@RestClient`.
- Guarantee zero regression across all existing unit, integration, and ArchUnit tests.

**Non-Goals:**
- Modifying domain layer entities or use case interfaces (pure domain remains completely unaffected).
- Modifying the underlying A2A protocol semantics or payload schemas.
- Changing any HTTP path, method, query parameter, or response status code.

## Decisions

### 1. One OpenAPI Spec per Module
Each agent module will own its standalone OpenAPI specification:
- `agent-sentinel/src/main/resources/openapi/sentinel-api.yaml`
- `agent-diagnostic/src/main/resources/openapi/diagnostic-api.yaml`
- `agent-remediation/src/main/resources/openapi/remediation-api.yaml`

*Rationale*: Each agent runs as an independent Quarkus service on a dedicated port (`8081`, `8082`, `8083`). Modular specs eliminate inter-module coupling and enable independent builds.

### 2. Inbound Server Generator Configuration (from `api-first-workshop`)
Each module's `pom.xml` configures `org.openapitools:openapi-generator-maven-plugin` (version `7.15.0`) with:
- `<generatorName>jaxrs-spec</generatorName>`
- `<library>quarkus</library>`
- `<output>${project.build.directory}/generated-sources/open-api-yaml</output>`
- `<configOptions>`:
  - `interfaceOnly=true`: Generates pure interfaces without stub method bodies.
  - `returnResponse=true`: Methods return `jakarta.ws.rs.core.Response` for full HTTP status/header control.
  - `useJakartaEe=true`: Generates `jakarta.ws.rs.*` and `jakarta.validation.*` for Quarkus 3.x.
  - `modelNameSuffix=Dto`: Differentiates generated DTOs from internal domain models.
  - `useMicroProfileOpenAPIAnnotations=true`: Adds SmallRye OpenAPI annotations to interfaces.
  - `useSwaggerAnnotations=false`: Suppresses legacy Swagger 1.x/2.x annotations.
  - `useBeanValidation=true`: Adds Jakarta validation annotations (`@Valid`, `@NotNull`).
- `build-helper-maven-plugin`: Adds `${project.build.directory}/generated-sources/open-api-yaml` as an additional source folder for compilation.

### 3. Outbound REST Client Generation with `@RestClient`
For outbound inter-agent calls from `agent-diagnostic` to `agent-remediation`:
- `agent-diagnostic` generates a MicroProfile / Quarkus REST client interface from `agent-remediation`'s contract (`remediation-api.yaml`) using OpenAPI Generator (or `quarkus-openapi-generator`).
- The generated client interface is annotated with `@RegisterRestClient` and resides in `infrastructure.adapter.outbound.a2a.client`.
- `A2aRemediationClientAdapter` injects the client:
  ```java
  @ApplicationScoped
  public final class A2aRemediationClientAdapter implements A2aRemediationDispatcherPort {
      private final RemediationTaskApi remediationClient;

      public A2aRemediationClientAdapter(@RestClient RemediationTaskApi remediationClient) {
          this.remediationClient = remediationClient;
      }
      ...
  }
  ```
- URL configuration in `agent-diagnostic/src/main/resources/application.properties`:
  ```properties
  quarkus.rest-client."info.touret.observabilityagent.diagnostic.infrastructure.adapter.outbound.a2a.client.RemediationTaskApi".url=${agent.remediation.url:http://localhost:8083}
  ```

### 4. Package Structure and ArchUnit Compliance
ArchUnit enforces:
```java
onionArchitecture()
    .domainModels("..domain.model..")
    .domainServices("..domain.(service|port|exception)..")
    .applicationServices("..application..")
    .adapter("rest", "..infrastructure.adapter.inbound.rest..")
    .adapter("a2a", "..infrastructure.adapter.(inbound|outbound).a2a..")
```
- Inbound generated artifacts:
  - `apiPackage`: `info.touret.observabilityagent.<module>.infrastructure.adapter.inbound.rest.api`
  - `modelPackage`: `info.touret.observabilityagent.<module>.infrastructure.adapter.inbound.rest.dto`
- Outbound client artifacts:
  - Reside strictly under `info.touret.observabilityagent.<module>.infrastructure.adapter.outbound.a2a..`.
This guarantees 0 ArchUnit violations.

### 5. Implementation Classes Clean-Up
Existing resource classes (`SentinelResource`, `DiagnosticTaskResource`, `RemediationTaskResource`, `HeadlessApprovalResource`):
- Retain CDI annotations (`@ApplicationScoped`).
- Retain constructor injection of inbound use cases.
- Implement generated API interfaces (`implements SentinelApi`, `implements DiagnosticApi`, etc.).
- Delete all JAX-RS annotations (`@Path`, `@GET`, `@POST`, `@Produces`, `@Consumes`, `@PathParam`, `@QueryParam`).
- Convert request handling to use typed DTOs, delegating cleanly to use cases.

## Risks / Trade-offs

- **[Risk] Multiple OpenAPI generator executions** → *Mitigation*: Separate execution IDs (`generate-server`, `generate-client`) with distinct output directories and package names keep generated sources clean and collision-free.
- **[Risk] DTO mapping overhead** → *Mitigation*: DTOs are mapped inside the adapters; domain layers remain completely framework-free.
