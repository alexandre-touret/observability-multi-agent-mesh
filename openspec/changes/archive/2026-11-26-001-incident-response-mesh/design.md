# Design: Automated Incident Response Mesh

## Context
This design establishes the technical architecture and component contracts for an autonomous multi-agent incident response mesh. The mesh operates across three distinct Quarkus modules adhering strictly to Hexagonal (Ports & Adapters / Onion) Architecture as specified in `AGENTS.md`.

Authentication with Google Gemini utilizes Google Cloud Application Default Credentials (`gcloud auth application-default login`) via Vertex AI (`quarkus-langchain4j-vertex-ai-gemini`), avoiding API keys.

## Goals / Non-Goals

**Goals:**
- Autonomous anomaly detection from Loki logs and Prometheus metrics within 5 seconds of error occurrence.
- Root Cause Analysis (RCA) correlating stack traces and metrics via Google Gemini 2.5 Flash within 60 seconds.
- Single-pass candidate patch generation and Docker sandbox validation with zero regressions.
- Strict Human-in-the-Loop review and approval gate exposed via headless REST API before applying fixes.
- Enforce strict Hexagonal / Onion Architecture verified via ArchUnit across all modules.

**Non-Goals:**
- Complex autonomous multi-pass retry loops or evolutionary patching (single-pass linear pipeline strictly enforced).
- Graphical Web UI (headless REST API endpoints only).
- Concurrent incident handling (single active incident lock strictly enforced).

## Decisions

### 1. Hexagonal Architecture with Strict Onion Isolation
- **Domain**: Pure business entities, value objects, and SPI port interfaces with zero framework dependencies (no Quarkus, no Jakarta, no LangChain4j).
- **Application**: Inbound use case implementations orchestrating domain workflows.
- **Infrastructure**: Adapters for REST, A2A communication, LangChain4j LLM, Prometheus, Loki, JGit, and Testcontainers.
- Verified by ArchUnit tests in every module.

### 2. A2A Communication and State Lifecycle
- Standardized task state progression: `SUBMITTED` -> `WORKING` -> `INPUT_REQUIRED` -> `COMPLETED`.
- Terminal error states: `FAILED` and `REJECTED`.
- Immutable audit trail captured in task state history.

### 3. Static Keyword Detection & Single Active Incident Policy
- Sentinel monitors Loki for the static keyword `"ERROR"`.
- When detected, Sentinel captures a `TelemetrySnapshot` and atomically acquires a single-incident lock.
- Any new errors detected while an incident is active are ignored until terminal state is reached.

### 4. Single-Pass Vertex AI Gemini Diagnosis
- Diagnostic agent invokes Google Gemini 2.5 Flash via `quarkus-langchain4j-vertex-ai-gemini` with temperature 0.0 and zero few-shot examples for deterministic single-pass diagnosis.
- Produces a structured `DiagnosticReport` identifying root cause summary, affected file, affected line number, failure mechanism, and confidence score.

### 5. Single-Pass Sandbox Remediation & HITL Gate
- Remediation agent checks out target repo, applies patch, and executes test suites inside an isolated container.
- If tests pass, status transitions to `INPUT_REQUIRED` and waits for operator approval (`POST /api/remediation/tasks/{id}/approval`).
- On approval (`APPROVE`), patch is merged to target repository and status becomes `COMPLETED`.
- On rejection (`REJECT`), candidate branch is discarded and status becomes `REJECTED`.
- On test failure during sandbox run, status immediately transitions to `FAILED` with zero autonomous retries.

## Risks / Trade-offs
- **Single-Pass Limitation**: Fixes that fail on the first attempt transition directly to `FAILED` without attempting self-correction; this simplifies reasoning and eliminates retry storms, but requires manual intervention when the LLM's first candidate patch fails.
- **Single-Incident Concurrency**: High-concurrency incident spikes are dropped while an incident is active; accepted by design under the simplicity principle.
