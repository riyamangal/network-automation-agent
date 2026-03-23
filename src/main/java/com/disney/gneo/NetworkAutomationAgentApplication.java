package com.disney.gneo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Network Automation Agent — Disney GNEO POC
 *
 * Simulates the NetDevOps use case from Disney's Global Network Engineering
 * and Operations (GNEO) team:
 *   - Ingests network telemetry (latency, packet loss, error rates)
 *   - Detects anomalies using rule-based + threshold analysis
 *   - Orchestrates Claude AI to generate structured remediation runbooks
 *   - Exposes REST APIs for triggering scans and retrieving runbooks
 */
@SpringBootApplication
@EnableScheduling
public class NetworkAutomationAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(NetworkAutomationAgentApplication.class, args);
    }
}
