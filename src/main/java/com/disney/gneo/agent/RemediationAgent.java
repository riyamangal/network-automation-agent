package com.disney.gneo.agent;

import com.disney.gneo.model.NetworkAnomaly;
import com.disney.gneo.model.RemediationRunbook;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * AI Remediation Agent — Claude API Integration.
 *
 * This is the AI "brain" of the automation pipeline. For each detected anomaly,
 * it constructs a rich contextual prompt and calls the Claude API to generate
 * a structured remediation runbook.
 *
 * Design principles (aligned with Disney GNEO requirements):
 *  - Structured output: runbooks are parsed into typed fields, not free text blobs
 *  - Context-aware: prompts include service zone impact so AI can assess business severity
 *  - Reusable module: this agent can be wired into any orchestration pipeline
 *  - Responsible AI: AI output is advisory; human escalation path is always included
 *
 * To use: set ANTHROPIC_API_KEY environment variable.
 * No API key = agent runs in DEMO mode with realistic simulated runbooks.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RemediationAgent {

    private static final String CLAUDE_MODEL   = "claude-sonnet-4-20250514";
    private static final String CLAUDE_API_URL = "https://api.anthropic.com";
    private static final int    MAX_TOKENS     = 1500;

    @Value("${anthropic.api.key:DEMO}")
    private String apiKey;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Generates a RemediationRunbook for a given anomaly.
     * Calls Claude API if key is configured, otherwise returns a demo runbook.
     */
    public RemediationRunbook generateRunbook(NetworkAnomaly anomaly) {
        log.info("Generating runbook for anomaly {} on node {} [{}]",
                anomaly.getAnomalyId(), anomaly.getNodeId(), anomaly.getSeverity());

        if ("DEMO".equals(apiKey)) {
            log.warn("ANTHROPIC_API_KEY not set — returning demo runbook for anomaly {}", anomaly.getAnomalyId());
            return generateDemoRunbook(anomaly);
        }

        try {
            return callClaudeApi(anomaly);
        } catch (Exception e) {
            log.error("Claude API call failed for anomaly {}: {}", anomaly.getAnomalyId(), e.getMessage());
            return generateDemoRunbook(anomaly);
        }
    }

    private RemediationRunbook callClaudeApi(NetworkAnomaly anomaly) throws Exception {
        WebClient client = WebClient.builder()
                .baseUrl(CLAUDE_API_URL)
                .defaultHeader("x-api-key", apiKey)
                .defaultHeader("anthropic-version", "2023-06-01")
                .defaultHeader("content-type", "application/json")
                .build();

        String prompt = buildPrompt(anomaly);

        Map<String, Object> requestBody = Map.of(
                "model", CLAUDE_MODEL,
                "max_tokens", MAX_TOKENS,
                "messages", List.of(Map.of("role", "user", "content", prompt))
        );

        String responseBody = client.post()
                .uri("/v1/messages")
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(String.class)
                .block();

        JsonNode response = objectMapper.readTree(responseBody);
        String aiText = response.path("content").get(0).path("text").asText();

        return parseAiResponse(aiText, anomaly);
    }

    /**
     * Builds a structured prompt that instructs Claude to act as a network
     * operations AI agent and return a parseable runbook.
     */
    private String buildPrompt(NetworkAnomaly anomaly) {
        return String.format("""
            You are a senior network operations AI agent for The Walt Disney Company's \
            Global Network Engineering and Operations (GNEO) team. \
            Your role is to analyse network anomalies and generate precise, \
            actionable remediation runbooks for on-call engineers.

            ## Detected Anomaly
            %s

            ## Instructions
            Generate a structured remediation runbook. Return ONLY a JSON object \
            with exactly these fields (no markdown, no preamble):
            {
              "rootCauseAnalysis": "2-3 sentence assessment of likely root cause",
              "impactAssessment": "Which Disney services/users are affected and how severely",
              "immediateActions": ["Step 1: ...", "Step 2: ...", "Step 3: ..."],
              "diagnosticCommands": ["command 1 with explanation", "command 2 with explanation"],
              "preventionSteps": ["Long-term fix 1", "Long-term fix 2"],
              "escalationPath": "Who to escalate to and when",
              "estimatedResolutionTime": "e.g. 15-30 minutes"
            }

            Be specific to Disney's environment. Reference the service zone in your \
            impact assessment. Diagnostic commands should be real network CLI commands \
            (Cisco IOS / NX-OS style). Keep each action item concise and actionable.
            """, anomaly.toAiContext());
    }

    private RemediationRunbook parseAiResponse(String aiText, NetworkAnomaly anomaly) throws Exception {
        // Strip any accidental markdown code fences
        String clean = aiText.replaceAll("```json|```", "").trim();
        JsonNode json = objectMapper.readTree(clean);

        List<String> immediateActions = new ArrayList<>();
        List<String> diagnosticCommands = new ArrayList<>();
        List<String> preventionSteps = new ArrayList<>();

        json.path("immediateActions").forEach(n -> immediateActions.add(n.asText()));
        json.path("diagnosticCommands").forEach(n -> diagnosticCommands.add(n.asText()));
        json.path("preventionSteps").forEach(n -> preventionSteps.add(n.asText()));

        return RemediationRunbook.builder()
                .runbookId(UUID.randomUUID().toString())
                .anomalyId(anomaly.getAnomalyId())
                .nodeId(anomaly.getNodeId())
                .serviceZone(anomaly.getServiceZone())
                .severity(anomaly.getSeverity())
                .rootCauseAnalysis(json.path("rootCauseAnalysis").asText())
                .impactAssessment(json.path("impactAssessment").asText())
                .immediateActions(immediateActions)
                .diagnosticCommands(diagnosticCommands)
                .preventionSteps(preventionSteps)
                .escalationPath(json.path("escalationPath").asText())
                .estimatedResolutionTime(json.path("estimatedResolutionTime").asText())
                .generatedAt(Instant.now())
                .aiModel(CLAUDE_MODEL)
                .autoRemediated(false)
                .build();
    }

    /**
     * Demo runbook — realistic output for when no API key is set.
     * Dynamically tailored to the anomaly type so demos are meaningful.
     */
    private RemediationRunbook generateDemoRunbook(NetworkAnomaly anomaly) {
        List<String> actions;
        List<String> commands;
        List<String> prevention;
        String rca, impact, escalation, eta;

        switch (anomaly.getAnomalyType()) {
            case LINK_FAILURE -> {
                rca = "Primary uplink has lost carrier signal on " + anomaly.getNodeId() +
                      ". Likely causes: fiber cut, SFP failure, upstream port shutdown, or power loss to remote end.";
                impact = "Service zone '" + anomaly.getServiceZone() + "' is completely unreachable. " +
                         "All dependent traffic is blackholed. Immediate failover to backup path is required.";
                actions = List.of(
                    "Step 1: Verify physical connectivity — check SFP/cable on both ends of the failed link",
                    "Step 2: Confirm whether failover to secondary path has triggered automatically",
                    "Step 3: If no auto-failover, manually reroute traffic via backup interface",
                    "Step 4: Contact remote hands / data centre NOC if physical access is needed",
                    "Step 5: Open P1 incident ticket and notify service zone owner for " + anomaly.getServiceZone()
                );
                commands = List.of(
                    "show interface GigE1/0/24 — check line protocol status and error counters",
                    "show ip route — verify whether traffic is routing via backup path",
                    "show log | include GigE1/0/24 — review recent interface state change messages",
                    "ping <remote-end-IP> repeat 100 — test reachability to remote end"
                );
                prevention = List.of(
                    "Implement dual-homed uplinks with LACP/ECMP for automatic failover",
                    "Deploy optical power monitoring on critical fibre runs with alerting thresholds",
                    "Schedule quarterly physical layer audits on all P1-zone interconnects"
                );
                escalation = "If not resolved within 10 minutes: page Network Operations Lead. " +
                             "If service zone is Parks-PointOfSale: also notify Guest Experience VP immediately.";
                eta = "10-20 minutes if failover path available; 2-4 hours if physical repair needed";
            }
            case BGP_INSTABILITY -> {
                rca = "BGP session to peer on " + anomaly.getNodeId() + " is repeatedly dropping and re-establishing. " +
                      "Likely causes: keepalive timer mismatch, route policy change, or underlying transport instability.";
                impact = "Route table churn for '" + anomaly.getServiceZone() + "'. During flaps, traffic may be " +
                         "temporarily black-holed (typically 30-90 seconds per event). CDN peering affected.";
                actions = List.of(
                    "Step 1: Check BGP session state and last reset reason on " + anomaly.getNodeId(),
                    "Step 2: Review BGP keepalive and hold-timer configuration — ensure they match peer",
                    "Step 3: Enable BGP graceful-restart if not already configured to minimise traffic impact",
                    "Step 4: Temporarily increase BGP hold-timer to stabilise the session",
                    "Step 5: Coordinate with upstream peer NOC if issue is on their side"
                );
                commands = List.of(
                    "show bgp summary — check session states and uptime for all peers",
                    "show bgp neighbors <peer-ip> — review last error, hold-time, and state changes",
                    "show log | include BGP — correlate flap timestamps with other events",
                    "debug ip bgp <peer-ip> events — monitor real-time BGP state machine (use with caution in prod)"
                );
                prevention = List.of(
                    "Configure BGP route dampening to reduce impact of flapping prefixes",
                    "Implement BFD (Bidirectional Forwarding Detection) for faster fault detection",
                    "Set up BGP session monitoring alerts at 2 flaps / 5 min threshold"
                );
                escalation = "Escalate to Senior Network Architect if flaps continue beyond 15 minutes.";
                eta = "15-30 minutes";
            }
            case BANDWIDTH_SATURATION -> {
                rca = "Bandwidth utilisation on " + anomaly.getNodeId() + " has reached " +
                      anomaly.getRawTelemetry().getBandwidthUtilPct() + "%, approaching or exceeding interface capacity. " +
                      "Likely due to traffic spike, possible DDoS, or missing QoS policies.";
                impact = "Queue buildup will cause latency increases and potential packet drops on '" +
                         anomaly.getServiceZone() + "'. Ad delivery or streaming quality will degrade.";
                actions = List.of(
                    "Step 1: Identify top talkers — which source IPs are consuming the most bandwidth",
                    "Step 2: Check QoS policies — ensure high-priority traffic (streaming, ad delivery) is queued correctly",
                    "Step 3: If DDoS suspected, apply ACL rate-limiting or activate upstream scrubbing",
                    "Step 4: Evaluate whether capacity upgrade or traffic engineering is needed"
                );
                commands = List.of(
                    "show interface <int> — check input/output rate and queue drops",
                    "show policy-map interface <int> — verify QoS class queue depths and drop counts",
                    "show ip cache flow — identify top talkers via NetFlow (if enabled)",
                    "show processes cpu sorted — rule out CPU-induced forwarding bottleneck"
                );
                prevention = List.of(
                    "Implement ECMP / load balancing across multiple uplinks to distribute traffic",
                    "Define and enforce QoS policies prioritising streaming and ad delivery traffic classes",
                    "Set capacity planning alert at 80% sustained utilisation for 5+ minutes"
                );
                escalation = "Escalate to Capacity Planning team if utilisation stays above 90% for 30+ minutes.";
                eta = "20-40 minutes";
            }
            default -> {
                rca = "Anomaly detected on " + anomaly.getNodeId() + ": " + anomaly.getDescription();
                impact = "Service zone '" + anomaly.getServiceZone() + "' may be degraded. Full impact assessment pending.";
                actions = List.of(
                    "Step 1: Review device logs for error messages correlated with anomaly timestamp",
                    "Step 2: Check interface and routing table status",
                    "Step 3: Validate connectivity to downstream services in " + anomaly.getServiceZone(),
                    "Step 4: Engage on-call network engineer for further diagnosis"
                );
                commands = List.of(
                    "show interface — check for errors, resets, or link flaps",
                    "show log last 50 — review recent syslog events",
                    "ping <gateway-IP> repeat 500 — sustained connectivity test"
                );
                prevention = List.of(
                    "Review and tighten alerting thresholds for this node type",
                    "Schedule preventive maintenance window to inspect device hardware"
                );
                escalation = "Escalate to Senior Network Engineer if issue is not resolved within 20 minutes.";
                eta = "15-30 minutes";
            }
        }

        return RemediationRunbook.builder()
                .runbookId(UUID.randomUUID().toString())
                .anomalyId(anomaly.getAnomalyId())
                .nodeId(anomaly.getNodeId())
                .serviceZone(anomaly.getServiceZone())
                .severity(anomaly.getSeverity())
                .rootCauseAnalysis(rca)
                .impactAssessment(impact)
                .immediateActions(actions)
                .diagnosticCommands(commands)
                .preventionSteps(prevention)
                .escalationPath(escalation)
                .estimatedResolutionTime(eta)
                .generatedAt(Instant.now())
                .aiModel(CLAUDE_MODEL + " [DEMO MODE — set ANTHROPIC_API_KEY for live AI]")
                .autoRemediated(false)
                .build();
    }
}
