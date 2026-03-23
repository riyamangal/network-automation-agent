# 🎬 Network Automation Agent — Disney GNEO POC

An AI-powered network anomaly detection and automated remediation platform,
built to simulate the **NetDevOps transformation** described in Disney's
Global Network Engineering and Operations (GNEO) engineering charter.

> *"The full stack Software Engineer for Network Automation and Tools plays a critical role in
> designing, developing, and implementing enterprise-scale automation platforms, network tooling,
> and observability frameworks... integrating AI/ML technologies into our orchestration platform."*
> — Disney Sr Software Engineer I (GNEO), Job ID 10141490

---

## What This Does

This Spring Boot application implements the core pipeline Disney's GNEO team wants to build:

```
Network Telemetry  →  Anomaly Detection Engine  →  AI Orchestration  →  Remediation Runbook
   (simulated           (rule-based, threshold         (Claude API)         (structured,
  device metrics)        + compound analysis)                              actionable output)
```

### Key Capabilities

| Capability | Details |
|---|---|
| **Telemetry Ingestion** | Simulates gRPC/Kafka telemetry from Disney network nodes (routers, switches, firewalls, load balancers across ESPN, Disney+, Hulu, Parks zones) |
| **Anomaly Detection** | Rule-based engine detects: HIGH_LATENCY, PACKET_LOSS, BANDWIDTH_SATURATION, HIGH_ERROR_RATE, BGP_INSTABILITY, LINK_FAILURE, COMPOUND |
| **AI Runbook Generation** | Claude API generates structured, context-aware remediation runbooks with root cause analysis, diagnostic CLI commands, and escalation paths |
| **Parallel Processing** | CompletableFuture-based concurrent runbook generation — multiple anomalies processed simultaneously |
| **REST API** | Self-service endpoints for triggering scans, filtering runbooks by severity/zone |
| **Scheduled Automation** | Automatic telemetry scans every 60 seconds (simulating live polling) |
| **Observability** | Spring Actuator endpoints for health, metrics |
| **Demo Mode** | Runs fully without an API key — generates realistic demo runbooks for every anomaly type |

---

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                  Network Automation Agent                    │
│                                                              │
│  ┌──────────────────┐    ┌───────────────────────────────┐  │
│  │  MockTelemetryFeed│    │     REST API Controller        │  │
│  │  (Kafka/gRPC sim) │    │  POST /scan                    │  │
│  └────────┬─────────┘    │  GET  /runbooks                │  │
│           │               │  GET  /runbooks/{id}           │  │
│           ▼               │  GET  /anomalies/detect        │  │
│  ┌──────────────────┐    └───────────────┬───────────────┘  │
│  │ AnomalyDetection │                    │                   │
│  │    Service        │◄───────────────────┘                  │
│  └────────┬─────────┘                                        │
│           │  List<NetworkAnomaly>                            │
│           ▼                                                  │
│  ┌──────────────────────────────┐                           │
│  │     OrchestrationService     │                           │
│  │  CompletableFuture parallel  │                           │
│  │  runbook generation          │                           │
│  └────────┬─────────────────────┘                           │
│           │  async per anomaly                               │
│           ▼                                                  │
│  ┌──────────────────┐    ┌──────────────────────────────┐  │
│  │  RemediationAgent │───►│  Claude API (claude-sonnet)  │  │
│  │  (AI Orchestrator)│    │  Structured JSON runbook     │  │
│  └──────────────────┘    └──────────────────────────────┘  │
│           │                                                  │
│           ▼                                                  │
│  ┌──────────────────┐                                       │
│  │  RunbookStore    │  (ConcurrentHashMap → prod: Postgres) │
│  └──────────────────┘                                       │
└─────────────────────────────────────────────────────────────┘
```

---

## Disney Service Zones Simulated

The mock telemetry feed includes nodes across Disney's actual business lines,
making the AI's impact assessments realistic:

| Zone | Business Line |
|---|---|
| `DisneyPlus-Streaming` | Disney+ streaming infrastructure |
| `ESPN-Live-Broadcast` | ESPN live sports broadcast network |
| `Hulu-AdDelivery` | Hulu ad delivery platform |
| `Hulu-Backend-API` | Hulu backend API gateway |
| `Parks-PointOfSale` | Walt Disney World / Disneyland POS systems |
| `ABC-News-Streaming` | ABC News digital streaming |

---

## Getting Started

### Prerequisites
- Java 17+
- Maven 3.8+
- (Optional) Anthropic API key for live AI runbooks

### Run in Demo Mode (no API key needed)

```bash
git clone https://github.com/riyamangal/network-automation-agent.git
cd network-automation-agent
mvn spring-boot:run
```

The agent starts, runs an initial telemetry scan, and generates demo runbooks.

### Run with Live Claude AI

```bash
export ANTHROPIC_API_KEY=your_key_here
mvn spring-boot:run
```

### Run Tests

```bash
mvn test
```

---

## API Reference

### Trigger a Full Scan
```bash
curl -X POST http://localhost:8080/api/v1/network-agent/scan | jq .
```

**Response:**
```json
{
  "success": true,
  "anomaliesDetected": 5,
  "runbooksGenerated": 5,
  "message": "Detected 5 anomalies, generated 5 runbooks",
  "data": [
    {
      "runbookId": "...",
      "nodeId": "edge-sw-ESPN-03",
      "serviceZone": "ESPN-Live-Broadcast",
      "severity": "CRITICAL",
      "rootCauseAnalysis": "High error rate and packet loss on ESPN broadcast switch...",
      "immediateActions": ["Step 1: ...", "Step 2: ..."],
      "diagnosticCommands": ["show interface GigE0/1", "..."],
      "escalationPath": "Page Network Operations Lead within 10 minutes...",
      "estimatedResolutionTime": "15-30 minutes",
      "aiModel": "claude-sonnet-4-20250514"
    }
  ]
}
```

### Get All Runbooks
```bash
curl http://localhost:8080/api/v1/network-agent/runbooks | jq .
```

### Filter by Severity
```bash
curl "http://localhost:8080/api/v1/network-agent/runbooks?severity=CRITICAL" | jq .
```

### Filter by Service Zone
```bash
curl "http://localhost:8080/api/v1/network-agent/runbooks?serviceZone=ESPN-Live-Broadcast" | jq .
```

### View Raw Telemetry
```bash
curl http://localhost:8080/api/v1/network-agent/telemetry/sample | jq .
```

### Detection Only (no AI)
```bash
curl http://localhost:8080/api/v1/network-agent/anomalies/detect | jq .
```

---

## Sample AI-Generated Runbook

```
NODE:     edge-sw-ESPN-03 (SWITCH) at Bristol-CT-DC
ZONE:     ESPN-Live-Broadcast
SEVERITY: CRITICAL

