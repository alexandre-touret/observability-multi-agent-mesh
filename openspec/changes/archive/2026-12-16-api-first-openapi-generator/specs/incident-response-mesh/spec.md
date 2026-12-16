# Spec Delta: Incident Response Mesh

## ADDED Requirements

### Requirement: API-First Contract Specification and Resource Generation
Each agent module (`agent-sentinel`, `agent-diagnostic`, `agent-remediation`) MUST declare its REST endpoints in a dedicated OpenAPI specification file and generate JAX-RS interfaces during build. Inbound REST adapters MUST implement these generated interfaces without declaring redundant JAX-RS routing annotations.

#### Scenario: Build-Time Resource Generation
- **WHEN** the module build executes (`mvn compile`)
- **THEN** OpenAPI Generator produces typed JAX-RS interfaces and DTOs under `target/generated-sources/open-api-yaml`, and the inbound REST adapter classes implement these interfaces.

#### Scenario: Endpoint Contract Conformance
- **WHEN** an HTTP request is received by an agent REST endpoint
- **THEN** the request routing, input parameters, and responses adhere strictly to the contract defined in the module's OpenAPI specification.

### Requirement: Type-Safe REST Client Generation
Outbound HTTP communication between agents (such as Diagnostic agent calling Remediation agent) MUST use generated REST client interfaces injected via `@RestClient` rather than raw HTTP clients or manual JSON string concatenation.

#### Scenario: Generated REST Client Invocation
- **WHEN** an agent dispatches an A2A task to a downstream agent endpoint
- **THEN** the request is dispatched through an injected `@RestClient` proxy conforming to the target agent's OpenAPI contract.
