package com.banking.fraud.service;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Response object returned by the fraud investigation service.
 * Contains everything the REST layer needs to respond to the caller
 * plus an audit trace of every agent step.
 */
@Data
@Builder
public class FraudInvestigationResult {

    private String customerId;

    /** CLEAR | BLOCK | MANUAL_REVIEW */
    private String verdict;

    /** Natural language message to send back to the customer */
    private String responseMessage;

    /** Final risk score (0.0 → 1.0) */
    private double riskScore;

    /** Final confidence level at loop exit (0.0 → 1.0) */
    private double confidence;

    /** How many supervisor→worker cycles ran before exiting */
    private int iterationsRun;

    private int flaggedTransactionCount;

    private boolean locationMismatch;

    /** Full step-by-step trace of what each agent did (for audit/debug) */
    private List<String> agentTrace;
}
