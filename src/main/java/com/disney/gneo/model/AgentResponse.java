package com.disney.gneo.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Wrapper for the full agent response returned from REST endpoints.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentResponse {

    private boolean success;
    private int anomaliesDetected;
    private int runbooksGenerated;
    private String message;
    private Object data;   // List<RemediationRunbook> or single RunBook

    public static AgentResponse ok(int anomalies, int runbooks, Object data) {
        return AgentResponse.builder()
                .success(true)
                .anomaliesDetected(anomalies)
                .runbooksGenerated(runbooks)
                .message(String.format("Detected %d anomalies, generated %d runbooks", anomalies, runbooks))
                .data(data)
                .build();
    }

    public static AgentResponse error(String message) {
        return AgentResponse.builder()
                .success(false)
                .message(message)
                .build();
    }
}
