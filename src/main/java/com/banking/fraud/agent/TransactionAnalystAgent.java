package com.banking.fraud.agent;

import com.banking.fraud.model.FraudInvestigationState;
import com.banking.fraud.model.Transaction;
import com.banking.fraud.repository.TransactionRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.banking.fraud.model.FraudInvestigationState.*;

/**
 * TRANSACTION ANALYST AGENT — worker node #1.
 *
 * What it does:
 *   1. Fetches last 30 days of transactions from DB
 *   2. Asks Claude to identify suspicious ones based on the complaint
 *   3. Returns ONLY the updated keys: transactions, flaggedTransactions, confidence, agentLog
 *
 * After returning, the graph automatically routes back to SUPERVISOR.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionAnalystAgent {

    private final TransactionRepository txnRepo;
    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;

    public Map<String, Object> analyze(FraudInvestigationState state) {
        log.info("TransactionAnalyst running for customer={}", state.customerId());

        List<Transaction> transactions = txnRepo.findRecentByCustomer(
            state.customerId(),
            LocalDateTime.now().minusDays(30)
        );

        Map<String, Object> updates = new HashMap<>();

        if (transactions.isEmpty()) {
            log.warn("No transactions found for customer={}", state.customerId());
            updates.put(TRANSACTIONS, List.of());
            updates.put(FLAGGED_TXNS, List.of());
            updates.put(CONFIDENCE, 0.2);
            updates.put(AGENT_LOG, logEntry(state.iteration(), "TransactionAnalyst: no transactions found"));
            return updates;
        }

        // Ask LLM to flag suspicious transactions
        String txnLines = transactions.stream()
            .map(Transaction::toPromptLine)
            .collect(Collectors.joining("\n"));

        String prompt = """
            A bank customer filed a fraud complaint: "%s"

            Their last 30 days of transactions:
            %s

            Identify transaction IDs that look suspicious given the complaint.
            Consider: foreign countries, large amounts (>$500), gambling/ATM categories,
            multiple same-day ATM withdrawals, transactions far from home country (IN).

            Reply with ONLY a JSON array of IDs. Example: ["TXN004","TXN005"]
            If nothing looks suspicious, reply: []
            """.formatted(state.customerMessage(), txnLines);

        List<String> flaggedIds = parseFlaggedIds(
            chatClient.prompt().user(prompt).call().content()
        );

        List<Transaction> flagged = transactions.stream()
            .filter(t -> flaggedIds.contains(t.getId()))
            .toList();

        double newConfidence = flagged.isEmpty() ? 0.35 : 0.55;

        log.info("TransactionAnalyst: {}/{} flagged, confidence={}",
            flagged.size(), transactions.size(), newConfidence);

        updates.put(TRANSACTIONS, transactions);
        updates.put(FLAGGED_TXNS, flagged);
        updates.put(CONFIDENCE, newConfidence);
        updates.put(AGENT_LOG, logEntry(state.iteration(),
            String.format("TransactionAnalyst: %d total, %d flagged, confidence=%.2f",
                transactions.size(), flagged.size(), newConfidence)));
        return updates;
    }

    private List<String> parseFlaggedIds(String llmResponse) {
        try {
            String clean = llmResponse
                .replaceAll("(?s)```json\\s*", "")
                .replaceAll("```", "")
                .trim();
            return objectMapper.readValue(clean, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            log.warn("Could not parse flagged IDs: {}", llmResponse);
            return Collections.emptyList();
        }
    }
}
