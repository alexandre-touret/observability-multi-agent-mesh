# Data Model: Automated Incident Response Mesh

**Feature**: Automated Incident Response Mesh (`001-incident-response-mesh`)  
**Date**: 2026-11-26  
**Status**: Completed  

---

## 1. Domain Entities & Value Objects (Java 25 Records & Sealed Types)

All domain entities are immutable Java 25 `record` definitions residing strictly in `info.touret.observabilityagent.<agent>.domain.model` with **zero** framework dependencies (no Jakarta, Quarkus, Jackson, or Panache annotations).

```
                      ┌─────────────────────────┐
                      │      IncidentTask       │
                      ├─────────────────────────┤
                      │ taskId: TaskId          │
                      │ sourceAgent: AgentId    │
                      │ targetAgent: AgentId    │
                      │ status: TaskStatus      │
                      │ createdAt: Instant      │
                      │ updatedAt: Instant      │
                      └────────────┬────────────┘
                                   │
      ┌────────────────────────────┼───────────────────────────┐
      │ 1                          │ 0..1                      │ 0..1
      ▼                            ▼                           ▼
┌──────────────────┐     ┌──────────────────┐        ┌──────────────────┐
│TelemetrySnapshot │     │ DiagnosticReport │        │CandidateRemediat.│
├──────────────────┤     ├──────────────────┤        ├──────────────────┤
│incidentId: String│     │rootCause: String │        │gitBranch: String │
│service: String   │     │faultyComponent:..│        │diff: String      │
│symptoms: List<..>│     │confidence: double│        │testResult: Sand..│
│metrics: Metrics..│     └──────────────────┘        └──────────────────┘
└──────────────────┘                                           │ 1
                                                               ▼
                                                     ┌──────────────────┐
                                                     │ SandboxTestResult│
                                                     ├──────────────────┤
                                                     │testsRun: int     │
                                                     │failures: int     │
                                                     │errors: int       │
                                                     │executionTimeMs:..│
                                                     └──────────────────┘
```

---

### 1.1. Task Lifecycle State (`TaskStatus`)

Modeled as an exhaustive `sealed interface` to enable compiler-enforced pattern matching without default branches:

```java
package info.touret.observabilityagent.sentinel.domain.model; // (and diagnostic, remediation)

public sealed interface TaskStatus permits
        TaskStatus.Submitted,
        TaskStatus.Working,
        TaskStatus.InputRequired,
        TaskStatus.Completed,
        TaskStatus.Rejected,
        TaskStatus.Failed {

    record Submitted() implements TaskStatus {}
    record Working() implements TaskStatus {}
    record InputRequired() implements TaskStatus {}
    record Completed() implements TaskStatus {}
    record Rejected(String reason) implements TaskStatus {}
    record Failed(String errorLog) implements TaskStatus {}

    default String name() {
        return switch (this) {
            case Submitted _ -> "SUBMITTED";
            case Working _ -> "WORKING";
            case InputRequired _ -> "INPUT_REQUIRED";
            case Completed _ -> "COMPLETED";
            case Rejected _ -> "REJECTED";
            case Failed _ -> "FAILED";
        };
    }
}
```

#### Lifecycle State Transitions:
```
[SUBMITTED] ──(Diagnostic accepts)──▶ [WORKING] ──(Sandbox tests pass)──▶ [INPUT_REQUIRED]
     │                                     │                                      │
     │ (Diagnostic failure)                │ (Test failure / Compile error)       ├──(Human APPROVE)─▶ [COMPLETED]
     ▼                                     ▼                                      │
  [FAILED]                              [FAILED]                                  └──(Human REJECT)──▶ [REJECTED]
```

---

### 1.2. Value Objects & Records

#### `TaskId`
- **Description**: Globally unique task identifier.
- **Fields**:
  - `value`: `UUID` (non-null)
- **Validation**: Rejects null or blank UUID strings.

#### `AgentId`
- **Description**: Identity of an agent participating in the mesh.
- **Fields**:
  - `name`: `String` (`"agent-sentinel"`, `"agent-diagnostic"`, `"agent-remediation"`)

#### `TelemetrySnapshot`
- **Description**: Point-in-time telemetry payload captured when an anomaly is detected.
- **Fields**:
  - `incidentId`: `String` (e.g., `"INC-8492"`, non-null)
  - `service`: `String` (e.g., `"mock-target-app"`, non-null)
  - `symptoms`: `List<String>` (e.g., `["NullPointerException in PaymentProcessor.java:42", "HTTP 500 spike"]`)
  - `metricsSnapshot`: `MetricsSnapshot` (latency, error rate)
  - `logSnippet`: `String` (raw log entry containing the `"ERROR"` keyword)
- **Invariants**: `symptoms` must contain at least 1 symptom entry; `logSnippet` must not be blank.

#### `MetricsSnapshot`
- **Description**: Quantitative operational metrics at failure time.
- **Fields**:
  - `errorRate`: `double` (between `0.0` and `1.0`)
  - `p99LatencyMs`: `long` (>= 0)

#### `DiagnosticReport`
- **Description**: Result of LLM-driven root cause analysis.
- **Fields**:
  - `rootCauseSummary`: `String` (succinct root cause explanation)
  - `affectedFile`: `String` (e.g., `"src/main/java/info/touret/mock/PaymentProcessor.java"`)
  - `affectedLine`: `int` (line number, > 0)
  - `failureMechanism`: `String` (detailed explanation of why the defect occurs)
  - `confidenceScore`: `double` (between `0.0` and `1.0`)

