package com.banking.fraud.controller;

import com.banking.fraud.service.FraudInvestigationResult;
import com.banking.fraud.service.FraudInvestigationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST API for the fraud investigation agent.
 *
 * POST /api/fraud/investigate
 *   → triggers the full multi-agent LangGraph loop
 *   → returns the verdict, customer message, and agent trace
 */
@Slf4j
@RestController
@RequestMapping("/api/fraud")
@RequiredArgsConstructor
public class FraudInvestigationController {

    private final FraudInvestigationService fraudInvestigationService;

    /**
     * Main endpoint — triggers the agent graph.
     *
     * Example request:
     * {
     *   "customerId": "C001",
     *   "message": "I see a $4200 casino charge in Vegas but I'm in Mumbai right now"
     * }
     */
    @PostMapping("/investigate")
    public ResponseEntity<FraudInvestigationResult> investigate(
            @Valid @RequestBody InvestigationRequest request) {

        log.info("Received investigation request: customer={}", request.getCustomerId());

        FraudInvestigationResult result = fraudInvestigationService.investigate(
            request.getCustomerId(),
            request.getMessage()
        );

        return ResponseEntity.ok(result);
    }

    /**
     * Health check / demo endpoint.
     * Returns the two pre-seeded scenarios you can test.
     */
    @GetMapping("/demo-scenarios")
    public ResponseEntity<?> demoScenarios() {
        return ResponseEntity.ok(new Object() {
            public final String description = "POST to /api/fraud/investigate with one of these payloads";
            public final Object[] scenarios = {
                new Object() {
                    public final String name = "Fraud scenario (C001)";
                    public final String customerId = "C001";
                    public final String message =
                        "I see a $4200 casino charge in Las Vegas and two ATM withdrawals, " +
                        "but I'm currently in Mumbai. These are not my transactions.";
                    public final String expectedVerdict = "BLOCK";
                },
                new Object() {
                    public final String name = "Clean scenario (C002)";
                    public final String customerId = "C002";
                    public final String message =
                        "I see a Starbucks charge I don't remember making. " +
                        "It's only $5.50 though.";
                    public final String expectedVerdict = "CLEAR or MANUAL_REVIEW";
                }
            };
        });
    }

    // ── Request DTO ───────────────────────────────────────────────────────────

    @Data
    public static class InvestigationRequest {
        @NotBlank(message = "customerId is required")
        private String customerId;

        @NotBlank(message = "message is required")
        private String message;
    }
}
