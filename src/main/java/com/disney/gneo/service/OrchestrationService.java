package com.disney.gneo.service;

import com.disney.gneo.agent.RemediationAgent;
import com.disney.gneo.data.MockTelemetryFeed;
import com.disney.gneo.model.NetworkAnomaly;
import com.disney.gneo.model.NetworkTelemetry;
import com.disney.gneo.model.RemediationRunbook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Orchestration Service — the pipeline coordinator.
 *
 * Connects the telemetry feed → anomaly detection → AI runbook generation
 * into a single automated workflow. This is the core of the NetDevOps
 * automation platform concept from Disney's GNEO team.
 *
 * Key design decisions:
 * - Parallel runbook generation: uses CompletableFuture so multiple anomalies
 *   are processed concurrently, not sequentially (same pattern as Virtusa API
 *   parallelisation work — 40% latency improvement).
 * - In-memory runbook store: simple ConcurrentHashMap for the POC;
 *   production would use a persistent store (PostgreSQL / MongoDB).
 * - Scheduled scan: runs every 60 seconds simulating a live telemetry poll.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrchestrationService {

    private final MockTelemetryFeed telemetryFeed;
    private final AnomalyDetectionService detectionService;
    private final RemediationAgent remediationAgent;

    // In-memory runbook store — keyed by anomalyId
    private final Map<String, RemediationRunbook> runbookStore = new ConcurrentHashMap<>();

    // Thread pool for parallel runbook generation
    private final Executor executor = Executors.newFixedThreadPool(4);

    /**
     * Scheduled pipeline — runs every 60 seconds.
     * In production: replace telemetryFeed with a Kafka consumer or
     * a gRPC streaming telemetry receiver.
     */
    @Scheduled(fixedDelay = 60000, initialDelay = 5000)
    public void runScheduledScan() {
        log.info("=== Scheduled network telemetry scan starting ===");
        runPipeline(telemetryFeed.getSampleTelemetry());
    }

    /**
     * On-demand pipeline — can be triggered via REST API with custom telemetry.
     */
    public List<RemediationRunbook> runPipeline(List<NetworkTelemetry> telemetry) {
        // Stage 1: Detect anomalies
        List<NetworkAnomaly> anomalies = detectionService.detect(telemetry);

        if (anomalies.isEmpty()) {
            log.info("No anomalies detected — all nodes healthy.");
            return List.of();
        }

        // Stage 2: Generate runbooks in parallel (one per anomaly)
        List<CompletableFuture<RemediationRunbook>> futures = anomalies.stream()
                .map(anomaly -> CompletableFuture.supplyAsync(
                        () -> remediationAgent.generateRunbook(anomaly), executor))
                .collect(Collectors.toList());

        // Stage 3: Collect results
        List<RemediationRunbook> runbooks = new ArrayList<>();
        for (CompletableFuture<RemediationRunbook> future : futures) {
            try {
                RemediationRunbook runbook = future.join();
                runbooks.add(runbook);
                runbookStore.put(runbook.getAnomalyId(), runbook);
                log.info("Runbook {} generated for node {} [{}]",
                        runbook.getRunbookId(), runbook.getNodeId(), runbook.getSeverity());
            } catch (Exception e) {
                log.error("Failed to generate runbook: {}", e.getMessage());
            }
        }

        log.info("=== Pipeline complete: {} anomalies → {} runbooks generated ===",
                anomalies.size(), runbooks.size());
        return runbooks;
    }

    public List<RemediationRunbook> getAllRunbooks() {
        return new ArrayList<>(runbookStore.values());
    }

    public RemediationRunbook getRunbookByAnomalyId(String anomalyId) {
        return runbookStore.get(anomalyId);
    }

    public List<RemediationRunbook> getRunbooksBySeverity(NetworkAnomaly.Severity severity) {
        return runbookStore.values().stream()
                .filter(r -> r.getSeverity() == severity)
                .collect(Collectors.toList());
    }

    public List<RemediationRunbook> getRunbooksByServiceZone(String zone) {
        return runbookStore.values().stream()
                .filter(r -> r.getServiceZone().equalsIgnoreCase(zone))
                .collect(Collectors.toList());
    }
}
