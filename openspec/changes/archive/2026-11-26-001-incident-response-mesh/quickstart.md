# Quickstart & End-to-End Validation Guide

**Feature**: Automated Incident Response Mesh (`001-incident-response-mesh`)  
**Date**: 2026-11-26  

---

## 1. Prerequisites

- **Java Development Kit**: JDK 25 (e.g., Eclipse Temurin 25)
- **Container Runtime**: Docker & Docker Compose v2+
- **Build Tool**: Maven 3.9+ (or included `./mvnw`)
- **Google Cloud SDK & Authentication (prior to startup)**:
  Authenticate via Google Cloud Application Default Credentials (ADC) before starting the agent mesh:
  ```bash
  # Authenticate Google Cloud ADC prior to startup
  gcloud auth application-default login

  # Set your target Google Cloud Project ID and Vertex AI Region
  export GCP_PROJECT_ID="your-gcp-project-id"
  export GCP_LOCATION="us-central1"
  ```
  *(Alternatively run `infrastructure/scripts/setup-gcloud-auth.sh` which validates or executes the authentication check).*

---

## 2. Infrastructure Setup (Grafana Stack + Mock App + Git Server)

Start the full infrastructure environment from the repository root:

```bash
docker compose -f infrastructure/docker-compose.yml up -d
```

Verify services are healthy and accessible:
- **Grafana UI**: `http://localhost:3000` (provisioned dashboards & datasources)
- **Prometheus**: `http://localhost:9090` (scraping `mock-target-app` on `:8080/q/metrics`)
- **Loki**: `http://localhost:3100` (ingesting application logs)
- **Mock Target App**: `http://localhost:8080` (containerized target service)
- **Git Sample Server**: `http://localhost:3002` (hosting `mock-target-app.git`)

---

## 3. Launching the Agent Mesh

In separate terminals:

### Terminal 1: Sentinel Agent (Port 8081)
Monitors Loki logs and Prometheus metrics from the remote platform:
```bash
cd agent-sentinel
./mvnw quarkus:dev -Dquarkus.http.port=8081
```

### Terminal 2: Diagnostic Agent (Port 8082)
Performs single-pass RCA using Google Gemini:
```bash
cd agent-diagnostic
./mvnw quarkus:dev -Dquarkus.http.port=8082
```

### Terminal 3: Remediation Agent (Port 8083)
Interacts with the Docker Compose Git server and executes container sandbox tests:
```bash
cd agent-remediation
./mvnw quarkus:dev -Dquarkus.http.port=8083
```

---

## 4. End-to-End Scenario: On-the-Fly Telemetry & Incident Lifecycle

### Step 1: Run the Telemetry & Error Simulation Script
Execute the simulation script to generate dumb transaction values on the fly and periodically inject random errors:

```bash
cd infrastructure/mock-target-app
./simulate-load-and-errors.sh
```

**What the script does**:
- Continuously sends synthetic requests with random values to `http://localhost:8080/api/payments`.
- Intermittently sends invalid payloads (e.g., null account identifier) which trigger an unhandled `NullPointerException` and log entry:
  `2026-11-26 10:00:00 [ERROR] NullPointerException in PaymentProcessor.java:42 account was null`
- Emits metric points scraped by Prometheus and logs streamed into Loki.

---

### Step 2: Automated Anomaly Tracking in Sentinel
- Sentinel tracks the Loki log stream.
- Detecting the keyword `ERROR`, Sentinel immediately:
  1. Captures a `TelemetrySnapshot` with the log extract and Prometheus error-rate snapshot.
  2. Sets the atomic mesh lock to prevent duplicate incident processing.
  3. Dispatches an A2A task in `SUBMITTED` state to `agent-diagnostic`.

---

### Step 3: Diagnostic Analysis & Remediation Sandbox Execution
1. `agent-diagnostic` transitions the task to `WORKING`.
2. `agent-diagnostic` invokes Google Gemini (`gemini-2.5-flash`), identifying that `PaymentProcessor.java` line 42 lacked a null check on `account`.
3. `agent-diagnostic` forwards the diagnosed task to `agent-remediation`.
4. `agent-remediation` clones `mock-target-app` from `http://localhost:3002/mock-target-app.git`, creates branch `fix/INC-xxxx`, generates a source patch adding the null guard, and runs `mvn clean test` in an ephemeral Docker container.
5. All tests pass with 0 failures and 0 regressions.
6. The task transitions to `INPUT_REQUIRED`.

---

### Step 4: Headless Review & Inspection
Inspect the list of all remediation tasks:

```bash
curl -s http://localhost:8083/api/remediation/tasks | jq .
```

List all generated candidate remediations (branches, diffs, test summaries):

```bash
curl -s http://localhost:8083/api/remediation/remediations | jq .
```

Query specific task details:

```bash
curl -s http://localhost:8083/api/remediation/tasks/<TASK_ID> | jq .
```

**Expected JSON response**:
- `"status": "INPUT_REQUIRED"`
- `"diagnosis.rootCauseSummary"`: Details the null-pointer exception on line 42.
- `"remediation.diff"`: Unified diff showing the null check added to `PaymentProcessor.java`.
- `"remediation.testResults"`: Shows tests passed with 0 failures.
- `"humanApproval.required": true`

---

### Step 5: Submit Approval Decision (HITL Gate)
Approve deployment through the headless endpoint:

```bash
curl -i -X POST http://localhost:8083/api/remediation/tasks/<TASK_ID>/approval \
  -H "Content-Type: application/json" \
  -d '{
    "decision": "APPROVE",
    "decidedBy": "alexandre",
    "reviewerNotes": "Patch reviewed and verified."
  }'
```

**Verification**:
- HTTP `200 OK` response with status `"COMPLETED"`.
- The fix is merged and pushed to `master`/`main` on the Docker Compose Git server (`http://localhost:3002/mock-target-app.git`).
- Sentinel releases the active task lock and resumes monitoring.
