---
description: "Task list for Automated Incident Response Mesh implementation with Google Cloud ADC Gemini login"
---

# Tasks: Automated Incident Response Mesh

**Input**: Design documents from `/specs/001-incident-response-mesh/` (`spec.md`, `plan.md`, `data-model.md`, `contracts/`, `research.md`, `quickstart.md`), user directives ("Transform the gemini login using gcloud auth application login prior the startup"), and architectural constraints from `AGENTS.md`.

**Prerequisites**: JDK 25, Docker & Docker Compose, Google Cloud SDK (`gcloud auth application-default login` for Vertex AI Gemini authentication prior to startup), Maven 3.9+.

**Organization**: Tasks are strictly grouped by user story (US1 through US5) to enable independent implementation, testing, and delivery.

## Format: `- [ ] [TaskID] [P?] [Story?] Description with file path`

- **[P]**: Parallelizable task (independent files, no blocking dependencies).
- **[Story]**: User story identifier (`[US1]`, `[US2]`, `[US3]`, `[US4]`, `[US5]`). Setup, Foundational, and Polish tasks omit the story label.
- Every task includes an exact file path and resolves domain model field constraints by explicitly citing `data-model.md` and its `Entity.field`.

---

## Phase 1: Setup (Shared Infrastructure & Multi-Module Workspace)

**Purpose**: Initialize the multi-module Maven repository, local Docker Compose observability stack (Grafana, Loki, Prometheus, Git server), mock target application with on-the-fly simulation script, and Google Cloud ADC pre-startup authentication script.

- [x] T001 Initialize root aggregator POM `pom.xml` with Maven multi-module configuration declaring modules `agent-sentinel`, `agent-diagnostic`, `agent-remediation`, Java 25 compiler configuration, and Quarkus LangChain4j BOM dependencyManagement per `plan.md`.
- [x] T002 [P] Create Prometheus configuration file `infrastructure/prometheus/prometheus.yml` configured to scrape metrics from `mock-target-app:8080/q/metrics` at 5s intervals.
- [x] T003 [P] Create Grafana datasource provisioning `infrastructure/grafana/provisioning/datasources/datasources.yml` registering Prometheus (`http://prometheus:9090`) and Loki (`http://loki:3100`) datasources.
- [x] T004 [P] Create Grafana dashboard definition `infrastructure/grafana/dashboards/incident-mesh-dashboard.json` and provider config `infrastructure/grafana/provisioning/dashboards/dashboards.yml` to visualize request rates and error logs.
- [x] T005 Create sample cobaye project `infrastructure/mock-target-app/pom.xml` and source files `infrastructure/mock-target-app/src/main/java/info/touret/mock/PaymentProcessor.java` containing the intentional null-check flaw on `account.getBalance()`, with unit test `infrastructure/mock-target-app/src/test/java/info/touret/mock/PaymentProcessorTest.java`.
- [x] T006 [P] Create on-the-fly telemetry and error simulation script `infrastructure/mock-target-app/simulate-load-and-errors.sh` that generates synthetic transaction requests to `mock-target-app` and randomly injects null account payloads causing `[ERROR]` logs.
- [x] T007 Create Docker Compose environment `infrastructure/docker-compose.yml` defining services: `prometheus` (port 9090), `loki` (port 3100), `grafana` (port 3000), `git-server` (port 3002 hosting `mock-target-app.git`), and `mock-target-app` (port 8080).
- [x] T008 [P] Create pre-startup Google Cloud ADC authentication helper script `infrastructure/scripts/setup-gcloud-auth.sh` validating or executing `gcloud auth application-default login` and configuring `GCP_PROJECT_ID` and `GCP_LOCATION` prior to launching the agent mesh.

---

## Phase 2: Foundational (Module Skeletons & Architecture Rules)

**Purpose**: Core module scaffolding, Quarkus extensions including `quarkus-langchain4j-vertex-ai-gemini` (Google Cloud ADC authentication), and ArchUnit architecture rule tests enforcing strict Hexagonal/Onion layer isolation.

