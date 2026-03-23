package com.disney.gneo;

import com.disney.gneo.model.NetworkAnomaly;
import com.disney.gneo.model.NetworkTelemetry;
import com.disney.gneo.service.AnomalyDetectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AnomalyDetectionServiceTest {

    private AnomalyDetectionService service;

    @BeforeEach
    void setUp() {
        service = new AnomalyDetectionService();
    }

    @Test
    void healthyNode_shouldProduceNoAnomalies() {
        NetworkTelemetry healthy = NetworkTelemetry.builder()
                .nodeId("router-01").nodeType("ROUTER")
                .location("Burbank").serviceZone("DisneyPlus-Streaming")
                .latencyMs(12.0).packetLossPct(0.0)
                .bandwidthUtilPct(40.0).errorRate(1)
                .bgpFlaps(0).linkDown(false)
                .timestamp(Instant.now()).build();

        List<NetworkAnomaly> result = service.detect(List.of(healthy));
        assertThat(result).isEmpty();
    }

    @Test
    void linkDown_shouldProduceCriticalAnomaly() {
        NetworkTelemetry down = NetworkTelemetry.builder()
                .nodeId("sw-Parks-01").nodeType("SWITCH")
                .location("Orlando").serviceZone("Parks-PointOfSale")
                .latencyMs(0.0).packetLossPct(100.0)
                .bandwidthUtilPct(0.0).errorRate(0)
                .bgpFlaps(0).linkDown(true)
                .timestamp(Instant.now()).build();

        List<NetworkAnomaly> result = service.detect(List.of(down));
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getSeverity()).isEqualTo(NetworkAnomaly.Severity.CRITICAL);
        assertThat(result.get(0).getAnomalyType()).isEqualTo(NetworkAnomaly.AnomalyType.LINK_FAILURE);
    }

    @Test
    void criticalLatency_shouldProduceCriticalAnomaly() {
        NetworkTelemetry highLatency = NetworkTelemetry.builder()
                .nodeId("edge-ESPN-01").nodeType("SWITCH")
                .location("Bristol-CT").serviceZone("ESPN-Live-Broadcast")
                .latencyMs(350.0).packetLossPct(0.0)
                .bandwidthUtilPct(50.0).errorRate(5)
                .bgpFlaps(0).linkDown(false)
                .timestamp(Instant.now()).build();

        List<NetworkAnomaly> result = service.detect(List.of(highLatency));
        assertThat(result).anyMatch(a ->
                a.getAnomalyType() == NetworkAnomaly.AnomalyType.HIGH_LATENCY &&
                a.getSeverity() == NetworkAnomaly.Severity.CRITICAL);
    }

    @Test
    void bgpInstability_shouldProduceHighAnomaly() {
        NetworkTelemetry bgpFlapping = NetworkTelemetry.builder()
                .nodeId("peer-router-CDN-02").nodeType("ROUTER")
                .location("LA-IX").serviceZone("DisneyPlus-Streaming")
                .latencyMs(30.0).packetLossPct(0.5)
                .bandwidthUtilPct(60.0).errorRate(3)
                .bgpFlaps(5).linkDown(false)
                .timestamp(Instant.now()).build();

        List<NetworkAnomaly> result = service.detect(List.of(bgpFlapping));
        assertThat(result).anyMatch(a -> a.getAnomalyType() == NetworkAnomaly.AnomalyType.BGP_INSTABILITY);
    }

    @Test
    void multipleIssuesOnSameNode_shouldCollapseToCOMPOUND() {
        NetworkTelemetry multi = NetworkTelemetry.builder()
                .nodeId("api-gw-01").nodeType("LOAD_BALANCER")
                .location("Burbank-DC2").serviceZone("Hulu-Backend-API")
                .latencyMs(310.0).packetLossPct(6.0)
                .bandwidthUtilPct(95.0).errorRate(100)
                .bgpFlaps(0).linkDown(false)
                .timestamp(Instant.now()).build();

        List<NetworkAnomaly> result = service.detect(List.of(multi));
        assertThat(result).hasSize(1);
        assertThat(result.get(0).getAnomalyType()).isEqualTo(NetworkAnomaly.AnomalyType.COMPOUND);
        assertThat(result.get(0).getSeverity()).isEqualTo(NetworkAnomaly.Severity.CRITICAL);
    }

    @Test
    void multipleMixedNodes_shouldDetectOnlyAnomalousOnes() {
        NetworkTelemetry healthy = NetworkTelemetry.builder()
                .nodeId("fw-01").nodeType("FIREWALL").location("NY").serviceZone("ABC-News")
                .latencyMs(8.0).packetLossPct(0.0).bandwidthUtilPct(30.0)
                .errorRate(0).bgpFlaps(0).linkDown(false).timestamp(Instant.now()).build();

        NetworkTelemetry anomalous = NetworkTelemetry.builder()
                .nodeId("lb-AdDel-01").nodeType("LOAD_BALANCER").location("Seattle").serviceZone("Hulu-AdDelivery")
                .latencyMs(20.0).packetLossPct(0.0).bandwidthUtilPct(95.0)
                .errorRate(5).bgpFlaps(0).linkDown(false).timestamp(Instant.now()).build();

        List<NetworkAnomaly> result = service.detect(List.of(healthy, anomalous));
        assertThat(result).isNotEmpty();
        assertThat(result).allMatch(a -> a.getNodeId().equals("lb-AdDel-01"));
    }
}
