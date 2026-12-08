# Implementation Plan: Automated Incident Response Mesh

**Branch**: `001-incident-response-mesh` | **Date**: 2026-11-26 | **Spec**: [specs/001-incident-response-mesh/spec.md](spec.md)

**Input**: Feature specification from `/specs/001-incident-response-mesh/spec.md` with AGENTS.md architecture directives, Docker Compose remote infrastructure, Grafana stack, and on-the-fly simulation script.

---

## Summary

Build an autonomous, multi-agent incident response mesh (`agent-sentinel`, `agent-diagnostic`, `agent-remediation`) following strict Hexagonal Architecture and the "dumb code" simplicity principle (KISS). 
The remote target environment is provisioned via Docker Compose in `infrastructure/` featuring the complete Grafana observability stack (Prometheus, Loki, Grafana), a lightweight Git server, and a containerized sample target application (`mock-target-app`). A simple simulation script generates synthetic values and random errors on the fly.
`agent-sentinel` monitors Loki logs (static `"ERROR"` keyword check) and Prometheus metrics. `agent-diagnostic` performs root cause analysis via Google Gemini in a single pass. `agent-remediation` generates a source patch on the Docker Compose Git server, tests it in an isolated container sandbox, and halts at a headless Human-in-the-Loop (`INPUT_REQUIRED`) gate before controlled deployment.

---

## Technical Context

**Language/Version**: Java 25 (utilizing Records, Pattern Matching, Sealed Types, Virtual Threads)

**Primary Dependencies**:
- Quarkus 3.x (`quarkus-resteasy-reactive`, `quarkus-resteasy-reactive-jackson`, `quarkus-rest-client-reactive`, `quarkus-scheduler`)
- LangChain4j Vertex AI Gemini (`io.quarkiverse.langchain4j:quarkus-langchain4j-vertex-ai-gemini` with `gemini-2.5-flash`, temperature 0.0, authenticated via Google Cloud ADC from `gcloud auth application-default login` prior to startup)
- MapStruct (`org.mapstruct:mapstruct` with `componentModel = "jakarta-cdi"`)
- JGit / Git CLI for remote Git server operations
- Testcontainers / Docker client for disposable sandbox test execution
- ArchUnit JUnit 5 (`com.tngtech.archunit:archunit-junit5`)

**Infrastructure Stack (Docker Compose under `infrastructure/`)**:
- **Prometheus** (port `9090`): Metrics scraping from `mock-target-app/q/metrics`
- **Loki** (port `3100`): Structured log ingestion
- **Grafana** (port `3000`): Pre-provisioned dashboards and datasources
- **Git Server** (port `3002`): Lightweight Git server hosting `mock-target-app.git`
- **Mock Target App** (port `8080`): Sample cobaye application with intentional defect
- **Simulation Script**: `infrastructure/mock-target-app/simulate-load-and-errors.sh` (generates dumb values & random errors on the fly)

**Storage**: In-memory task state with atomic concurrency locks (single-active-task enforcement, adhering to KISS simplicity)

**Testing**: JUnit 5, AssertJ, ArchUnit JUnit 5, RestAssured, Testcontainers

**Target Platform**: Linux / Docker Compose container runtime (JDK 25)

**Project Type**: Multi-module headless REST microservices mesh

**Performance Goals**:
- Detection & task creation: < 5 seconds from `ERROR` keyword appearance in Loki
- Automated root cause analysis: < 60 seconds
- Candidate patch generation and sandbox verification: < 180 seconds
- Headless REST inspection and approval response: < 100ms

**Constraints**:
- Strict Hexagonal / Onion Architecture: Pure Java domain with 0 framework imports (`jakarta.*`, `io.quarkus.*`, `com.fasterxml.jackson.*`)
- ArchUnit test verification with 0 violations
- Single-pass linear execution (1 patch attempt, 1 sandbox test run; immediate failover to `FAILED`, zero autonomous retry loops)
- Single active incident across the mesh at any time

**Scale/Scope**: 3 autonomous agent services (`agent-sentinel`, `agent-diagnostic`, `agent-remediation`) + 1 local infrastructure stack (`infrastructure/`)

---

## Constitution Check

*GATE: Checked against AGENTS.md architecture & harness constitution directives.*

| Requirement / Gate | Status | Notes |
| :--- | :---: | :--- |
| **Java 25 Standards** | **PASS** | Domain entities use `record`, statuses use `sealed interface`, pattern matching without fallback defaults. |
| **Hexagonal Package Isolation** | **PASS** | `domain` (pure), `application` (usecases), `infrastructure` (adapters: rest, a2a, llm, git, persistence, metrics). |
| **Framework Isolation** | **PASS** | Domain layer contains zero imports of Jakarta, Quarkus, or Jackson; isolated behind ports. |
| **Grafana Stack Integration** | **PASS** | Prometheus and Loki queries encapsulated in `infrastructure.adapter.outbound.metrics` behind pure domain ports. |
| **LLM Encapsulation** | **PASS** | LangChain4j `@RegisterAiService` restricted to `infrastructure.adapter.outbound.llm`, implementing domain ports. |
| **ArchUnit Architecture Test** | **PASS** | Every module contains an `ArchitectureTest.java` enforcing onion rules with 0 violations allowed. |
| **Constructor Injection** | **PASS** | CDI injection exclusively by constructor; zero field `@Inject`. |
| **HITL Governance Gate** | **PASS** | No deployment or merge without explicit human `APPROVE` decision in `INPUT_REQUIRED` status. |
| **Simplicity / Dumb Code** | **PASS** | Single-pass linear execution, static `ERROR` keyword detection, headless REST review API, simple load generator. |

---

## Project Structure

### Documentation (this feature)