**⚠️ CRITICAL**: Must be completed before implementing any user story logic.

- [x] T009 Initialize module POM `agent-sentinel/pom.xml` declaring Quarkus extensions (`quarkus-rest`, `quarkus-rest-jackson`, `quarkus-rest-client`, `quarkus-scheduler`) and ArchUnit test dependencies.
- [x] T010 [P] Initialize module POM `agent-diagnostic/pom.xml` declaring Quarkus extensions (`quarkus-rest`, `quarkus-rest-jackson`, `quarkus-rest-client`, `quarkus-langchain4j-vertex-ai-gemini` for Google Cloud ADC authentication) and ArchUnit test dependencies.
- [x] T011 [P] Initialize module POM `agent-remediation/pom.xml` declaring Quarkus extensions (`quarkus-rest`, `quarkus-rest-jackson`, `quarkus-langchain4j-vertex-ai-gemini` for Google Cloud ADC authentication, Testcontainers, JGit) and ArchUnit test dependencies.
- [x] T012 Create ArchUnit test `agent-sentinel/src/test/java/info/touret/observabilityagent/sentinel/ArchitectureTest.java` enforcing onion architecture rules and 0 framework imports in `domain` per `AGENTS.md` Section 5.
- [x] T013 [P] Create ArchUnit test `agent-diagnostic/src/test/java/info/touret/observabilityagent/diagnostic/ArchitectureTest.java` enforcing onion architecture rules and 0 framework imports in `domain` per `AGENTS.md` Section 5.
- [x] T014 [P] Create ArchUnit test `agent-remediation/src/test/java/info/touret/observabilityagent/remediation/ArchitectureTest.java` enforcing onion architecture rules and 0 framework imports in `domain` per `AGENTS.md` Section 5.
- [x] T015 Create application configuration `agent-sentinel/src/main/resources/application.properties` (HTTP port 8081, Loki and Prometheus URLs).
- [x] T016 [P] Create application configuration `agent-diagnostic/src/main/resources/application.properties` (HTTP port 8082, Vertex AI Gemini properties: `quarkus.langchain4j.vertexai.gemini.project-id=${GCP_PROJECT_ID:mock-project}`, `quarkus.langchain4j.vertexai.gemini.location=${GCP_LOCATION:us-central1}`, model `gemini-2.5-flash`, temperature 0.0, max tokens 4096 authenticated via gcloud ADC).
- [x] T017 [P] Create application configuration `agent-remediation/src/main/resources/application.properties` (HTTP port 8083, Vertex AI Gemini properties: `quarkus.langchain4j.vertexai.gemini.project-id=${GCP_PROJECT_ID:mock-project}`, `quarkus.langchain4j.vertexai.gemini.location=${GCP_LOCATION:us-central1}`, model `gemini-2.5-flash`, temperature 0.0, Git server URL, Docker socket authenticated via gcloud ADC).

**Checkpoint**: Foundation ready - all modules compile, ArchUnit tests pass with 0 violations, and Google Cloud ADC Vertex AI configurations are initialized.

---

## Phase 3: User Story 1 - Automated Telemetry Tracking & Incident Detection (Priority: P1) 🎯 MVP

**Goal**: Continuously track logs and metrics from the remote Docker Compose platform in `agent-sentinel`, detect the static `"ERROR"` keyword in Loki logs, capture a `TelemetrySnapshot`, enforce the single-active-incident lock, and dispatch an A2A task in `SUBMITTED` status.

**Independent Test**: Run `infrastructure/mock-target-app/simulate-load-and-errors.sh`, verify Sentinel detects the `"ERROR"` log entry from Loki, locks against new incidents, and creates an incident task with status `SUBMITTED` within 5 seconds (`SC-001`).

### Tests for User Story 1

