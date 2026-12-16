# Tasks

## 1. OpenAPI Specifications Extraction

- [x] 1.1 Create `agent-sentinel/src/main/resources/openapi/sentinel-api.yaml` declaring `/api/sentinel/logs`, `/api/sentinel/status`, `/api/sentinel/tasks`, and `/api/sentinel/lock/release` with schemas and verify file syntax
- [x] 1.2 Create `agent-diagnostic/src/main/resources/openapi/diagnostic-api.yaml` declaring `/api/diagnostic/tasks` and `/api/diagnostic/tasks/{taskId}` with schemas and verify file syntax
- [x] 1.3 Create `agent-remediation/src/main/resources/openapi/remediation-api.yaml` declaring `/api/remediation/tasks`, `/api/remediation/tasks/{taskId}`, `/api/remediation/remediations`, and `/api/remediation/tasks/{taskId}/approval` with schemas and verify file syntax

## 2. Inbound Maven Plugin Configurations

- [x] 2.1 Configure `openapi-generator-maven-plugin` and `build-helper-maven-plugin` in `agent-sentinel/pom.xml` and verify `mvn generate-sources` generates `SentinelApi` and DTOs
- [x] 2.2 Configure `openapi-generator-maven-plugin` and `build-helper-maven-plugin` in `agent-diagnostic/pom.xml` and verify `mvn generate-sources` generates `DiagnosticTaskApi` and DTOs
- [x] 2.3 Configure `openapi-generator-maven-plugin` and `build-helper-maven-plugin` in `agent-remediation/pom.xml` and verify `mvn generate-sources` generates `RemediationTaskApi`, `HeadlessApprovalApi` and DTOs

## 3. Inbound REST Resource Refactoring

- [x] 3.1 Refactor `SentinelResource` in `agent-sentinel` to implement generated `SentinelApi`, remove all direct JAX-RS annotations, and verify `mvn test -pl agent-sentinel` passes
- [x] 3.2 Refactor `DiagnosticTaskResource` in `agent-diagnostic` to implement generated `DiagnosticTaskApi`, remove all direct JAX-RS annotations, and verify `mvn test -pl agent-diagnostic` passes
- [x] 3.3 Refactor `RemediationTaskResource` and `HeadlessApprovalResource` in `agent-remediation` to implement generated APIs, remove all direct JAX-RS annotations, and verify `mvn test -pl agent-remediation` passes

## 4. Outbound REST Client Generation and Adapter Refactoring

- [x] 4.1 Configure REST client generation in `agent-diagnostic/pom.xml` using `remediation-api.yaml` to generate `@RegisterRestClient` interface in `infrastructure.adapter.outbound.a2a.client`
- [x] 4.2 Refactor `A2aRemediationClientAdapter` in `agent-diagnostic` to inject and invoke generated `@RestClient RemediationTaskApi`, replacing raw `HttpClient` and manual JSON serialization
- [x] 4.3 Configure target REST client URL property in `agent-diagnostic/src/main/resources/application.properties`
- [x] 4.4 Verify outbound client tests pass with `mvn test -pl agent-diagnostic`

## 5. Verification and Architecture Validation

- [x] 5.1 Run full build `mvn clean test` across the root aggregator reactor and verify that all unit tests, integration tests, and ArchUnit rules pass with zero violations
