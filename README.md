# Observability Multi-Agent Mesh

An autonomous, multi-agent incident response mesh for automated anomaly detection, root cause analysis (RCA), and safe sandboxed remediation with Human-in-the-Loop (HITL) approval.

Built strictly in accordance with [AGENTS.md](AGENTS.md) and Hexagonal / Onion Architecture rules.

---

## 🏗 Architecture & Modules

```
observability-multi-agent-mesh/
├── infrastructure/            # Remote Docker Compose platform & Grafana Stack
│   ├── docker-compose.yml     # Prometheus, Loki, Grafana, Git server
│   ├── grafana/               # Provisioned datasources and dashboards
│   ├── prometheus/            # Scrape configs for target apps
│   └── mock-target-app/       # Cobaye application with intentional defect & simulator
├── agent-sentinel/            # Module 1: Ingestion, log surveillance & alerting
├── agent-diagnostic/          # Module 2: Root cause analysis via Google Gemini
└── agent-remediation/         # Module 3: Sandbox testing, patching & HITL review gate
```

### Port Allocations
- **Agent Sentinel**: `http://localhost:8081`
- **Agent Diagnostic**: `http://localhost:8082`
- **Agent Remediation**: `http://localhost:8083`
- **Mock Target App**: `http://localhost:8080`
- **Prometheus**: `http://localhost:9090`
- **Loki**: `http://localhost:3100`
- **Grafana**: `http://localhost:3000` (admin / admin)
- **Git Server**: `http://localhost:3002/mock-target-app.git`

---

## 🚀 Quickstart

### 1. Prerequisites
- JDK 25 (or JDK 21+)
- Docker & Docker Compose
- Google Gemini API Key: `export GEMINI_API_KEY="your-key"`

### 2. Launch Local Observability Stack
```bash
docker compose -f infrastructure/docker-compose.yml up -d
```

### 3. Build & Run Unit Tests
```bash
mvn clean test
```
All ArchUnit architecture tests execute and verify zero layer violations across all three modules.

### 4. Run the Mesh Agents
In separate terminal windows:
```bash
# Terminal 1: Sentinel
mvn -pl agent-sentinel quarkus:dev

# Terminal 2: Diagnostic
mvn -pl agent-diagnostic quarkus:dev

# Terminal 3: Remediation
mvn -pl agent-remediation quarkus:dev
```

### 5. Generate On-The-Fly Errors
```bash
cd infrastructure/mock-target-app
./simulate-load-and-errors.sh
```

---

## 🌐 Headless REST API Reference

### Sentinel Agent (`:8081`)
- `POST /api/sentinel/logs` — Ingest log line (triggers on `"ERROR"` keyword)
- `GET /api/sentinel/status` — Query Sentinel lock status
- `GET /api/sentinel/tasks` — List all incident tasks detected by Sentinel

### Diagnostic Agent (`:8082`)
- `POST /api/diagnostic/tasks` — Submit task for Gemini RCA
- `GET /api/diagnostic/tasks` — List all diagnosed tasks
- `GET /api/diagnostic/tasks/{taskId}` — Get detailed RCA diagnostic report

### Remediation Agent (`:8083`)
- `POST /api/remediation/tasks` — Submit diagnosed task for patch generation & sandbox test
- `GET /api/remediation/tasks` — List all remediation tasks (`?status=INPUT_REQUIRED`)
- `GET /api/remediation/tasks/{taskId}` — Inspect candidate patch, diff, and test results
- `GET /api/remediation/remediations` — List all candidate code patches
- `POST /api/remediation/tasks/{taskId}/approval` — Human-in-the-Loop approval gate:
  ```json
  {
    "decision": "APPROVE",
    "decidedBy": "alexandre",
    "reviewerNotes": "Reviewed and approved"
  }
  ```
