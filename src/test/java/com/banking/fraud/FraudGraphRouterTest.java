package com.banking.fraud;

import com.banking.fraud.config.FraudGraphRouter;
import com.banking.fraud.model.FraudInvestigationState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static com.banking.fraud.model.FraudInvestigationState.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for FraudGraphRouter — the loop condition.
 * No Spring context, no LLM calls needed.
 */
class FraudGraphRouterTest {

    private FraudGraphRouter router;

    @BeforeEach
    void setUp() {
        router = new FraudGraphRouter();
        ReflectionTestUtils.setField(router, "confidenceThreshold", 0.85);
        ReflectionTestUtils.setField(router, "maxIterations", 5);
    }

    private FraudInvestigationState stateWith(double confidence, int iteration, String nextAgent) {
        return new FraudInvestigationState(Map.of(
            CONFIDENCE, confidence,
            ITERATION, iteration,
            NEXT_AGENT, nextAgent
        ));
    }

    // ── Loop EXIT tests ───────────────────────────────────────────────────────

    @Test
    void shouldExit_whenConfidenceReachesThreshold() {
        assertThat(router.route(stateWith(0.90, 2, "RISK_SCORER")))
            .isEqualTo("VERDICT");
    }

    @Test
    void shouldExit_whenMaxIterationsReached() {
        assertThat(router.route(stateWith(0.50, 5, "TRANSACTION_ANALYST")))
            .isEqualTo("VERDICT");
    }

    @Test
    void shouldExit_whenSupervisorSaysEnd() {
        assertThat(router.route(stateWith(0.60, 2, "END")))
            .isEqualTo("VERDICT");
    }

    @Test
    void shouldExit_atExactlyMaxIterations() {
        // Safety valve wins even if just one step below confidence threshold
        assertThat(router.route(stateWith(0.84, 5, "GEO_VERIFIER")))
            .isEqualTo("VERDICT");
    }

    // ── Loop CONTINUE tests ───────────────────────────────────────────────────

    @Test
    void shouldContinue_toTransactionAnalyst() {
        assertThat(router.route(stateWith(0.30, 1, "TRANSACTION_ANALYST")))
            .isEqualTo("TRANSACTION_ANALYST");
    }

    @Test
    void shouldContinue_toRiskScorer() {
        assertThat(router.route(stateWith(0.55, 2, "RISK_SCORER")))
            .isEqualTo("RISK_SCORER");
    }

    @Test
    void shouldContinue_toGeoVerifier() {
        assertThat(router.route(stateWith(0.70, 3, "GEO_VERIFIER")))
            .isEqualTo("GEO_VERIFIER");
    }
}
