# Design: Enhance API-First Approach with OpenAPI Constraints, Examples, and Vacuum Linting

## Context
See `proposal.md` for motivation. Inbound resource classes (`SentinelResource`, `DiagnosticTaskResource`, `RemediationTaskResource`) implement OpenAPI-generated interfaces but retain manual null/validation checks (e.g. `if (request == null || request.getLogMessage() == null)`).

Each module already has `io.quarkus:quarkus-hibernate-validator` and `openapi-generator-maven-plugin` configured with `useBeanValidation=true`.

`vacuum` is installed locally to enforce OpenAPI specification best practices and linting standards.

## Goals / Non-Goals

**Goals:**
- Declare explicit validation constraints in OpenAPI 3.0 specs across all three modules (`required`, `minLength`, `minimum`, `maximum`, `pattern`).
- Add rich schema and property `example` values across all request bodies, responses, and DTO components.
- Add descriptions to all schemas, properties, parameters, and declare top-level `servers` and `tags`.
- Run `vacuum lint` and ensure all OpenAPI specifications pass with zero critical or high-severity errors.
- Remove manual defensive validation checks and manual BAD_REQUEST response construction from adapter resource classes.
- Ensure automated server-side request validation returns HTTP 400 Bad Request on constraint violations via Quarkus Bean Validation.
- Enforce via ArchUnit that resource adapters contain no manual validation boilerplate.

**Non-Goals:**
- Modifying domain model invariants (domain constructors/records still protect their internal invariants).
- Altering valid business response structures or HTTP status codes.

## Decisions

### 1. Schema Validation Constraints & Examples in OpenAPI Specs

- **`agent-sentinel/src/main/resources/openapi/sentinel-api.yaml`**:
  - Top-level `servers: [{url: "http://localhost:8081", description: "Local Sentinel Agent"}]` and `tags: [{name: "Sentinel", description: "Sentinel operations"}]`.
  - `IngestLogRequest`:
    - `logMessage`: `type: string`, `minLength: 1`, `required: true`, example provided.
    - `service`: `type: string`, `minLength: 1`, example provided.
  - All responses include `description` and schema/response `example`.

- **`agent-diagnostic/src/main/resources/openapi/diagnostic-api.yaml`**:
  - Top-level `servers: [{url: "http://localhost:8082", description: "Local Diagnostic Agent"}]` and `tags: [{name: "DiagnosticTask", description: "Diagnostic operations"}]`.
  - `DiagnoseTaskRequest`:
    - `payload`: `$ref: '#/components/schemas/DiagnosticTelemetryPayload'`, `required: true`.
  - `DiagnosticTelemetryPayload`:
    - `incidentId`: `minLength: 1`, `required: true`.
    - `service`: `minLength: 1`, `required: true`.
    - `errorRate`: `type: number`, `minimum: 0.0`, `maximum: 1.0`.
    - `p99LatencyMs`: `type: integer`, `minimum: 0`.
  - `DiagnosticReport`:
    - `rootCauseSummary`: `minLength: 1`, `required: true`.
    - `affectedFile`: `minLength: 1`, `required: true`.
    - `affectedLine`: `minimum: 1`, `required: true`.
    - `failureMechanism`: `minLength: 1`, `required: true`.
    - `confidenceScore`: `minimum: 0.0`, `maximum: 1.0`.

- **`agent-remediation/src/main/resources/openapi/remediation-api.yaml`** (and `agent-diagnostic/src/main/resources/openapi-client/remediation-api.yaml`):
  - Top-level `servers: [{url: "http://localhost:8083", description: "Local Remediation Agent"}]` and `tags: [{name: "RemediationTask"}, {name: "HeadlessApproval"}]`.
  - `ReceiveDiagnosedTaskRequest`:
    - `taskId`: `type: string`, `minLength: 1`, `required: true`.
    - `diagnosis`: `$ref: '#/components/schemas/DiagnosticReport'`, `required: true`.
  - `ApprovalRequest`:
    - `decision`: `type: string`, `enum: [APPROVE, REJECT]`, `required: true`.
    - `decidedBy`: `type: string`, `minLength: 1`.

### 2. Contract Linting with Vacuum
Run `vacuum lint <spec.yaml>` on each specification file:
- Ensure top-level `servers` is declared.
- Ensure all operation `tags` are declared in the root `tags` section.
- Ensure all schema objects and properties have meaningful `description` and `example` attributes.
- Ensure zero critical and zero high-severity errors are reported.

### 3. Automatic Server-Side Validation via Quarkus
Because `openapi-generator-maven-plugin` produces `@NotNull` and `@Valid` on method arguments in generated interfaces, Quarkus RESTEasy Reactive with Hibernate Validator automatically executes Bean Validation on incoming request bodies:
- If a client posts a payload missing a `required` property or containing an empty string (`minLength: 1`), Quarkus halts processing and returns HTTP 400 Bad Request.
- This allows adapter resources to eliminate all `if (request == null || ...)` defensive branches.

### 4. Removal of Manual Adapter Boilerplate
Adapter implementations are streamlined:
- `SentinelResource.ingestLog(IngestLogRequestDto request)`: Directly calls `ingestTelemetryUseCase.ingestLog(...)`.
- `DiagnosticTaskResource.diagnoseTask(DiagnoseTaskRequestDto request)`: Directly maps DTO and invokes `performDiagnosisUseCase.diagnose(...)`.
- `RemediationTaskResource.receiveDiagnosedTask(ReceiveDiagnosedTaskRequestDto request)`: Directly invokes `prepareRemediationUseCase.remediate(...)`.
- `RemediationTaskResource.submitApproval(...)`: Directly invokes `processHumanApprovalUseCase.processApproval(...)`.

## Risks / Trade-offs

- **[Risk] Test payloads missing fields** → *Mitigation*: Ensure all integration test fixtures provide valid, non-empty fields matching the OpenAPI constraints, and explicitly verify automated 400 responses on invalid payloads.