- [x] T018 [P] [US1] Unit test `agent-sentinel/src/test/java/info/touret/observabilityagent/sentinel/domain/IncidentDetectionTest.java` verifying that a log containing `"ERROR"` triggers task creation while normal logs are ignored, and that active locks reject concurrent triggers.
- [x] T019 [P] [US1] Integration test `agent-sentinel/src/test/java/info/touret/observabilityagent/sentinel/infrastructure/adapter/inbound/rest/SentinelLogIngestionIT.java` testing `POST /api/sentinel/logs` and `GET /api/sentinel/status` against `contracts/mesh-api-openapi.yaml`.

### Implementation for User Story 1

- [x] T020 [P] [US1] Create pure domain value objects in `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/domain/model/`: `TaskId.java` validating non-null UUID (`data-model.md` `TaskId.value`), `AgentId.java` (`data-model.md` `AgentId.name`), `MetricsSnapshot.java` validating errorRate [0.0, 1.0] and p99LatencyMs >= 0 (`data-model.md` `MetricsSnapshot.errorRate`, `MetricsSnapshot.p99LatencyMs`), and `TelemetrySnapshot.java` validating non-null incidentId, non-null service, non-empty symptoms list, and non-blank logSnippet (`data-model.md` `TelemetrySnapshot.incidentId`, `TelemetrySnapshot.service`, `TelemetrySnapshot.symptoms`, `TelemetrySnapshot.logSnippet`).
- [x] T021 [P] [US1] Create sealed interface `TaskStatus.java` in `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/domain/model/TaskStatus.java` with permits `Submitted`, `Working`, `InputRequired`, `Completed`, `Rejected`, `Failed` (`data-model.md` `TaskStatus`).
- [x] T022 [P] [US1] Create root domain entity `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/domain/model/IncidentTask.java` encapsulating task state, timestamps, and transition invariants.
- [x] T023 [P] [US1] Define inbound use case interfaces in `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/domain/port/inbound/`: `IngestTelemetryUseCase.java`, `QuerySentinelStatusUseCase.java`, and `ListSentinelTasksUseCase.java`.
- [x] T024 [P] [US1] Define outbound SPI ports `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/domain/port/outbound/`: `LokiLogsPort.java`, `PrometheusMetricsPort.java`, and `A2aTaskDispatcherPort.java`.
- [x] T025 [US1] Implement application use case `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/application/usecase/TelemetryDetectionUseCaseImpl.java` maintaining atomic single-active-incident lock, static `"ERROR"` keyword check, and dispatching to `A2aTaskDispatcherPort`.
- [x] T026 [P] [US1] Implement outbound metrics adapter `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/infrastructure/adapter/outbound/metrics/LokiAdapter.java` polling Loki API (`GET /loki/api/v1/query_range`) and extracting log lines.
- [x] T027 [P] [US1] Implement outbound metrics adapter `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/infrastructure/adapter/outbound/metrics/PrometheusAdapter.java` querying Prometheus instant vector for error rates.
- [x] T028 [P] [US1] Implement outbound A2A REST client dispatcher `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/infrastructure/adapter/outbound/a2a/A2aDiagnosticClientAdapter.java` sending `IncidentTask` JSON payload to Diagnostic agent (`http://localhost:8082/api/diagnostic/tasks`).
- [x] T029 [US1] Implement inbound REST endpoint `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/infrastructure/adapter/inbound/rest/SentinelResource.java` exposing `POST /api/sentinel/logs`, `GET /api/sentinel/status`, and `GET /api/sentinel/tasks` per `contracts/mesh-api-openapi.yaml`.
- [x] T030 [US1] Implement scheduled telemetry poller `agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/infrastructure/scheduler/TelemetryPollingScheduler.java` triggering periodic checks against Loki and Prometheus.

**Checkpoint**: User Story 1 (MVP) complete. Running `simulate-load-and-errors.sh` triggers Sentinel, which detects `"ERROR"`, captures telemetry, and dispatches the task.

---

## Phase 4: User Story 2 - Automated Root Cause Analysis (Priority: P2)

**Goal**: `agent-diagnostic` receives the `SUBMITTED` task from Sentinel, transitions to `WORKING`, correlates stacktraces and metrics using Google Gemini via Vertex AI (`quarkus-langchain4j-vertex-ai-gemini`, model `gemini-2.5-flash`, temperature 0.0) authenticated via gcloud ADC in a single pass, produces a `DiagnosticReport`, and forwards the task to `agent-remediation`.

