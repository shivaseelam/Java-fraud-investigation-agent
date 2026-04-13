package com.banking.fraud.agent;

import com.banking.fraud.model.FraudInvestigationState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

import static com.banking.fraud.model.FraudInvestigationState.*;

/**
 * SUPERVISOR AGENT — runs at the START of every loop iteration.
 *
 * Reads current state → asks Claude which specialist to call next →
 * writes { nextAgent, iteration, agentLog } back to shared state.
 *
 * Node signature: FraudInvestigationState -> Map<String, Object>
 * The map contains ONLY the keys being updated; runtime merges with existing state.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SupervisorAgent {

    private final ChatClient chatClient;

    public Map<String, Object> decide(FraudInvestigationState state) {
        int iter = state.iteration();
        log.debug("Supervisor deciding [iter={}] confidence={} riskScore={}",
            iter, state.confidence(), state.riskScore());

        String decision = askLlm(state);

        if (!isValidDecision(decision)) {
            decision = heuristicDecide(state);
            log.warn("Supervisor LLM gave unexpected output, using heuristic: {}", decision);
        }

        log.info("Supervisor [iter={}] → {}", iter, decision);

        Map<String, Object> updates = new HashMap<>();
        updates.put(NEXT_AGENT, decision);
        updates.put(ITERATION, iter + 1);
        updates.put(AGENT_LOG, logEntry(iter, "Supervisor → " + decision));
        return updates;
    }

    private String askLlm(FraudInvestigationState state) {
        String prompt = """
            You are a fraud investigation supervisor at a bank.
            Customer complaint: "%s"

            Investigation status so far:
            - Transactions fetched: %s
            - Flagged transactions: %d
            - Risk score: %.2f  (0=safe, 1=definite fraud)
            - Confidence: %.2f
            - Location/IP verified: %s
            - Iteration: %d

            Choose the SINGLE best next action:
              TRANSACTION_ANALYST  — transactions not yet fetched
              RISK_SCORER          — transactions fetched but risk score is 0
              GEO_VERIFIER         — risk score >= 0.6, location not yet verified
              END                  — confidence >= 0.85 or all checks done

            Reply with ONLY one of those exact words.
            """.formatted(
                state.customerMessage(),
                state.hasTransactions()
                    ? state.transactions().size() + " fetched" : "NOT YET",
                state.flaggedTransactions().size(),
                state.riskScore(),
                state.confidence(),
                state.hasGeoVerification()
                    ? "YES (mismatch=" + state.locationMismatch() + ")" : "NOT YET",
                state.iteration()
            );

        return chatClient.prompt()
            .user(prompt)
            .call()
            .content()
            .trim()
            .toUpperCase()
            .replaceAll("[^A-Z_]", "");
    }

    /** Deterministic fallback — mirrors the LLM prompt logic exactly. */
    private String heuristicDecide(FraudInvestigationState state) {
        if (!state.hasTransactions())                           return "TRANSACTION_ANALYST";
        if (!state.hasRiskScore())                              return "RISK_SCORER";
        if (state.riskScore() >= 0.6 && !state.hasGeoVerification()) return "GEO_VERIFIER";
        return "END";
    }

    private boolean isValidDecision(String d) {
        return "TRANSACTION_ANALYST".equals(d) || "RISK_SCORER".equals(d)
            || "GEO_VERIFIER".equals(d) || "END".equals(d);
    }
}
