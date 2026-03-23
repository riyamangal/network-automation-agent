package com.disney.gneo.service;

import com.disney.gneo.model.NetworkAnomaly;
import com.disney.gneo.model.NetworkAnomaly.AnomalyType;
import com.disney.gneo.model.NetworkAnomaly.Severity;
import com.disney.gneo.model.NetworkTelemetry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Anomaly Detection Engine.
 *
 * Evaluates incoming telemetry against threshold rules and produces
 * structured NetworkAnomaly objects for the AI remediation agent.
 *
 * This mirrors how Disney's GNEO team would implement the first stage
 * of a NetDevOps automation pipeline — converting raw device metrics
 * into enriched, actionable anomaly events before AI orchestration.
 *
 * Thresholds are intentionally tunable — in production these would
 * be loaded from a config service or policy database.
 */
@Slf4j
@Service
public class AnomalyDetectionService {

    // Configurable thresholds
    private static final double LATENCY_HIGH_MS        = 100.0;
    private static final double LATENCY_CRITICAL_MS    = 300.0;
    private static final double PACKET_LOSS_MEDIUM_PCT = 1.0;
    private static final double PACKET_LOSS_HIGH_PCT   = 5.0;
    private static final double BANDWIDTH_HIGH_PCT     = 85.0;
    private static final double BANDWIDTH_CRITICAL_PCT = 92.0;
    private static final int    ERROR_RATE_MEDIUM       = 20;
    private static final int    ERROR_RATE_HIGH         = 80;
    private static final int    BGP_FLAP_THRESHOLD      = 3;

    /**
     * Analyses a list of telemetry snapshots and returns all detected anomalies.
     * Healthy nodes produce no output — only anomalous nodes are returned.
     */
    public List<NetworkAnomaly> detect(List<NetworkTelemetry> telemetryList) {
        List<NetworkAnomaly> anomalies = new ArrayList<>();

        for (NetworkTelemetry t : telemetryList) {
            List<NetworkAnomaly> nodeAnomalies = analyseNode(t);
            if (!nodeAnomalies.isEmpty()) {
                log.info("Detected {} anomaly/anomalies on node {}", nodeAnomalies.size(), t.getNodeId());
            }
            anomalies.addAll(nodeAnomalies);
        }

        log.info("Anomaly scan complete — {} anomalies detected across {} nodes",
                anomalies.size(), telemetryList.size());
        return anomalies;
    }

    private List<NetworkAnomaly> analyseNode(NetworkTelemetry t) {
        List<NetworkAnomaly> found = new ArrayList<>();

        // 1. Link Down — always CRITICAL
        if (t.isLinkDown()) {
            found.add(buildAnomaly(t, AnomalyType.LINK_FAILURE, Severity.CRITICAL,
                String.format("Primary link DOWN on %s (%s). Full packet loss (100%%). " +
                    "Service zone '%s' is unreachable.", t.getNodeId(), t.getLocation(), t.getServiceZone())));
        }

        // 2. Latency
        if (!t.isLinkDown() && t.getLatencyMs() >= LATENCY_HIGH_MS) {
            Severity sev = t.getLatencyMs() >= LATENCY_CRITICAL_MS ? Severity.CRITICAL : Severity.HIGH;
            found.add(buildAnomaly(t, AnomalyType.HIGH_LATENCY, sev,
                String.format("Latency %.1fms detected on %s (threshold: HIGH=%.0fms, CRITICAL=%.0fms). " +
                    "Affects service zone: %s.",
                    t.getLatencyMs(), t.getNodeId(), LATENCY_HIGH_MS, LATENCY_CRITICAL_MS, t.getServiceZone())));
        }

        // 3. Packet Loss
        if (!t.isLinkDown() && t.getPacketLossPct() >= PACKET_LOSS_MEDIUM_PCT) {
            Severity sev = t.getPacketLossPct() >= PACKET_LOSS_HIGH_PCT ? Severity.HIGH : Severity.MEDIUM;
            found.add(buildAnomaly(t, AnomalyType.PACKET_LOSS, sev,
                String.format("Packet loss %.1f%% on %s. Threshold: MEDIUM=%.1f%%, HIGH=%.1f%%. " +
                    "Potential: interface errors, duplex mismatch, or upstream congestion.",
                    t.getPacketLossPct(), t.getNodeId(), PACKET_LOSS_MEDIUM_PCT, PACKET_LOSS_HIGH_PCT)));
        }

        // 4. Bandwidth Saturation
        if (t.getBandwidthUtilPct() >= BANDWIDTH_HIGH_PCT) {
            Severity sev = t.getBandwidthUtilPct() >= BANDWIDTH_CRITICAL_PCT ? Severity.CRITICAL : Severity.HIGH;
            found.add(buildAnomaly(t, AnomalyType.BANDWIDTH_SATURATION, sev,
                String.format("Bandwidth utilisation at %.1f%% on %s — approaching saturation. " +
                    "Risk of queue buildup and increased latency on '%s'.",
                    t.getBandwidthUtilPct(), t.getNodeId(), t.getServiceZone())));
        }

        // 5. Error Rate
        if (t.getErrorRate() >= ERROR_RATE_MEDIUM) {
            Severity sev = t.getErrorRate() >= ERROR_RATE_HIGH ? Severity.HIGH : Severity.MEDIUM;
            found.add(buildAnomaly(t, AnomalyType.HIGH_ERROR_RATE, sev,
                String.format("Interface error rate %d/min on %s (threshold: MEDIUM=%d, HIGH=%d). " +
                    "Possible hardware fault, cable issue, or MTU mismatch.",
                    t.getErrorRate(), t.getNodeId(), ERROR_RATE_MEDIUM, ERROR_RATE_HIGH)));
        }

        // 6. BGP Instability
        if (t.getBgpFlaps() >= BGP_FLAP_THRESHOLD) {
            Severity sev = t.getBgpFlaps() >= 6 ? Severity.CRITICAL : Severity.HIGH;
            found.add(buildAnomaly(t, AnomalyType.BGP_INSTABILITY, sev,
                String.format("BGP session instability: %d flaps in last 5 minutes on %s. " +
                    "Route table churn may cause traffic black-holing for zone '%s'.",
                    t.getBgpFlaps(), t.getNodeId(), t.getServiceZone())));
        }

        // Collapse multiple findings on same node into COMPOUND if 3+
        if (found.size() >= 3) {
            String compoundDesc = String.format(
                "COMPOUND anomaly on %s: %d concurrent issues detected — %s. " +
                "Possible systemic failure or upstream incident.",
                t.getNodeId(), found.size(),
                found.stream().map(a -> a.getAnomalyType().name()).reduce((a, b) -> a + ", " + b).orElse(""));
            NetworkAnomaly compound = buildAnomaly(t, AnomalyType.COMPOUND, Severity.CRITICAL, compoundDesc);
            // Return only the compound anomaly to avoid runbook flooding
            return List.of(compound);
        }

        return found;
    }

    private NetworkAnomaly buildAnomaly(NetworkTelemetry t, AnomalyType type,
                                         Severity severity, String description) {
        return NetworkAnomaly.builder()
                .anomalyId(UUID.randomUUID().toString())
                .nodeId(t.getNodeId())
                .nodeType(t.getNodeType())
                .location(t.getLocation())
                .serviceZone(t.getServiceZone())
                .anomalyType(type)
                .severity(severity)
                .description(description)
                .rawTelemetry(t)
                .detectedAt(Instant.now())
                .build();
    }
}