**Independent Test**: POST a sample A2A task with a `NullPointerException` stacktrace to `http://localhost:8082/api/diagnostic/tasks`, verify the agent returns HTTP 200 with a `DiagnosticReport` identifying `PaymentProcessor.java:42` within 60 seconds (`SC-002`).

### Tests for User Story 2

- [x] T031 [P] [US2] Unit test `agent-diagnostic/src/test/java/info/touret/observabilityagent/diagnostic/domain/DiagnosticUseCaseTest.java` verifying state transition to `WORKING` and diagnostic report creation.
- [x] T032 [P] [US2] Integration test `agent-diagnostic/src/test/java/info/touret/observabilityagent/diagnostic/infrastructure/adapter/inbound/a2a/DiagnosticTaskResourceIT.java` mocking Gemini LLM port and verifying A2A contract compliance (`contracts/a2a-task-schema.json`).

### Implementation for User Story 2

- [x] T033 [P] [US2] Create pure domain models in `agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/domain/model/`: `TaskId.java` (`data-model.md` `TaskId.value`), `TelemetrySnapshot.java`, `TaskStatus.java`, and `DiagnosticReport.java` validating rootCauseSummary, affectedFile, affectedLine > 0, failureMechanism, and confidenceScore [0.0, 1.0] (`data-model.md` `DiagnosticReport.rootCauseSummary`, `DiagnosticReport.affectedFile`, `DiagnosticReport.affectedLine`, `DiagnosticReport.failureMechanism`, `DiagnosticReport.confidenceScore`).
- [x] T034 [P] [US2] Define inbound use case ports in `agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/domain/port/inbound/`: `PerformDiagnosisUseCase.java` and `ListDiagnosticTasksUseCase.java`.
- [x] T035 [P] [US2] Define outbound SPI ports `agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/domain/port/outbound/`: `DiagnosticLlmPort.java` and `A2aRemediationDispatcherPort.java`.
- [x] T036 [US2] Implement application use case `agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/application/usecase/PerformDiagnosisUseCaseImpl.java` orchestrating task transition to `WORKING`, calling `DiagnosticLlmPort`, and forwarding to `A2aRemediationDispatcherPort`.
- [x] T037 [P] [US2] Create LangChain4j AI Service interface `agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/infrastructure/adapter/outbound/llm/GeminiDiagnosticAiService.java` annotated with `@RegisterAiService` and structured prompt for Vertex AI Gemini.
- [x] T038 [US2] Implement outbound LLM adapter `agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/infrastructure/adapter/outbound/llm/GeminiDiagnosticAdapter.java` implementing `DiagnosticLlmPort` using `GeminiDiagnosticAiService` with temperature 0.0, Vertex AI ADC authentication, and DTO-to-Domain mapping.
- [x] T039 [P] [US2] Implement outbound A2A client dispatcher `agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/infrastructure/adapter/outbound/a2a/A2aRemediationClientAdapter.java` forwarding diagnosed task to `agent-remediation` (`http://localhost:8083/api/remediation/tasks`).
- [x] T040 [US2] Implement inbound A2A receiver endpoint `agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/infrastructure/adapter/inbound/a2a/DiagnosticTaskResource.java` exposing `POST /api/diagnostic/tasks`, `GET /api/diagnostic/tasks`, and `GET /api/diagnostic/tasks/{taskId}` per `contracts/mesh-api-openapi.yaml`.

**Checkpoint**: User Stories 1 AND 2 work together. Sentinel detects `"ERROR"`, forwards to Diagnostic, which performs RCA via Vertex AI Gemini (authenticated via gcloud ADC) and prepares the diagnosed task.

---

## Phase 5: User Story 3 - Automated Patch Generation & Sandbox Validation (Priority: P3)

