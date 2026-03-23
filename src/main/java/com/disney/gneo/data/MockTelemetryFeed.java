package com.disney.gneo.data;

import com.disney.gneo.model.NetworkTelemetry;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Simulates a telemetry feed from Disney's network infrastructure.
 *
 * In a real GNEO deployment this data would stream from:
 *  - Network devices via gRPC streaming telemetry or SNMP
 *  - Kafka topics ingesting from NetFlow/sFlow collectors
 *  - Commercial NMS platforms (SolarWinds, ThousandEyes, etc.)
 *
 * Service zones represent Disney's actual business lines to make
 * the impact assessment context meaningful for the AI agent.
 */
@Component
public class MockTelemetryFeed {

    public List<NetworkTelemetry> getSampleTelemetry() {
        return List.of(

            // ✅ HEALTHY — baseline normal node
            NetworkTelemetry.builder()
                .nodeId("core-router-BUR-01")
                .nodeType("ROUTER")
                .location("Burbank-DC1")
                .serviceZone("DisneyPlus-Streaming")
                .latencyMs(12.4)
                .packetLossPct(0.0)
                .bandwidthUtilPct(42.0)
                .errorRate(2)
                .bgpFlaps(0)
                .linkDown(false)
                .timestamp(Instant.now())
                .build(),

            // 🔴 CRITICAL — high latency + packet loss on ESPN live streaming node
            NetworkTelemetry.builder()
                .nodeId("edge-sw-ESPN-03")
                .nodeType("SWITCH")
                .location("Bristol-CT-DC")
                .serviceZone("ESPN-Live-Broadcast")
                .latencyMs(380.5)
                .packetLossPct(8.2)
                .bandwidthUtilPct(91.0)
                .errorRate(142)
                .bgpFlaps(0)
                .linkDown(false)
                .timestamp(Instant.now())
                .rawMetrics("interface GigE0/1: input errors 142, output drops 67, CRC 18")
                .build(),

            // 🟠 HIGH — BGP instability on Disney+ CDN peering router
            NetworkTelemetry.builder()
                .nodeId("peer-router-DPlus-CDN-02")
                .nodeType("ROUTER")
                .location("Los-Angeles-IX")
                .serviceZone("DisneyPlus-Streaming")
                .latencyMs(45.2)
                .packetLossPct(1.1)
                .bandwidthUtilPct(68.0)
                .errorRate(5)
                .bgpFlaps(7)
                .linkDown(false)
                .timestamp(Instant.now())
                .rawMetrics("BGP peer 203.0.113.1: 7 state changes in 5 min, last state: Idle")
                .build(),

            // 🔴 CRITICAL — link down on Parks point-of-sale network
            NetworkTelemetry.builder()
                .nodeId("dist-sw-Parks-POS-07")
                .nodeType("SWITCH")
                .location("Orlando-MK-Zone3")
                .serviceZone("Parks-PointOfSale")
                .latencyMs(0.0)
                .packetLossPct(100.0)
                .bandwidthUtilPct(0.0)
                .errorRate(0)
                .bgpFlaps(0)
                .linkDown(true)
                .timestamp(Instant.now())
                .rawMetrics("Port GigE1/0/24: Line protocol is down, Last input 00:02:14 ago")
                .build(),

            // 🟡 MEDIUM — bandwidth saturation on Hulu ad delivery node
            NetworkTelemetry.builder()
                .nodeId("lb-Hulu-AdDelivery-01")
                .nodeType("LOAD_BALANCER")
                .location("Seattle-DC2")
                .serviceZone("Hulu-AdDelivery")
                .latencyMs(28.7)
                .packetLossPct(0.3)
                .bandwidthUtilPct(94.5)
                .errorRate(11)
                .bgpFlaps(0)
                .linkDown(false)
                .timestamp(Instant.now())
                .build(),

            // ✅ HEALTHY — ABC News streaming node, normal
            NetworkTelemetry.builder()
                .nodeId("edge-fw-ABCNews-02")
                .nodeType("FIREWALL")
                .location("New-York-DC1")
                .serviceZone("ABC-News-Streaming")
                .latencyMs(9.1)
                .packetLossPct(0.0)
                .bandwidthUtilPct(35.0)
                .errorRate(1)
                .bgpFlaps(0)
                .linkDown(false)
                .timestamp(Instant.now())
                .build(),

            // 🟠 HIGH — compound issue on Hulu backend API gateway
            NetworkTelemetry.builder()
                .nodeId("api-gw-Hulu-BE-05")
                .nodeType("LOAD_BALANCER")
                .location("Burbank-DC2")
                .serviceZone("Hulu-Backend-API")
                .latencyMs(210.0)
                .packetLossPct(3.5)
                .bandwidthUtilPct(87.0)
                .errorRate(89)
                .bgpFlaps(0)
                .linkDown(false)
                .timestamp(Instant.now())
                .rawMetrics("Connection pool exhaustion detected, 89 TCP resets/min, queue depth 4200")
                .build()
        );
    }
}