#### `CandidateRemediation`
- **Description**: Proposed code modification generated by the remediation agent.
- **Fields**:
  - `gitBranch`: `String` (e.g., `"fix/INC-8492-null-check"`)
  - `unifiedDiff`: `String` (unified diff format)
  - `testResult`: `SandboxTestResult` (verification output from sandbox)

#### `SandboxTestResult`
- **Description**: Automated test suite execution metrics from the isolated container.
- **Fields**:
  - `testsRun`: `int` (>= 1)
  - `failures`: `int` (must be 0 for passing)
  - `errors`: `int` (must be 0 for passing)
  - `skipped`: `int` (>= 0)
  - `executionTimeMs`: `long` (>= 0)
- **Behavior**: `boolean isSuccess() { return failures == 0 && errors == 0 && testsRun > 0; }`

#### `HumanApprovalRequest`
- **Description**: Headless approval payload exposed during `INPUT_REQUIRED` state.
- **Fields**:
  - `required`: `boolean` (always `true` when status is `INPUT_REQUIRED`)
  - `actionsAllowed`: `List<String>` (`["APPROVE", "REJECT"]`)
  - `promptMessage`: `String` ("Review the patch for INC-8492. Do you approve deployment?")
  - `decision`: `ApprovalDecision` (optional; `null` until submitted)
  - `decidedBy`: `String` (reviewer username/identity, optional)
  - `decidedAt`: `Instant` (optional)
  - `reviewerNotes`: `String` (optional)

#### `ApprovalDecision` (Enum)
- `APPROVE`: Transitions task to `COMPLETED` and pushes the patch to target repo.
- `REJECT`: Transitions task to `REJECTED` and discards the candidate branch.

---

## 2. Inbound and Outbound Domain Ports (Hexagonal SPIs)

Every agent defines its interfaces in `domain.port.inbound` and `domain.port.outbound` with zero framework dependencies:

### 2.1. Agent Sentinel Ports
- **Inbound Ports (`domain.port.inbound`)**:
  - `IngestTelemetryUseCase`: Evaluates raw logs/metrics or triggered polling cycles against the static `"ERROR"` detection rule.
  - `QuerySentinelStatusUseCase`: Returns current active lock state and task ID.
  - `ListSentinelTasksUseCase`: Returns a collection of all detected incident tasks (`List<IncidentTask>`).
- **Outbound Ports (`domain.port.outbound`)**:
  - `LokiLogsPort`: Queries recent log entries from Loki for a given service (`mock-target-app`).
  - `PrometheusMetricsPort`: Queries error rate and latency metrics snapshots from Prometheus.
  - `A2aTaskDispatcherPort`: Dispatches the initialized `IncidentTask` to `agent-diagnostic`.

### 2.2. Agent Diagnostic Ports
- **Inbound Ports (`domain.port.inbound`)**:
  - `PerformDiagnosisUseCase`: Orchestrates root cause investigation on incoming `IncidentTask`.
  - `ListDiagnosticTasksUseCase`: Returns all tasks processed by the diagnostic agent (`List<IncidentTask>`).
- **Outbound Ports (`domain.port.outbound`)**:
  - `DiagnosticLlmPort`: Interacts with Google Gemini (single-pass) to generate `DiagnosticReport` from logs and metrics.
  - `A2aTaskDispatcherPort`: Dispatches the diagnosed `IncidentTask` to `agent-remediation`.

### 2.3. Agent Remediation Ports
- **Inbound Ports (`domain.port.inbound`)**:
  - `PrepareRemediationUseCase`: Receives diagnosed task, generates candidate patch, executes sandbox verification, transitions to `INPUT_REQUIRED`.
  - `ProcessHumanApprovalUseCase`: Processes `APPROVE` or `REJECT` decision on task in `INPUT_REQUIRED`.
  - `QueryTaskUseCase`: Returns current task details for headless human review.
  - `ListRemediationTasksUseCase`: Returns a list of all remediation tasks, optionally filtered by `TaskStatus` (`List<IncidentTask>`).
  - `ListRemediationsUseCase`: Returns all candidate code remediations with git diffs and test results (`List<CandidateRemediation>`).
- **Outbound Ports (`domain.port.outbound`)**:
  - `RemediationLlmPort`: Interacts with Google Gemini (single-pass) to generate source patch diff.
  - `GitRepositoryPort`: Clones, branches, commits, pushes, or discards branches on the remote Git server in Docker Compose.
  - `SandboxExecutionPort`: Executes `mvn clean test` in an ephemeral container mount and parses test results.

---

## 3. Validation & Business Invariants

1. **Single-Pass Remediation Rule**: A task in `WORKING` remediation state allows exactly 1 patch generation and 1 sandbox test execution. If `isSuccess()` is `false`, the task **must immediately** transition to `Failed(errorLog)`. No autonomous retry transitions are permitted.
2. **Single Active Task Lock**: Sentinel maintains an in-memory atomic state:
   - If an incident is active in the mesh (`SUBMITTED`, `WORKING`, `INPUT_REQUIRED`), any newly received log lines matching `"ERROR"` are discarded.
   - Once a task transitions to a terminal state (`COMPLETED`, `REJECTED`, `FAILED`), the lock is released.
3. **No Unvetted Deployments**: Transition to `COMPLETED` requires an explicit `APPROVE` decision from a human operator.