**Goal**: `agent-remediation` receives the diagnosed task, clones `mock-target-app` from the Docker Compose Git server, creates branch `fix/<incidentId>`, generates a targeted patch using Vertex AI Gemini (`quarkus-langchain4j-vertex-ai-gemini`) in a single pass, runs `mvn clean test` in an ephemeral Docker sandbox, and transitions the task to `INPUT_REQUIRED` with diff and test report.

**Independent Test**: POST a diagnosed task to `http://localhost:8083/api/remediation/tasks`, verify the agent creates the Git branch, writes the null check fix, runs tests in container sandbox with 0 failures, and sets status to `INPUT_REQUIRED` within 180 seconds (`SC-003`, `SC-004`).

### Tests for User Story 3

- [x] T041 [P] [US3] Unit test `agent-remediation/src/test/java/info/touret/observabilityagent/remediation/domain/RemediationUseCaseTest.java` verifying single-pass execution invariant (1 attempt, 1 test run) and transition to `INPUT_REQUIRED` when `failures == 0` and `errors == 0`.
- [x] T042 [P] [US3] Integration test `agent-remediation/src/test/java/info/touret/observabilityagent/remediation/infrastructure/adapter/inbound/a2a/RemediationTaskResourceIT.java` verifying task reception and transition to `INPUT_REQUIRED`.

### Implementation for User Story 3

- [x] T043 [P] [US3] Create pure domain models in `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/domain/model/`: `TaskId.java`, `TaskStatus.java`, `DiagnosticReport.java`, `CandidateRemediation.java` (`data-model.md` `CandidateRemediation.gitBranch`, `CandidateRemediation.unifiedDiff`, `CandidateRemediation.testResult`), and `SandboxTestResult.java` validating testsRun >= 1, failures == 0, errors == 0, skipped >= 0, and executionTimeMs >= 0 (`data-model.md` `SandboxTestResult.testsRun`, `SandboxTestResult.failures`, `SandboxTestResult.errors`, `SandboxTestResult.skipped`, `SandboxTestResult.executionTimeMs`).
- [x] T044 [P] [US3] Define inbound use case port `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/domain/port/inbound/PrepareRemediationUseCase.java`.
- [x] T045 [P] [US3] Define outbound SPI ports `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/domain/port/outbound/`: `RemediationLlmPort.java`, `GitRepositoryPort.java`, and `SandboxExecutionPort.java`.
- [x] T046 [US3] Implement application use case `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/application/usecase/PrepareRemediationUseCaseImpl.java` executing the single-pass linear pipeline (clone repo, create branch, generate patch via Vertex AI Gemini LLM, execute sandbox tests, verify 0 failures, transition to `INPUT_REQUIRED`).
- [x] T047 [P] [US3] Create LangChain4j AI Service interface `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/infrastructure/adapter/outbound/llm/GeminiRemediationAiService.java` annotated with `@RegisterAiService` and structured code patch prompt.
- [x] T048 [US3] Implement outbound LLM adapter `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/infrastructure/adapter/outbound/llm/GeminiRemediationAdapter.java` implementing `RemediationLlmPort` using `GeminiRemediationAiService` with temperature 0.0 and Vertex AI ADC authentication.
- [x] T049 [P] [US3] Implement outbound Git adapter `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/infrastructure/adapter/outbound/git/JGitRepositoryAdapter.java` connecting to the Docker Compose Git server (`http://localhost:3002/mock-target-app.git`), creating candidate branches, and committing generated diffs.
- [x] T050 [P] [US3] Implement outbound sandbox adapter `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/infrastructure/adapter/outbound/docker/TestcontainersSandboxAdapter.java` launching an ephemeral `maven:3.9-eclipse-temurin-25` container mounting the candidate branch, running `mvn clean test`, and parsing surefire reports into `SandboxTestResult`.
- [x] T051 [US3] Implement inbound A2A receiver endpoint `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/infrastructure/adapter/inbound/a2a/RemediationTaskResource.java` exposing `POST /api/remediation/tasks`.

