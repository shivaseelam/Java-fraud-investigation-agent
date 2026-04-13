package com.banking.fraud;

import com.banking.fraud.service.FraudInvestigationResult;
import com.banking.fraud.service.FraudInvestigationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test — runs the full agent graph.
 * Only executes when ANTHROPIC_API_KEY is set in the environment.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "ANTHROPIC_API_KEY", matches = ".+")
class FraudInvestigationIntegrationTest {

    @Autowired
    private FraudInvestigationService service;

    @Test
    void fraudScenario_C001_shouldReturnHighRiskVerdict() {
        FraudInvestigationResult result = service.investigate(
            "C001",
            "I see a $4200 casino charge in Las Vegas and two ATM withdrawals, "
            + "but I am currently in Mumbai. These are not my transactions."
        );

        System.out.println("\n=== AGENT TRACE ===");
        result.getAgentTrace().forEach(System.out::println);
        System.out.printf("=== VERDICT: %s (risk=%.2f confidence=%.2f iter=%d) ===%n%n",
            result.getVerdict(), result.getRiskScore(),
            result.getConfidence(), result.getIterationsRun());

        assertThat(result.getVerdict()).isNotNull();
        assertThat(result.getResponseMessage()).isNotBlank();
        assertThat(result.getIterationsRun()).isGreaterThan(0);
        assertThat(result.getRiskScore()).isGreaterThan(0.0);
        assertThat(result.getVerdict()).isIn("BLOCK", "MANUAL_REVIEW");
    }

    @Test
    void cleanScenario_C002_shouldReturnLowRisk() {
        FraudInvestigationResult result = service.investigate(
            "C002",
            "I see a Starbucks charge for $5.50 I don't remember making."
        );

        System.out.printf("=== VERDICT: %s (risk=%.2f) ===%n",
            result.getVerdict(), result.getRiskScore());

        assertThat(result.getVerdict()).isNotNull();
        assertThat(result.getRiskScore()).isLessThan(0.75);
    }
}
