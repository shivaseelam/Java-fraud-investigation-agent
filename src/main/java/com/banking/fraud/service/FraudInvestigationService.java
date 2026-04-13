package com.banking.fraud.service;

import com.banking.fraud.model.FraudInvestigationState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bsc.langgraph4j.CompiledGraph;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static com.banking.fraud.model.FraudInvestigationState.*;

/**
 * Entry point for the fraud investigation graph.
 * Initialises the state map and invokes the compiled graph.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FraudInvestigationService {

    private final CompiledGraph<FraudInvestigationState> compiledFraudGraph;

    public FraudInvestigationResult investigate(String customerId, String customerMessage) {
        log.info("Starting investigation: customer={} message='{}'", customerId, customerMessage);

        // Build the initial state as a plain Map — LangGraph4j wraps it in FraudInvestigationState
        Map<String, Object> initialData = new HashMap<>();
        initialData.put(CUSTOMER_ID, customerId);
        initialData.put(CUSTOMER_MESSAGE, customerMessage);
        initialData.put(ITERATION, 0);
        initialData.put(CONFIDENCE, 0.0);
        initialData.put(RISK_SCORE, 0.0);
        initialData.put(AGENT_LOG, new ArrayList<>());

        try {
            Optional<FraudInvestigationState> result = compiledFraudGraph.invoke(initialData);

            FraudInvestigationState finalState = result.orElseThrow(
                () -> new RuntimeException("Graph completed without a final state"));

            log.info("Investigation complete: verdict={} iter={} risk={} confidence={}",
                finalState.verdict(), finalState.iteration(),
                finalState.riskScore(), finalState.confidence());

            finalState.agentLog().forEach(entry -> log.debug("TRACE | {}", entry));

            return FraudInvestigationResult.builder()
                .customerId(customerId)
                .verdict(finalState.verdict())
                .responseMessage(finalState.responseMessage())
                .riskScore(finalState.riskScore())
                .confidence(finalState.confidence())
                .iterationsRun(finalState.iteration())
                .flaggedTransactionCount(finalState.flaggedTransactions().size())
                .locationMismatch(finalState.locationMismatch())
                .agentTrace(finalState.agentLog())
                .build();

        } catch (Exception e) {
            log.error("Graph execution failed for customer={}", customerId, e);
            throw new RuntimeException("Fraud investigation failed: " + e.getMessage(), e);
        }
    }
}
