# Proposal: API-First REST Exposure using OpenAPI Generator

## Why
Currently, REST resource endpoints across `agent-sentinel`, `agent-diagnostic`, and `agent-remediation` are written with manual JAX-RS annotations (`@Path`, `@GET`, `@POST`, etc.) and some untyped maps, causing potential drift between documented OpenAPI contracts and actual Java implementations. Furthermore, outbound inter-agent HTTP calls (e.g. `agent-diagnostic` dispatching tasks to `agent-remediation`) rely on raw `java.net.http.HttpClient` with manual JSON string concatenation.

Adopting an API-first approach ensures that:
1. All exposed endpoints are formally declared first in standalone OpenAPI specifications.
2. Inbound JAX-RS interfaces and typed DTOs are generated automatically at build time, with resource adapters implementing these interfaces and eliminating redundant JAX-RS annotations.
3. Outbound inter-agent communication uses type-safe REST client interfaces generated from OpenAPI contracts and injected with `@RestClient`.

## What Changes
- Add dedicated OpenAPI 3.0 specification files for each agent module (`src/main/resources/openapi/<agent>-api.yaml`).
- Configure `openapi-generator-maven-plugin` (with `jaxrs-spec` generator and `quarkus` library) and `build-helper-maven-plugin` in each agent POM (`agent-sentinel`, `agent-diagnostic`, `agent-remediation`).
- Configure REST client generation (using `quarkus-openapi-generator` or client generator executions) to produce `@RegisterRestClient` interfaces.
- Generate typed DTOs and JAX-RS interfaces (`interfaceOnly=true`, `returnResponse=true`, `useJakartaEe=true`, `modelNameSuffix=Dto`).
- Refactor existing inbound REST resource classes (`SentinelResource`, `DiagnosticTaskResource`, `RemediationTaskResource`, `HeadlessApprovalResource`) to implement the generated API interfaces and remove all manual JAX-RS annotations (`@Path`, `@GET`, `@POST`, `@Consumes`, `@Produces`, etc.).
- Refactor outbound HTTP client adapters (specifically `A2aRemediationClientAdapter` in `agent-diagnostic`) to inject and use `@RestClient`, replacing raw `HttpClient` and manual JSON serialization.
- Maintain strict Hexagonal/Onion Architecture and verify all ArchUnit architecture tests continue to pass with zero violations.

## Capabilities

### Modified Capabilities
- `incident-response-mesh`: Adds requirements for API-first OpenAPI contract specification, build-time JAX-RS interface generation, and type-safe outbound REST client generation using `@RestClient`.

## Impact
- **Modules**: `agent-sentinel/pom.xml`, `agent-diagnostic/pom.xml`, `agent-remediation/pom.xml`.
- **Contracts**: Standalone per-agent OpenAPI specifications in `agent-*/src/main/resources/openapi/`.
- **Adapters**:
  - Inbound REST adapters implement generated interfaces and drop redundant JAX-RS routing annotations.
  - Outbound A2A adapters inject and invoke generated `@RestClient` client proxies.
- **Build**: Generated source directories added to Maven compilation lifecycle via `build-helper-maven-plugin`.
