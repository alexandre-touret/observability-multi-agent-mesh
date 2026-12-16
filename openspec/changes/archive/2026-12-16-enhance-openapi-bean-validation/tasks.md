# Tasks

## 1. OpenAPI Specification Constraints, Examples, and Vacuum Linting

- [x] 1.1 Enrich `agent-sentinel/src/main/resources/openapi/sentinel-api.yaml` with validation constraints (`required`, `minLength`), descriptions, server URL, and rich examples
- [x] 1.2 Enrich `agent-diagnostic/src/main/resources/openapi/diagnostic-api.yaml` with validation constraints, descriptions, server URL, and rich examples
- [x] 1.3 Enrich `agent-remediation/src/main/resources/openapi/remediation-api.yaml` and `agent-diagnostic/src/main/resources/openapi-client/remediation-api.yaml` with validation constraints, descriptions, server URL, and rich examples
- [x] 1.4 Run `vacuum lint` on all three OpenAPI contracts and resolve all critical and high-severity issues until clean

## 2. Inbound Adapter Boilerplate Removal

- [x] 2.1 Refactor `SentinelResource` in `agent-sentinel` to remove manual null checks, relying on Bean Validation, and verify `mvn test -pl agent-sentinel`
- [x] 2.2 Refactor `DiagnosticTaskResource` in `agent-diagnostic` to remove manual null checks, relying on Bean Validation, and verify `mvn test -pl agent-diagnostic`
- [x] 2.3 Refactor `RemediationTaskResource` in `agent-remediation` to remove manual parameter checks, relying on Bean Validation, and verify `mvn test -pl agent-remediation`

## 3. Verification and Quality Validation

- [x] 3.1 Verify `vacuum lint` passes with 0 critical and 0 high errors across all specs
- [x] 3.2 Run full build `mvn clean test` across the root aggregator reactor and verify that Bean Validation, ArchUnit rules, and all test suites pass with zero violations
