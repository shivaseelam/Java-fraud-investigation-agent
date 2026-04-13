package com.banking.fraud.agent;

import com.banking.fraud.model.FraudInvestigationState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

import static com.banking.fraud.model.FraudInvestigationState.*;

/**
 * VERDICT AGENT — terminal node (no outgoing edges).
 *
 * Runs exactly ONCE after the loop exits. Determines the final verdict
 * and generates an empathetic customer-facing message via Claude.
 *
 * Verdict logic:
 *   riskScore >= 0.75 AND confidence >= 0.70  → BLOCK + freeze card
 *   locationMismatch AND riskScore >= 0.50    → BLOCK
 *   iteration >= maxIter AND confidence < 0.70 → MANUAL_REVIEW
 *   otherwise                                  → CLEAR
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VerdictAgent {

    private final ChatClient chatClient;

    @Value("${fraud.agent.risk-block-threshold:0.75}")
    private double riskBlockThreshold;

    @Value("${fraud.agent.max-iterations:5}")
    private int maxIterations;

    public Map<String, Object> render(FraudInvestigationState state) {
        log.info("VerdictAgent: riskScore={} confidence={} iter={}",
            state.riskScore(), state.confidence(), state.iteration());

        String verdict = determineVerdict(state);
        String responseMessage = generateCustomerMessage(state, verdict);

        log.info("Verdict={} | Response={}", verdict, responseMessage);

        Map<String, Object> updates = new HashMap<>();
        updates.put(VERDICT, verdict);
        updates.put(RESPONSE_MSG, responseMessage);
        updates.put(AGENT_LOG, logEntry(state.iteration(), "Verdict: " + verdict));
        return updates;
    }

    private String determineVerdict(FraudInvestigationState state) {
        if (state.iteration() >= maxIterations && state.confidence() < 0.70) {
            return "MANUAL_REVIEW";
        }
        if (state.riskScore() >= riskBlockThreshold && state.confidence() >= 0.70) {
            return "BLOCK";
        }
        if (state.locationMismatch() && state.riskScore() >= 0.50) {
            return "BLOCK";
        }
        return "CLEAR";
    }

    private String generateCustomerMessage(FraudInvestigationState state, String verdict) {
        String prompt = """
            You are a bank AI assistant responding to a customer's fraud concern.

            Customer's complaint: "%s"
            Investigation outcome: %s
            Risk score: %.2f (0=safe, 1=certain fraud)
            Location mismatch detected: %s
            Suspicious transactions found: %d

            Write a SHORT, professional, empathetic response (2-3 sentences max).
            If BLOCK: card frozen for protection, new card being issued, security team will call.
            If MANUAL_REVIEW: escalating to specialist, response within 2 hours.
            If CLEAR: transactions look legitimate, reassure, invite them to reach out again.

            Do NOT mention internal risk scores or technical terms.
            """.formatted(
                state.customerMessage(), verdict,
                state.riskScore(), state.locationMismatch(),
                state.flaggedTransactions().size()
            );

        try {
            return chatClient.prompt().user(prompt).call().content().trim();
        } catch (Exception e) {
            log.warn("LLM message generation failed, using fallback", e);
            return switch (verdict) {
                case "BLOCK" ->
                    "We've detected suspicious activity and frozen your card for protection. "
                    + "Our security team will contact you within 30 minutes.";
                case "MANUAL_REVIEW" ->
                    "We're reviewing your account with our fraud specialists. "
                    + "You'll hear from us within 2 hours.";
                default ->
                    "We've reviewed your account and everything looks secure. "
                    + "Please reach out if you have further concerns.";
            };
        }
    }
}