**Checkpoint**: User Stories 1, 2, and 3 work sequentially. Patch is generated via Vertex AI Gemini and verified in Docker sandbox, halting cleanly in `INPUT_REQUIRED` state.

---

## Phase 6: User Story 4 - Human-in-the-Loop Review & Controlled Deployment (Priority: P4)

**Goal**: Expose headless REST endpoints (`GET /api/remediation/tasks/{id}` and `POST /api/remediation/tasks/{id}/approval`) for human inspection of the diff and test summary, and on receiving an `APPROVE` decision, merge and push the patch to the remote Git server, transition task to `COMPLETED`, and release the Sentinel lock.

**Independent Test**: In `INPUT_REQUIRED` state, query `GET /api/remediation/tasks/{taskId}`, verify diff and test results are present; POST `{"decision": "APPROVE"}` to `/approval`, verify status changes to `COMPLETED` and the fix is merged in `mock-target-app.git` (`SC-005`, `SC-006`).

### Tests for User Story 4

- [x] T052 [P] [US4] Unit test `agent-remediation/src/test/java/info/touret/observabilityagent/remediation/domain/ApprovalUseCaseTest.java` verifying that `APPROVE` decision transitions task to `COMPLETED` and triggers Git merge.
- [x] T053 [P] [US4] Integration test `agent-remediation/src/test/java/info/touret/observabilityagent/remediation/infrastructure/adapter/inbound/rest/HeadlessApprovalResourceIT.java` testing `GET /api/remediation/tasks/{id}` and `POST /api/remediation/tasks/{id}/approval` per `contracts/mesh-api-openapi.yaml`.

### Implementation for User Story 4

- [x] T054 [P] [US4] Create domain models in `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/domain/model/`: `HumanApprovalRequest.java` validating required flag, non-empty actionsAllowed, promptMessage, decision, decidedBy, decidedAt, and reviewerNotes (`data-model.md` `HumanApprovalRequest.required`, `HumanApprovalRequest.actionsAllowed`, `HumanApprovalRequest.promptMessage`, `HumanApprovalRequest.decision`, `HumanApprovalRequest.decidedBy`, `HumanApprovalRequest.decidedAt`, `HumanApprovalRequest.reviewerNotes`) and enum `ApprovalDecision.java` (`APPROVE`, `REJECT`).
- [x] T055 [P] [US4] Define inbound use case ports in `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/domain/port/inbound/`: `ProcessHumanApprovalUseCase.java`, `QueryTaskUseCase.java`, `ListRemediationTasksUseCase.java`, and `ListRemediationsUseCase.java`.
- [x] T056 [US4] Implement application use case `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/application/usecase/ProcessHumanApprovalUseCaseImpl.java` verifying task is in `INPUT_REQUIRED`, invoking `GitRepositoryPort.mergeAndPush()`, transitioning task to `COMPLETED`, and notifying Sentinel lock release.
- [x] T057 [P] [US4] Implement query use cases in `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/application/usecase/`: `QueryTaskUseCaseImpl.java`, `ListRemediationTasksUseCaseImpl.java`, and `ListRemediationsUseCaseImpl.java`.
- [x] T058 [US4] Enhance `JGitRepositoryAdapter.java` in `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/infrastructure/adapter/outbound/git/JGitRepositoryAdapter.java` to support merging candidate branch into `main` and pushing upstream to the Docker Compose Git server.
- [x] T059 [US4] Implement headless REST resource `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/infrastructure/adapter/inbound/rest/HeadlessApprovalResource.java` exposing `GET /api/remediation/tasks`, `GET /api/remediation/tasks/{taskId}`, `GET /api/remediation/remediations`, and `POST /api/remediation/tasks/{taskId}/approval` per `contracts/mesh-api-openapi.yaml`.
- [x] T060 [US4] Implement outbound notification client `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/infrastructure/adapter/outbound/sentinel/SentinelLockReleaseClient.java` notifying `agent-sentinel` to release its active incident lock when task reaches `COMPLETED`.

**Checkpoint**: End-to-end happy path operational. Human review of diff and test results via headless REST endpoint leads to verified deployment on approval.

