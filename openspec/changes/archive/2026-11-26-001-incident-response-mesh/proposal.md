# Proposal: Automated Incident Response Mesh

## Why
Production incident management in distributed microservices environments requires rapid triage, precise root cause analysis (RCA), and verified safe code remediation to minimize downtime. Traditional manual triage is prone to delay and human error, while unverified hotfixes risk introducing regression defects into production.

The goal of this change is to deliver an autonomous, multi-agent incident response mesh with automated telemetry tracking, LLM-based root cause analysis (Google Gemini via Vertex AI ADC), isolated single-pass sandbox patch verification, and Human-in-the-Loop review gates prior to deployment.

## What Changes
- **Sentinel Agent (`agent-sentinel`)**: Continuous ingestion of logs and metrics from a remote Docker Compose platform; static `"ERROR"` keyword incident detection; atomic single-active-incident locking; dispatching tasks via A2A protocol.
- **Diagnostic Agent (`agent-diagnostic`)**: Single-pass root cause analysis correlating error logs and stack traces using Google Gemini 2.5 Flash via Vertex AI ADC (`quarkus-langchain4j-vertex-ai-gemini`).
- **Remediation Agent (`agent-remediation`)**: Automated checkout of target repository from a lightweight Git server; candidate patch generation; containerized execution of test suites inside an isolated Docker sandbox; headless REST API for Human-in-the-Loop review and approval.
- **Infrastructure (`infrastructure/`)**: Multi-container Docker Compose environment provisioning Prometheus, Loki, Grafana, a lightweight Git server, a cobaye target application (`mock-target-app`) with an intentional defect, and an on-the-fly telemetry/error simulation script.

## Capabilities

### New Capabilities
- `incident-response-mesh`: Autonomous incident detection, diagnosis, sandboxed remediation, and human approval workflow across a multi-agent mesh.

## Impact
- New multi-module Maven workspace (`agent-sentinel`, `agent-diagnostic`, `agent-remediation`, `infrastructure/mock-target-app`).
- Strict Hexagonal / Onion Architecture enforced by ArchUnit tests.
- Docker Compose local runtime dependencies (Prometheus, Loki, Grafana, Git server).
- Google Cloud Application Default Credentials (ADC) for Gemini LLM calls.
