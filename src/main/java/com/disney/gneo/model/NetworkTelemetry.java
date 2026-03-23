package com.disney.gneo.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Represents a single telemetry snapshot from a network node.
 * In a real GNEO deployment, these would stream from network devices
 * via SNMP, gRPC telemetry, or a streaming platform like Kafka.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NetworkTelemetry {

    private String nodeId;           // e.g. "core-router-01", "edge-sw-LAX-03"
    private String nodeType;         // ROUTER, SWITCH, FIREWALL, LOAD_BALANCER
    private String location;         // e.g. "Burbank-DC1", "Orlando-DR"
    private String serviceZone;      // e.g. "DisneyPlus-Streaming", "ESPN-Live", "Parks-POS"

    private double latencyMs;        // Round-trip latency in milliseconds
    private double packetLossPct;    // Packet loss percentage 0-100
    private double bandwidthUtilPct; // Bandwidth utilisation percentage 0-100
    private int errorRate;           // Interface error count per minute
    private int bgpFlaps;            // BGP session flap count in last 5 min
    private boolean linkDown;        // Is any primary link down?

    private Instant timestamp;
    private String rawMetrics;       // Optional: raw metric dump for AI context
}
