# Technical Research & Architecture Decisions: Incident Response Mesh

**Feature**: Automated Incident Response Mesh (`001-incident-response-mesh`)  
**Date**: 2026-11-26  
**Status**: Completed  

---

## 1. Remote Observability Platform: The Grafana Stack in Docker Compose

- **Decision**: Deploy the full local observability infrastructure using Docker Compose under `infrastructure/`:
  1. **Prometheus** (`prom/prometheus:latest` on port `9090`): Scrapes operational metrics (request rates, error rates, latencies) from `mock-target-app`. Scrape configs provisioned in `infrastructure/prometheus/prometheus.yml`.
  2. **Loki** (`grafana/loki:latest` on port `3100`): Ingests and indexes structured application logs emitted by `mock-target-app`.
  3. **Grafana** (`grafana/grafana:latest` on port `3000`): Visualizes service health, error rates, and log streams via provisioned datasources and dashboards in `infrastructure/grafana/`.
  4. **Lightweight Git Server** (`rockstorm/git-server` or minimal Git HTTP container on port `3002`): Hosts the remote sample repository `mock-target-app.git` pre-loaded with source code and tests.
  5. **Mock Target Application** (`mock-target-app` on port `8080`): A containerized Quarkus/Java application exposing `/q/metrics` for Prometheus and streaming logs to Loki.
- **Rationale**: 
  - Directly matches `AGENTS.md` Sections 2 and 3 and the user directive (*"The remote system must be provided through Docker compose in the infrastructure folder. Use the Grafana stack"*).
  - Provides a self-contained, reproducible, industry-standard SRE environment.
- **Alternatives Considered**:
  - *Standalone in-memory metrics/logs*: Rejected because the user specifically mandated the Grafana stack (Prometheus + Loki + Grafana) in Docker Compose.
  - *Cloud observability SaaS (Datadog, Dynatrace)*: Rejected due to external credentials, network dependency, and cost.

---

## 2. On-the-Fly Telemetry & Random Error Simulation Script

- **Decision**: Provide a simple script (`infrastructure/mock-target-app/simulate-load-and-errors.sh`) that:
  - Generates continuous HTTP requests against `mock-target-app` with dumb synthetic payloads (healthy transactions).
  - Periodically injects random failure inputs (e.g., requests with `account=null` or triggering edge-case endpoints) on the fly, producing real `NullPointerException` stacktraces, `[ERROR]` log entries in Loki, and error rate spikes in Prometheus.
- **Rationale**:
  - Fulfills user requirement: *"Generate dumb values on the fly which simulate random errors using a simple script"*.
  - Keeps the generator script dead-simple (bash/curl loop with a random seed) without external load-testing frameworks (k6, JMeter).
- **Alternatives Considered**:
  - *k6 / Locust*: Rejected as over-complicated for generating dumb values and random errors on the fly.
  - *Hardcoded mock cron inside the agent*: Rejected because telemetry must realistically originate from the remote containerized target application.

---

## 3. Telemetry Tracking in Sentinel (Prometheus & Loki Outbound Adapters)

- **Decision**: In `agent-sentinel`, implement outbound ports `PrometheusMetricsPort` and `LokiLogsPort` residing in `infrastructure.adapter.outbound.metrics`:
  - `LokiAdapter`: Periodically polls Loki API (`GET /loki/api/v1/query_range?query={service="mock-target-app"}`) to inspect recent log lines. Performs static substring check for the keyword `"ERROR"`.
  - `PrometheusAdapter`: Queries Prometheus instant vector (`GET /api/v1/query?query=rate(http_requests_total{status=~"5.."}[1m])`) to capture the point-in-time metrics snapshot.
  - An atomic single-task lock ensures Sentinel drops new triggers while an incident task is currently in progress across the mesh (`SUBMITTED`, `WORKING`, `INPUT_REQUIRED`).
- **Rationale**:
  - Encapsulates Prometheus and Loki HTTP queries completely within infrastructure adapters behind pure domain SPIs.
  - Static substring `"ERROR"` satisfies the simplicity requirement while querying real Loki log storage.

---

## 4. LLM Diagnostic & Remediation Architecture (Gemini 2.5 Flash via Vertex AI & gcloud ADC)

- **Decision**: Use `io.quarkiverse.langchain4j:quarkus-langchain4j-vertex-ai-gemini` with `gemini-2.5-flash`:
  - **Authentication**: Google Cloud Application Default Credentials (ADC) populated prior to service startup via `gcloud auth application-default login` (or `gcloud auth application login`), removing dependency on manual API keys (`GEMINI_API_KEY`).
  - **Configuration**: `quarkus.langchain4j.vertexai.gemini.project-id=${GCP_PROJECT_ID:dummy-project}`, `quarkus.langchain4j.vertexai.gemini.location=${GCP_LOCATION:us-central1}`, `temperature = 0.0`, `max-output-tokens = 4096`.
  - **Diagnostic**: Receives the Loki log stacktrace + Prometheus metrics snapshot. Prompts Vertex AI Gemini to locate the faulty class, method, and line, returning a structured JSON root-cause record.
  - **Remediation**: Clones `mock-target-app` from the Docker Compose Git server, creates branch `fix/<incidentId>`, prompts Vertex AI Gemini for the minimal source patch, and writes the diff.
  - Single-pass linear execution: exactly 1 patch generation attempt, zero autonomous multi-turn loops.
- **Rationale**: Vertex AI with Google Cloud ADC aligns with enterprise Google Cloud authentication best practices. `gcloud auth application-default login` allows seamless developer and SRE local authentication prior to starting the agents without storing or distributing raw API keys. Temperature 0.0 guarantees determinism and reproducibility.
- **Alternatives Considered**:
  - *Google AI Studio API Key (`quarkus-langchain4j-ai-gemini`)*: Replaced in favor of Google Cloud ADC (`gcloud auth application-default login`) for enhanced security and enterprise GCP IAM governance.

---

## 5. Sandboxed Test Verification & Git Integration

- **Decision**:
  - Git operations execute via JGit or Git CLI against `http://git-server:3002/mock-target-app.git` (within Docker network) or `http://localhost:3002/mock-target-app.git` (from host).
  - Verification runs `mvn clean test` in an ephemeral container mount via Testcontainers/Docker.
  - On test failure: task transitions immediately to `FAILED` with surefire logs.
  - On test pass: task transitions to `INPUT_REQUIRED`, exposing diff and test summary via headless REST API (`GET /api/remediation/tasks/{id}`).
- **Rationale**: Complies with single-pass verification and sandbox isolation rules in `AGENTS.md`.

---

## 6. ArchUnit & Hexagonal Onion Rules

- **Decision**: ArchUnit tests (`ArchitectureTest.java`) in all 3 agent modules validate:
  - Onion architecture layers: `domain` (model, port, service, exception), `application` (usecase), `infrastructure` (adapter).
  - Absolute ban of `jakarta.*`, `io.quarkus.*`, `com.fasterxml.jackson.*` in `domain`.
  - Constructor injection exclusively (0 `@Inject` on fields).
  - 0 ArchUnit violations allowed.
