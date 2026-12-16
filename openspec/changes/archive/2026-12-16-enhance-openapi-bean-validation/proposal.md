# Proposal: Enhance API-First Approach with OpenAPI Constraints, Examples, and Vacuum Linting

## Why
Currently, several inbound REST adapter resources perform manual parameter checks and construct manual HTTP 400 error responses:
```java
if (request == null || request.getLogMessage() == null) {
    return Response.status(Response.Status.BAD_REQUEST).entity(Map.of("error", "logMessage must not be null")).build();
}
```
This introduces boilerplate into adapter implementations and duplicates contract validation. In an API-first architecture, input validation rules (`required`, `minLength`, `maxLength`, `minimum`, `maximum`, `pattern`) must be declared directly in the OpenAPI specification. The generator automatically applies Jakarta Bean Validation annotations (`@NotNull`, `@Size`, `@Min`, `@Max`, `@Valid`) to the generated interfaces and DTOs, and Quarkus validates payloads automatically on the server side prior to adapter execution.

Furthermore, OpenAPI contracts must be high-quality and self-documenting, providing representative `example` blocks, clear component and parameter descriptions, server definitions, and passing validation with `vacuum` with zero critical or high-severity errors.

## What Changes
- **Enrich OpenAPI Specifications with Constraints & Examples**:
  - In `sentinel-api.yaml`, `diagnostic-api.yaml`, and `remediation-api.yaml`:
    - Add explicit validation constraints (`required`, `minLength`, `minimum`, `maximum`).
    - Add representative `example` blocks for all schemas, request bodies, and responses.
    - Add `description` fields on all schema components, operations, and parameters.
    - Declare top-level `servers` and `tags` definitions to ensure OpenAPI standard compliance.
- **Contract Quality Validation with Vacuum**:
  - Lint all OpenAPI specifications using `vacuum lint`.
  - Fix all critical and high-severity violations (such as missing examples, missing component descriptions, undefined tags, missing server URLs).
- **Remove Manual Adapter Validation**:
  - Remove manual `if (request == null || ...)` null checks and custom BAD_REQUEST response builders from `SentinelResource`, `DiagnosticTaskResource`, and `RemediationTaskResource`.
  - Rely on Quarkus Bean Validation (`quarkus-hibernate-validator`) to automatically intercept invalid requests and return standard 400 Bad Request responses.
- **Architectural Guardrails**:
  - Ensure ArchUnit rules continue to pass with zero violations.

## Capabilities

### Modified Capabilities
- `incident-response-mesh`: Modifies requirement `API-First Contract Specification and Resource Generation` to mandate that input validation constraints and schema examples reside in OpenAPI contracts, that contracts pass `vacuum` linting without critical/high errors, and that validation is enforced via automated server-side Bean Validation without manual checks in adapter methods.

## Impact
- **OpenAPI Specs**: `agent-sentinel/src/main/resources/openapi/sentinel-api.yaml`, `agent-diagnostic/src/main/resources/openapi/diagnostic-api.yaml`, `agent-remediation/src/main/resources/openapi/remediation-api.yaml`, and `agent-diagnostic/src/main/resources/openapi-client/remediation-api.yaml`.
- **Inbound Adapters**: `SentinelResource`, `DiagnosticTaskResource`, `RemediationTaskResource`.
- **Linter**: `vacuum` CLI.
- **Tests**: Integration tests validating automated HTTP 400 responses on invalid payloads.
