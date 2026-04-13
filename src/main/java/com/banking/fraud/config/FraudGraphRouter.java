package com.banking.fraud.config;

import com.banking.fraud.model.FraudInvestigationState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * FRAUD GRAPH ROUTER — THE LOOP CONDITION.
 *
 * Called after EVERY supervisor execution. Returns the name of the next node.
 * "VERDICT" = exit the loop. Anything else = continue looping.
 *
 * ┌──────────────────────────────────────────────────────────┐
 * │  LOOP CONTINUES while ALL of these are true:             │
 * │    confidence < 0.85  (not confident enough yet)         │
 * │    iteration  < 5     (safety valve intact)              │
 * │    supervisor didn't say END                             │
 * │                                                          │
 * │  LOOP EXITS when ANY of these triggers:                  │
 * │    confidence >= 0.85  → enough evidence gathered        │
 * │    iteration  >= 5     → hard stop, escalate to human    │
 * │    supervisor said END → supervisor explicitly finished   │
 * └──────────────────────────────────────────────────────────┘
 */
@Slf4j
@Component
public class FraudGraphRouter {

    @Value("${fraud.agent.confidence-threshold:0.85}")
    private double confidenceThreshold;

    @Value("${fraud.agent.max-iterations:5}")
    private int maxIterations;

    public String route(FraudInvestigationState state) {

        // EXIT 1: safety valve — never spin forever
        if (state.iteration() >= maxIterations) {
            log.info("Router EXIT: max iterations ({}) reached", maxIterations);
            return "VERDICT";
        }

        // EXIT 2: supervisor explicitly finished
        if ("END".equals(state.nextAgent())) {
            log.info("Router EXIT: supervisor said END");
            return "VERDICT";
        }

        // EXIT 3: confidence threshold met — we have enough evidence
        if (state.confidence() >= confidenceThreshold) {
            log.info("Router EXIT: confidence {:.2f} >= threshold {:.2f}",
                state.confidence(), confidenceThreshold);
            return "VERDICT";
        }

        // CONTINUE: route to the worker the supervisor chose
        String next = state.nextAgent();
        log.info("Router CONTINUE → {} (confidence={:.2f} < {:.2f})",
            next, state.confidence(), confidenceThreshold);

        return switch (next) {
            case "TRANSACTION_ANALYST" -> "TRANSACTION_ANALYST";
            case "RISK_SCORER"         -> "RISK_SCORER";
            case "GEO_VERIFIER"        -> "GEO_VERIFIER";
            default -> {
                log.warn("Router: unknown nextAgent '{}', forcing VERDICT", next);
                yield "VERDICT";
            }
        };
    }
}
