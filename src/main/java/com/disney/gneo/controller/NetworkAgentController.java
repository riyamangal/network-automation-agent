package com.disney.gneo.controller;

import com.disney.gneo.data.MockTelemetryFeed;
import com.disney.gneo.model.AgentResponse;
import com.disney.gneo.model.NetworkAnomaly;
import com.disney.gneo.model.NetworkTelemetry;
import com.disney.gneo.model.RemediationRunbook;
import com.disney.gneo.service.AnomalyDetectionService;
import com.disney.gneo.service.OrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API — Network Automation Agent endpoints.
 *
 * These endpoints simulate the self-service interface Disney's GNEO team
 * would expose to network engineers, NOC operators, and downstream
 * automation platforms.
 *
 * Base URL: /api/v1/network-agent
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/network-agent")
@RequiredArgsConstructor
public class NetworkAgentController {

    private final OrchestrationService orchestrationService;
    private final AnomalyDetectionService detectionService;
    private final MockTelemetryFeed telemetryFeed;

    /**
     * POST /scan
     * Triggers a full pipeline run: telemetry ingestion → anomaly detection → AI runbook generation.
     * Returns all generated runbooks.
     */
    @PostMapping("/scan")
    public ResponseEntity<AgentResponse> triggerScan() {
        log.info("Manual scan triggered via API");
        List<NetworkTelemetry> telemetry = telemetryFeed.getSampleTelemetry();
        List<RemediationRunbook> runbooks = orchestrationService.runPipeline(telemetry);

        // Count anomalies detected (runbooks map 1:1 to anomalies)
        List<NetworkAnomaly> anomalies = detectionService.detect(telemetry);

        return ResponseEntity.ok(AgentResponse.ok(anomalies.size(), runbooks.size(), runbooks));
    }

    /**
     * GET /runbooks
     * Returns all runbooks currently in the store.
     * Optional query param: ?severity=CRITICAL
     */
    @GetMapping("/runbooks")
    public ResponseEntity<AgentResponse> getRunbooks(
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String serviceZone) {

        List<RemediationRunbook> runbooks;

        if (severity != null) {
            try {
                NetworkAnomaly.Severity sev = NetworkAnomaly.Severity.valueOf(severity.toUpperCase());
                runbooks = orchestrationService.getRunbooksBySeverity(sev);
            } catch (IllegalArgumentException e) {
                return ResponseEntity.badRequest()
                        .body(AgentResponse.error("Invalid severity: " + severity + ". Use: LOW, MEDIUM, HIGH, CRITICAL"));
            }
        } else if (serviceZone != null) {
            runbooks = orchestrationService.getRunbooksByServiceZone(serviceZone);
        } else {
            runbooks = orchestrationService.getAllRunbooks();
        }

        return ResponseEntity.ok(AgentResponse.ok(runbooks.size(), runbooks.size(), runbooks));
    }

    /**
     * GET /runbooks/{anomalyId}
     * Returns a specific runbook by anomaly ID.
     */
    @GetMapping("/runbooks/{anomalyId}")
    public ResponseEntity<AgentResponse> getRunbook(@PathVariable String anomalyId) {
        RemediationRunbook runbook = orchestrationService.getRunbookByAnomalyId(anomalyId);
        if (runbook == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(AgentResponse.ok(1, 1, runbook));
    }

    /**
     * GET /telemetry/sample
     * Returns the current mock telemetry feed — useful for understanding input data.
     */
    @GetMapping("/telemetry/sample")
    public ResponseEntity<List<NetworkTelemetry>> getSampleTelemetry() {
        return ResponseEntity.ok(telemetryFeed.getSampleTelemetry());
    }

    /**
     * GET /anomalies/detect
     * Runs only the detection stage (no AI) — returns raw anomalies without runbooks.
     * Useful for testing the detection engine independently.
     */
    @GetMapping("/anomalies/detect")
    public ResponseEntity<?> detectAnomalies() {
        List<NetworkAnomaly> anomalies = detectionService.detect(telemetryFeed.getSampleTelemetry());
        return ResponseEntity.ok(Map.of(
                "count", anomalies.size(),
                "anomalies", anomalies
        ));
    }

    /**
     * GET /health
     * Simple health check beyond Spring Actuator.
     */
    @GetMapping("/health")
    public ResponseEntity<?> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "Network Automation Agent",
                "description", "Disney GNEO — AI-powered anomaly detection and remediation"
        ));
    }

    // needed for inline Map.of usage in detectAnomalies
    private static java.util.Map<String, Object> Map(String k1, Object v1, String k2, Object v2) {
        return java.util.Map.of(k1, v1, k2, v2);
    }
}
