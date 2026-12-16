# Spec Delta: Incident Response Mesh

## MODIFIED Requirements

### Requirement: API-First Contract Specification and Resource Generation
Each agent module (`agent-sentinel`, `agent-diagnostic`, `agent-remediation`) MUST declare its REST endpoints in an OpenAPI specification with complete schema validation constraints and examples, passing `vacuum` quality linting without critical or high errors. Inbound REST adapters MUST implement generated JAX-RS interfaces without manual defensive input validation branching.

#### Scenario: Build-Time Resource Generation
- **WHEN** the module build executes (`mvn compile`)
- **THEN** OpenAPI Generator produces typed JAX-RS interfaces and DTOs with Jakarta Bean Validation annotations under `target/generated-sources/open-api-yaml`, and the inbound REST adapter classes implement these interfaces.

#### Scenario: Endpoint Contract Conformance
- **WHEN** an HTTP request is received by an agent REST endpoint
- **THEN** the request routing, input parameters, and responses adhere strictly to the contract defined in the module's OpenAPI specification.

#### Scenario: Automated Server-Side Bean Validation on Invalid Request
- **WHEN** a client sends an HTTP request violating OpenAPI schema constraints (missing required field, empty string below minLength, or out-of-range numeric value)
- **THEN** Quarkus Bean Validation intercepts the request prior to adapter method invocation and automatically returns an HTTP 400 Bad Request response.

#### Scenario: OpenAPI Contract Quality Linting with Vacuum
- **WHEN** the OpenAPI specifications are linted using `vacuum lint`
- **THEN** vacuum reports zero critical or high-severity errors, verifying that all schemas provide examples, descriptions, and valid structural definitions.