---

## Phase 7: User Story 5 - Human Rejection & Failure Handling (Priority: P5)

**Goal**: Handle human `REJECT` decisions by transitioning the task to `REJECTED`, cleanly discarding the candidate branch, and releasing the lock; handle sandbox test failures or diagnostic errors by immediately transitioning to `FAILED` with failure logs.

**Independent Test**: In `INPUT_REQUIRED` state, POST `{"decision": "REJECT"}` to `/approval`, verify task status changes to `REJECTED`, the branch is discarded from the Git server, and Sentinel lock is released.

### Tests for User Story 5

- [x] T061 [P] [US5] Unit test `agent-remediation/src/test/java/info/touret/observabilityagent/remediation/domain/RejectionAndFailureTest.java` verifying `REJECT` transitions to `REJECTED` and sandbox test failures transition immediately to `FAILED` without retry loops.
- [x] T062 [P] [US5] Integration test `agent-remediation/src/test/java/info/touret/observabilityagent/remediation/infrastructure/adapter/inbound/rest/HeadlessRejectionResourceIT.java` testing rejection decision payload.

### Implementation for User Story 5

- [x] T063 [US5] Enhance `ProcessHumanApprovalUseCaseImpl.java` in `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/application/usecase/ProcessHumanApprovalUseCaseImpl.java` to handle `REJECT` decision: transition to `TaskStatus.Rejected(reason)`, invoke `GitRepositoryPort.discardBranch()`, and notify Sentinel lock release.
- [x] T064 [US5] Enhance `PrepareRemediationUseCaseImpl.java` in `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/application/usecase/PrepareRemediationUseCaseImpl.java` to immediately transition task to `TaskStatus.Failed(errorLog)` when sandbox execution reports `failures > 0` or compilation errors, discarding candidate branch and releasing lock.
- [x] T065 [US5] Enhance `PerformDiagnosisUseCaseImpl.java` in `agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/application/usecase/PerformDiagnosisUseCaseImpl.java` to catch LLM or parsing errors, transition task to `TaskStatus.Failed(errorLog)`, and notify Sentinel lock release.
- [x] T066 [US5] Enhance `JGitRepositoryAdapter.java` in `agent-remediation/src/main/java/info/touret/observabilityagent/remediation/infrastructure/adapter/outbound/git/JGitRepositoryAdapter.java` to support safe remote branch deletion/cleanup upon rejection or failure.

**Checkpoint**: Complete lifecycle coverage. Both approval and rejection/failure terminal states are cleanly handled with zero resource leaks or orphan locks.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: End-to-end integration validation across the full mesh with Google Cloud ADC login, documentation updates, and ArchUnit verification.

- [x] T067 [P] Execute ArchUnit verification across all three modules (`mvn test -Dtest=ArchitectureTest`) confirming 0 onion architecture violations per `AGENTS.md` Section 5.
- [x] T068 Execute end-to-end integration scenario following `quickstart.md` (`setup-gcloud-auth.sh`, `docker compose up`, `simulate-load-and-errors.sh`, Sentinel detection, Diagnostic Vertex AI Gemini RCA, Remediation sandbox test, headless approval via curl).
- [x] T069 [P] Update root-level integration README `README.md` and `quickstart.md` documenting prerequisite Google Cloud ADC authentication (`gcloud auth application-default login`), port allocations (8081, 8082, 8083, 3000, 3100, 9090, 3002), and architecture overview.

---

## Dependencies & Execution Order

### Phase Dependencies

```
Phase 1: Setup (Root POM, Infrastructure Docker Compose, Mock Target App, Simulation Script, gcloud Auth Setup)
    │
    ▼
Phase 2: Foundational (Module Skeletons, ArchUnit Rules, Vertex AI Gemini Configs)
    │
    ▼
Phase 3: User Story 1 (Sentinel Telemetry Tracking & Keyword Detection - MVP)
    │
    ▼
Phase 4: User Story 2 (Diagnostic Single-Pass Vertex AI Gemini RCA)
    │
    ▼
Phase 5: User Story 3 (Remediation Git Patching & Docker Sandbox Test)
    │
    ▼
Phase 6: User Story 4 (Headless REST Inspection & Human Approval Deployment)
    │
    ▼
Phase 7: User Story 5 (Human Rejection & Single-Pass Failure Handling)
    │
    ▼
Phase 8: Polish (ArchUnit Full Pass, Quickstart End-to-End Validation, README)
```

