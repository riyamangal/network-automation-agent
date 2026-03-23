package com.disney.gneo.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * AI-generated remediation runbook for a detected network anomaly.
 * Produced by the Claude AI orchestration agent.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RemediationRunbook {

    private String runbookId;
    private String anomalyId;
    private String nodeId;
    private String serviceZone;
    private NetworkAnomaly.Severity severity;

    // AI-generated content
    private String rootCauseAnalysis;          // AI's assessment of likely root cause
    private String impactAssessment;           // Which Disney services are affected and how
    private List<String> immediateActions;     // Step-by-step urgent actions (numbered)
    private List<String> diagnosticCommands;   // CLI commands the ops team should run
    private List<String> preventionSteps;      // Long-term fixes / hardening recommendations
    private String escalationPath;             // Who to page if issue persists
    private String estimatedResolutionTime;    // AI's estimate

    private Instant generatedAt;
    private String aiModel;                    // which Claude model generated this
    private boolean autoRemediated;            // future: flag if agent took automated action
}
