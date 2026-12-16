# Spec Delta: Incident Response Mesh

## Purpose
The Incident Response Mesh provides an autonomous multi-agent incident response system capable of detecting production degradations or outages from telemetry streams, performing automated root cause analysis via LLM correlation, generating and verifying source code patches in an isolated execution sandbox, and enforcing human-in-the-loop review gates prior to deployment.

## ADDED Requirements

### Requirement: Automated Telemetry Tracking and Anomaly Detection
The system MUST continuously monitor logs and metrics from the remote platform, detect anomalies using a static `"ERROR"` rule, and MUST create an incident task in `SUBMITTED` status with a unique identifier and telemetry snapshot.

#### Scenario: Anomaly Detection on Error Log
- **WHEN** the mock platform or simulation script emits an error log containing "ERROR"
- **THEN** Sentinel detects the log, captures a telemetry snapshot (service, symptoms, error metrics, log snippet), and creates an incident task with status `SUBMITTED`.

#### Scenario: Synthetic Telemetry Generation
- **WHEN** the telemetry simulation script executes against the mock platform
- **THEN** synthetic transaction requests and pseudo-random error logs are continuously produced and ingested into Loki and Prometheus.

### Requirement: Single Active Incident Processing
The system MUST enforce a single-active-incident lock, ignoring subsequent `ERROR` triggers while an incident task is currently active (`SUBMITTED`, `WORKING`, or `INPUT_REQUIRED`).

#### Scenario: Concurrent Incident Trigger Rejection
- **WHEN** an incident task is actively in progress and a new error log is detected
- **THEN** the system ignores the new trigger and preserves the existing active incident lock until a terminal state (`COMPLETED`, `REJECTED`, or `FAILED`) is reached.

### Requirement: Automated Root Cause Analysis via LLM
The system MUST correlate error logs, stack traces, and operational metrics using Google Gemini in a single pass to produce a structured diagnostic report.

#### Scenario: Successful Diagnostic Report Generation
- **WHEN** a `SUBMITTED` task is dispatched to the diagnostic agent
- **THEN** the task transitions to `WORKING`, analyzes the stack trace and metrics, and produces a `DiagnosticReport` containing affected component, root cause summary, failure mechanism, and confidence score.

#### Scenario: Diagnosis Failure Handling
- **WHEN** the diagnostic analysis cannot identify a deterministic failure pattern
- **THEN** the task transitions to `FAILED` with an explanatory diagnostic report requesting manual investigation.

### Requirement: Automated Patch Generation and Isolated Sandbox Verification
The system MUST generate a candidate source code patch on an isolated branch and execute the project test suite inside an isolated Docker sandbox container in a single linear pass (exactly 1 patch generation attempt and 1 test run).

#### Scenario: Successful Patch Generation and Verification
- **WHEN** a valid diagnostic report is received by the remediation agent
- **THEN** the agent checks out the sample target repository on an isolated branch, applies the patch, executes tests in the sandbox, and on passing tests attaches the diff and test summary and transitions to `INPUT_REQUIRED`.

#### Scenario: Sandbox Verification Failure
- **WHEN** the generated patch causes compilation errors, test failures, or regressions
- **THEN** the remediation agent immediately transitions the task to `FAILED` with failure logs without attempting retry loops.

### Requirement: Human-in-the-Loop Review and Controlled Deployment
The system MUST halt automated execution in the `INPUT_REQUIRED` state and expose headless REST API endpoints allowing operators to inspect the review package (code diff, test report, RCA) and submit an `APPROVE` or `REJECT` decision.

#### Scenario: Operator Approval and Fix Deployment
- **WHEN** an authorized reviewer submits an `APPROVE` decision via `POST /api/remediation/tasks/{taskId}/approval`
- **THEN** the task transitions to `COMPLETED` and pushes/merges the approved patch to the target Git repository.

#### Scenario: Operator Rejection and Candidate Discard
- **WHEN** a reviewer submits a `REJECT` decision via `POST /api/remediation/tasks/{taskId}/approval`
- **THEN** the task transitions to `REJECTED`, discards the candidate branch, and notes the reviewer's feedback.

### Requirement: A2A Task Protocol and Immutable Lifecycle Audit
The system MUST manage tasks using the formal A2A state lifecycle (`SUBMITTED` -> `WORKING` -> `INPUT_REQUIRED` -> `COMPLETED`, terminal `FAILED`, `REJECTED`) and maintain an immutable audit trail of all state transitions and outputs.

#### Scenario: Lifecycle Audit Trail
- **WHEN** a task transitions between states across sentinel, diagnostic, and remediation agents
- **THEN** all timestamps, agent identities, diagnostic payloads, candidate diffs, test summaries, and approval decisions are recorded in the task history.