ROOT CAUSE ANALYSIS:
  High interface error rate (142/min) combined with 8.2% packet loss and 91%
  bandwidth utilisation indicates a duplex mismatch or a failing SFP transceiver
  on interface GigE0/1. The CRC errors (18) in raw metrics suggest a physical
  layer issue rather than congestion alone.

IMPACT ASSESSMENT:
  ESPN Live Broadcast zone is at high risk of stream quality degradation.
  At 8.2% packet loss, live sports streams will experience visible artefacts,
  buffering, and potential complete outage if packet loss increases further.
  This is a P1-severity event during any live broadcast window.

IMMEDIATE ACTIONS:
  Step 1: Check interface GigE0/1 for errors — compare input/output duplex settings
  Step 2: Inspect SFP transceiver — look for DOM (Digital Optical Monitoring) alerts
  Step 3: If SFP fault confirmed, failover traffic to redundant interface immediately
  Step 4: Notify ESPN broadcast operations team of potential stream degradation
  Step 5: Open P1 incident; engage remote hands if SFP swap is needed

DIAGNOSTIC COMMANDS:
  show interface GigE0/1           — check duplex, speed, CRC errors
  show interface GigE0/1 transceiver  — check optical power levels (DOM)
  show log | include GigE0/1       — correlate error timeline
  show cdp neighbors GigE0/1 detail  — verify neighbour speed/duplex

PREVENTION:
  - Enable DOM monitoring alerts on all critical SFPs
  - Audit duplex/speed configuration across all ESPN-zone switches
  - Deploy redundant uplinks with LACP on all P1 broadcast nodes

ESCALATION:  Page Network Operations Lead immediately. If live broadcast is active,
             simultaneously notify ESPN Technology Operations.
ETA:         15-30 minutes
```

---

## Alignment with Disney GNEO Requirements

| Disney JD Requirement | This POC |
|---|---|
| "Break down manual processes into reusable software modules" | `AnomalyDetectionService` + `RemediationAgent` are independent, reusable modules |
| "Integrate units of automation into Disney's Network Automation & Orchestration platform" | `OrchestrationService` acts as the pipeline coordinator |
| "Develop algorithms integrating machine learning and AI technologies" | Claude API integration in `RemediationAgent` |
| "Proven hands-on building AI agents" | Structured AI agent with contextual prompt engineering and JSON output parsing |
| "Build reusable microservices, APIs, and automation solutions" | Spring Boot REST API with clean service layer |
| "Implement monitoring dashboards and KPIs" | Spring Actuator + structured logging; dashboard extension point documented |
| "Design fault-tolerant architectures" | CompletableFuture parallelism; graceful degradation to demo mode on API failure |

---

## Extending This POC

| Extension | How |
|---|---|
| Real telemetry | Replace `MockTelemetryFeed` with a Kafka consumer (`@KafkaListener`) |
| Persistence | Swap `ConcurrentHashMap` for a Spring Data JPA repository (PostgreSQL) |
| Auto-remediation | Add a `RemediationExecutor` that runs safe diagnostic commands via SSH (JSch) |
| Dashboard UI | Add a React frontend consuming the REST API — visualise anomaly heatmap by zone |
| Webhook alerts | Add a `NotificationService` that posts CRITICAL runbooks to Slack/PagerDuty |

---

## Tech Stack

- **Java 17** + **Spring Boot 3.2**
- **WebFlux** (reactive HTTP client for Claude API calls)
- **CompletableFuture** (parallel runbook generation)
- **Claude API** (claude-sonnet — AI runbook generation)
- **Spring Actuator** (health + metrics endpoints)
- **JUnit 5 + AssertJ** (unit tests)
- **Maven**

---

## Author

**Riya Mangal** — Associate Architect | Backend & AI Systems  
[linkedin.com/in/riya-mangal-829538a2](https://linkedin.com/in/riya-mangal-829538a2)  
[github.com/riyamangal](https://github.com/riyamangal)

*Built as a technical POC demonstrating alignment with Disney's GNEO NetDevOps engineering vision.*