### User Story Dependencies

- **User Story 1 (P1)**: Starts immediately after Phase 2 (Foundational). Blocks all downstream multi-agent operations.
- **User Story 2 (P2)**: Consumes the `SUBMITTED` task from US1. Depends on US1 domain contracts.
- **User Story 3 (P3)**: Consumes the diagnosed `WORKING` task from US2. Depends on US2 diagnostic reports.
- **User Story 4 (P4)**: Consumes the `INPUT_REQUIRED` task from US3. Completes the deployment lifecycle.
- **User Story 5 (P5)**: Rejection/failure terminal branch for US3 and US4.

---

## Parallel Opportunities

- **Phase 1 (Setup)**: `T002`, `T003`, `T004`, `T006`, `T008` can be created simultaneously.
- **Phase 2 (Foundational)**: `T010`, `T011`, `T013`, `T014`, `T016`, `T017` can be implemented simultaneously across modules.
- **Within User Stories**:
  - Pure domain models (`T020`, `T021`, `T022`, `T033`, `T043`, `T054`) can be created in parallel with unit tests.
  - Inbound and outbound SPI port interfaces can be created in parallel.
  - Infrastructure adapters (`LokiAdapter`, `PrometheusAdapter`, `GeminiDiagnosticAdapter`, `JGitAdapter`) can be developed in parallel once domain SPIs exist.

---

## Parallel Examples

### Parallel Example: User Story 1
```bash
# Launch all domain models and ports for User Story 1 together:
Task: "Create pure domain value objects in agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/domain/model/"
Task: "Create sealed interface TaskStatus.java in agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/domain/model/TaskStatus.java"
Task: "Define inbound use case interfaces in agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/domain/port/inbound/"
Task: "Define outbound SPI ports in agent-sentinel/src/main/java/info/touret/observabilityagent/sentinel/domain/port/outbound/"
```

### Parallel Example: User Story 2
```bash
# Launch test and models for User Story 2 together:
Task: "Unit test agent-diagnostic/src/test/java/info/touret/observabilityagent/diagnostic/domain/DiagnosticUseCaseTest.java"
Task: "Create pure domain models in agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/domain/model/"
Task: "Define inbound use case ports in agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/domain/port/inbound/"
Task: "Define outbound SPI ports in agent-diagnostic/src/main/java/info/touret/observabilityagent/diagnostic/domain/port/outbound/"
```

---

## Implementation Strategy: MVP First

1. **Step 1: Deliver Setup & Foundation (Phases 1 & 2)**: Launch Docker Compose with Prometheus, Loki, Grafana, and Git server. Set up Google Cloud ADC authentication via `infrastructure/scripts/setup-gcloud-auth.sh`. Compile the 3 module skeletons with passing ArchUnit tests.
2. **Step 2: Deliver MVP (User Story 1)**: Run `simulate-load-and-errors.sh`. Verify Sentinel tracks Loki logs, detects `"ERROR"`, captures the `TelemetrySnapshot`, locks against concurrent incidents, and dispatches the task.
3. **Step 3: Add Diagnosis (User Story 2)**: Diagnostic receives task and returns verified RCA via Vertex AI Gemini authenticated via Google Cloud ADC.
4. **Step 4: Add Remediation & Sandbox (User Story 3)**: Remediation generates patch and proves it in the Docker sandbox, stopping at `INPUT_REQUIRED`.
5. **Step 5: Add Governance & Rejection (User Stories 4 & 5)**: Expose headless REST endpoints (`GET /tasks/{id}`, `POST /approval`) to allow human operators to approve or reject fixes.
