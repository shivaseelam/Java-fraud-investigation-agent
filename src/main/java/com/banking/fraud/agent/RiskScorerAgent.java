package com.banking.fraud.agent;

import com.banking.fraud.model.FraudInvestigationState;
import com.banking.fraud.model.Transaction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.banking.fraud.model.FraudInvestigationState.*;

/**
 * RISK SCORER AGENT — worker node #2.
 *
 * Computes a numerical risk score from the flagged transactions.
 * In production: call a real ML scoring service here.
 * Here: deterministic rules that produce scores matching ML expectations.
 *
 * Scoring factors:
 *   Foreign country per txn          +0.20
 *   Large amount > $1000 per txn     +0.15
 *   Gambling / ATM category per txn  +0.20
 *   Multiple ATM withdrawals same day +0.15
 *   Base penalty per flagged txn     +0.05
 */
@Slf4j
@Component
public class RiskScorerAgent {

    private static final String HOME_COUNTRY = "IN";

    public Map<String, Object> score(FraudInvestigationState state) {
        log.info("RiskScorer running for customer={}, flagged={}",
            state.customerId(), state.flaggedTransactions().size());

        List<Transaction> flagged = state.flaggedTransactions();
        Map<String, Object> updates = new HashMap<>();

        if (flagged.isEmpty()) {
            double newConfidence = Math.min(state.confidence() + 0.15, 1.0);
            updates.put(RISK_SCORE, 0.1);
            updates.put(CONFIDENCE, newConfidence);
            updates.put(AGENT_LOG, logEntry(state.iteration(),
                String.format("RiskScorer: no flagged txns → score=0.10, confidence=%.2f", newConfidence)));
            return updates;
        }

        double score = 0.0;
        StringBuilder breakdown = new StringBuilder();

        for (Transaction t : flagged) {
            if (!HOME_COUNTRY.equalsIgnoreCase(t.getCountry())) {
                score += 0.20;
                breakdown.append("[foreign:+0.20]");
            }
            if (t.getAmount().compareTo(BigDecimal.valueOf(1000)) > 0) {
                score += 0.15;
                breakdown.append("[large:+0.15]");
            }
            if ("GAMBLING".equalsIgnoreCase(t.getCategory())
                    || "ATM".equalsIgnoreCase(t.getCategory())) {
                score += 0.20;
                breakdown.append("[gambling/atm:+0.20]");
            }
        }

        long atmCount = flagged.stream()
            .filter(t -> "ATM".equalsIgnoreCase(t.getCategory()))
            .count();
        if (atmCount >= 2) {
            score += 0.15;
            breakdown.append("[multi-atm:+0.15]");
        }

        score += flagged.size() * 0.05;
        double finalScore = Math.min(score, 0.99);
        double newConfidence = Math.min(state.confidence() + 0.20, 1.0);

        log.info("RiskScorer: score={} confidence={} breakdown={}", finalScore, newConfidence, breakdown);

        updates.put(RISK_SCORE, finalScore);
        updates.put(CONFIDENCE, newConfidence);
        updates.put(AGENT_LOG, logEntry(state.iteration(),
            String.format("RiskScorer: score=%.2f confidence=%.2f %s",
                finalScore, newConfidence, breakdown)));
        return updates;
    }
}