```text
specs/001-incident-response-mesh/
├── plan.md              # This implementation plan
├── research.md          # Phase 0: Technical decisions & research
├── data-model.md        # Phase 1: Domain entities, state machines & invariants
├── quickstart.md        # Phase 1: End-to-end runnable validation guide
├── contracts/           # Phase 1: API & schema definitions
│   ├── a2a-task-schema.json
│   └── mesh-api-openapi.yaml
└── checklists/
    └── requirements.md  # Quality validation checklist
```

### Source Code Layout (Multi-Module Maven Repository)

```text
observability-multi-agent-mesh/
├── AGENTS.md                                      # Agent harness directives
├── pom.xml                                        # Root aggregator & dependencyManagement POM
│
├── infrastructure/                                # Remote Docker Compose environment
│   ├── docker-compose.yml                         # Prometheus, Loki, Grafana, Git server, mock-target-app
│   ├── grafana/                                   # Provisioned datasources (Loki, Prometheus) & dashboards
│   │   ├── provisioning/
│   │   │   ├── datasources/datasources.yml
│   │   │   └── dashboards/dashboards.yml
│   │   └── dashboards/incident-mesh-dashboard.json
│   ├── prometheus/                                # Prometheus scrape configuration
│   │   └── prometheus.yml
│   └── mock-target-app/                           # Sample cobaye project & simulation script
│       ├── pom.xml
│       ├── src/                                   # PaymentProcessor (with null check flaw), Controller, Test
│       └── simulate-load-and-errors.sh            # Generates dumb values & random errors on the fly
│
├── agent-sentinel/                                # Agent 1: Telemetry ingestion & alerting
│   ├── pom.xml
│   └── src/
│       ├── main/java/info/touret/observabilityagent/sentinel/
│       │   ├── domain/
│       │   │   ├── model/                         # TelemetrySnapshot, TaskId, TaskStatus
│       │   │   ├── port/inbound/                  # IngestTelemetryUseCase, QuerySentinelStatusUseCase, ListSentinelTasksUseCase
│       │   │   └── port/outbound/                 # LokiLogsPort, PrometheusMetricsPort, A2aTaskDispatcherPort
│       │   ├── application/usecase/               # Use case implementations
│       │   └── infrastructure/adapter/
│       │       ├── inbound/rest/                  # Endpoints (POST /api/sentinel/logs, GET /api/sentinel/status, GET /api/sentinel/tasks)
│       │       ├── outbound/metrics/              # LokiAdapter, PrometheusAdapter (HTTP client reactive)
│       │       └── outbound/a2a/                  # A2A client dispatcher to Diagnostic
│       └── test/java/info/touret/observabilityagent/sentinel/
│           ├── domain/                            # Pure domain unit tests (< 10ms)
│           └── ArchitectureTest.java              # ArchUnit onion rules
│
├── agent-diagnostic/                              # Agent 2: Root cause analysis via Gemini
│   ├── pom.xml
│   └── src/
│       ├── main/java/info/touret/observabilityagent/diagnostic/
│       │   ├── domain/
│       │   │   ├── model/                         # DiagnosticReport, IncidentTask
│       │   │   ├── port/inbound/                  # PerformDiagnosisUseCase, ListDiagnosticTasksUseCase
│       │   │   └── port/outbound/                 # DiagnosticLlmPort, A2aTaskDispatcherPort
│       │   ├── application/usecase/               # Use case implementation
│       │   └── infrastructure/adapter/
│       │       ├── inbound/a2a/                   # A2A receiver & query endpoints (POST /api/diagnostic/tasks, GET /api/diagnostic/tasks)
│       │       ├── outbound/llm/                  # GeminiAiService, GeminiDiagnosticAdapter
│       │       └── outbound/a2a/                  # A2A client dispatcher to Remediation
│       └── test/java/info/touret/observabilityagent/diagnostic/
│           ├── domain/                            # Pure domain unit tests
│           └── ArchitectureTest.java              # ArchUnit onion rules
│
└── agent-remediation/                             # Agent 3: Git patching, sandbox & HITL gate
    ├── pom.xml
    └── src/
        ├── main/java/info/touret/observabilityagent/remediation/
        │   ├── domain/
        │   │   ├── model/                         # CandidateRemediation, SandboxTestResult, Approval
        │   │   ├── port/inbound/                  # PrepareRemediationUseCase, ProcessApprovalUseCase, QueryTaskUseCase, ListRemediationsUseCase
        │   │   └── port/outbound/                 # RemediationLlmPort, GitRepositoryPort, SandboxPort
        │   ├── application/usecase/               # Use case implementations
        │   └── infrastructure/adapter/
        │       ├── inbound/rest/                  # Endpoints (GET /api/remediation/tasks, GET /tasks/{id}, GET /remediations, POST /approval)
        │       ├── inbound/a2a/                   # A2A receiver endpoint from Diagnostic (POST /api/remediation/tasks)
        │       ├── outbound/llm/                  # GeminiAiService, GeminiRemediationAdapter
        │       ├── outbound/git/                  # JGitAdapter (push/pull to Docker Compose Git server)
        │       └── outbound/docker/               # TestcontainersSandboxAdapter (mvn clean test)
        └── test/java/info/touret/observabilityagent/remediation/
            ├── domain/                            # Pure domain unit tests
            └── ArchitectureTest.java              # ArchUnit onion rules
```

**Structure Decision**: Multi-module Maven repository strictly adhering to `AGENTS.md` Section 3 and Section 4. The infrastructure directory isolates Docker Compose, the Grafana stack (Loki, Prometheus, Grafana), the Git server, and the mock target app. Each agent is an independent Quarkus service structured with pure domain, use cases, and isolated adapters validated by ArchUnit.

---

## Complexity Tracking

> **No violations**: All architectural gates and constraints are fully respected. No complexity waivers required.
