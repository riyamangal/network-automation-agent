package com.disney.gneo.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Represents a detected network anomaly, ready to be passed
 * to the AI remediation agent for runbook generation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NetworkAnomaly {

    public enum Severity { LOW, MEDIUM, HIGH, CRITICAL }

    public enum AnomalyType {
        HIGH_LATENCY,
        PACKET_LOSS,
        BANDWIDTH_SATURATION,
        HIGH_ERROR_RATE,
        BGP_INSTABILITY,
        LINK_FAILURE,
        COMPOUND          // Multiple issues on same node
    }

    private String anomalyId;
    private String nodeId;
    private String nodeType;
    private String location;
    private String serviceZone;

    private AnomalyType anomalyType;
    private Severity severity;
    private String description;      // Human-readable summary of what was detected

    private NetworkTelemetry rawTelemetry;
    private Instant detectedAt;

    /**
     * Returns a plain-English context string for the AI agent prompt.
     */
    public String toAiContext() {
        return String.format(
            "Node: %s (%s) at %s serving zone: %s\n" +
            "Anomaly Type: %s | Severity: %s\n" +
            "Description: %s\n" +
            "Telemetry — Latency: %.1fms | Packet Loss: %.1f%% | " +
            "Bandwidth: %.1f%% | Errors/min: %d | BGP Flaps: %d | Link Down: %s",
            nodeId, nodeType, location, serviceZone,
            anomalyType, severity,
            description,
            rawTelemetry.getLatencyMs(),
            rawTelemetry.getPacketLossPct(),
            rawTelemetry.getBandwidthUtilPct(),
            rawTelemetry.getErrorRate(),
            rawTelemetry.getBgpFlaps(),
            rawTelemetry.isLinkDown() ? "YES" : "NO"
        );
    }
}
