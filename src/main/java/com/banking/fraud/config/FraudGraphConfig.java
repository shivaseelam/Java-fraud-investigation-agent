package com.banking.fraud.config;

import com.banking.fraud.agent.*;
import com.banking.fraud.model.FraudInvestigationState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bsc.langgraph4j.CompiledGraph;
import org.bsc.langgraph4j.StateGraph;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

import static org.bsc.langgraph4j.StateGraph.END;
import static org.bsc.langgraph4j.StateGraph.START;

/**
 * FRAUD GRAPH CONFIGURATION
 *
 * Wires all agent nodes and edges into a StateGraph using LangGraph4j 1.8.x API.
 *
 * Graph structure (the cycle is what makes this a graph, not a chain):
 *
 *   START
 *     │
 *     ▼
 *   SUPERVISOR ◄──────────────────────────────────┐
 *     │                                            │  (loop-back edges)
 *     │  FraudGraphRouter evaluates state          │
 *     ├──► TRANSACTION_ANALYST ───────────────────►┤
 *     ├──► RISK_SCORER ────────────────────────────┤
 *     ├──► GEO_VERIFIER ───────────────────────────┘
 *     │
 *     └──► VERDICT ──► END
 *
 * The cycle exists because all three worker nodes have edges back to SUPERVISOR.
 * FraudGraphRouter decides on every iteration: continue looping OR exit to VERDICT.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class FraudGraphConfig {

    private final SupervisorAgent supervisorAgent;
    private final TransactionAnalystAgent transactionAnalystAgent;
    private final RiskScorerAgent riskScorerAgent;
    private final GeoVerifierAgent geoVerifierAgent;
    private final VerdictAgent verdictAgent;
    private final FraudGraphRouter router;

    @Bean
    public CompiledGraph<FraudInvestigationState> compiledFraudGraph() throws Exception {

        // StateGraph is parameterized by our state class.
        // The second argument is the schema (how list channels merge).
        var graph = new StateGraph<>(
            FraudInvestigationState.SCHEMA,
            FraudInvestigationState::new
        );

        // ── Register all nodes ────────────────────────────────────────────────
        // Each node is a function: FraudInvestigationState -> Map<String, Object>
        // The returned map contains ONLY the keys this node wants to update.
        graph.addNode("SUPERVISOR",           supervisorAgent::decide);
        graph.addNode("TRANSACTION_ANALYST",  transactionAnalystAgent::analyze);
        graph.addNode("RISK_SCORER",          riskScorerAgent::score);
        graph.addNode("GEO_VERIFIER",         geoVerifierAgent::verify);
        graph.addNode("VERDICT",              verdictAgent::render);

        // ── Entry point ───────────────────────────────────────────────────────
        graph.addEdge(START, "SUPERVISOR");

        // ── CONDITIONAL EDGES from SUPERVISOR ────────────────────────────────
        // Called after every supervisor execution.
        // router.route() returns the name of the next node.
        // This is WHERE the loop condition is evaluated.
        graph.addConditionalEdges(
            "SUPERVISOR",
            router::route,
            Map.of(
                "TRANSACTION_ANALYST", "TRANSACTION_ANALYST",
                "RISK_SCORER",         "RISK_SCORER",
                "GEO_VERIFIER",        "GEO_VERIFIER",
                "VERDICT",             "VERDICT"
            )
        );

        // ── LOOP-BACK EDGES — these CREATE the cycle ──────────────────────────
        // After each worker updates state, control returns to SUPERVISOR.
        // SUPERVISOR re-evaluates and routes again (loop continues or exits).
        graph.addEdge("TRANSACTION_ANALYST", "SUPERVISOR");
        graph.addEdge("RISK_SCORER",         "SUPERVISOR");
        graph.addEdge("GEO_VERIFIER",        "SUPERVISOR");

        // ── Terminal edge ─────────────────────────────────────────────────────
        graph.addEdge("VERDICT", END);

        CompiledGraph<FraudInvestigationState> compiled = graph.compile();
        log.info("Fraud investigation graph compiled successfully");
        return compiled;
    }
}
