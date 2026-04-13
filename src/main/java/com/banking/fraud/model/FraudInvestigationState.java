package com.banking.fraud.model;

import org.bsc.langgraph4j.state.AgentState;
import org.bsc.langgraph4j.state.Channel;
import org.bsc.langgraph4j.state.Channels;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * THE SHARED GRAPH STATE — the heart of LangGraph4j.
 *
 * In LangGraph4j 1.8.x, state extends AgentState which is a Map<String,Object>
 * wrapper. Every agent node receives the current state, does its work,
 * and returns a Map of ONLY the keys it wants to update. The runtime merges
 * the updates before passing to the next node.
 *
 * Key fields that drive the loop condition:
 *   - confidence  : grows as evidence is gathered; loop exits at >= 0.85
 *   - iteration   : safety valve; loop exits at >= 5
 *   - nextAgent   : supervisor's routing decision each iteration
 *   - verdict     : set by VerdictAgent at the end (CLEAR / BLOCK / MANUAL_REVIEW)
 *
 * The SCHEMA defines how list fields are merged across state updates.
 * Channels.appending() means list updates APPEND rather than replace —
 * this is how the agentLog accumulates entries from every agent.
 */
public class FraudInvestigationState extends AgentState {

    // ── State key constants (avoids typo bugs) ────────────────────────────────
    public static final String CUSTOMER_ID       = "customerId";
    public static final String CUSTOMER_MESSAGE  = "customerMessage";
    public static final String TRANSACTIONS      = "transactions";
    public static final String FLAGGED_TXNS      = "flaggedTransactions";
    public static final String RISK_SCORE        = "riskScore";
    public static final String CONFIDENCE        = "confidence";
    public static final String LOCATION_MISMATCH = "locationMismatch";
    public static final String SUSPICIOUS_IP     = "suspiciousIp";
    public static final String LOGIN_LOCATION    = "loginLocation";
    public static final String NEXT_AGENT        = "nextAgent";
    public static final String ITERATION         = "iteration";
    public static final String VERDICT           = "verdict";
    public static final String RESPONSE_MSG      = "responseMessage";
    public static final String AGENT_LOG         = "agentLog";

    /**
     * Schema — tells LangGraph4j how to MERGE updates for each key.
     *   Channels.appending() → list values are appended, not replaced.
     *   Default channel      → last-write wins (scalars, strings).
     */
    public static Map<String, Channel<?>> SCHEMA = Map.of(
        AGENT_LOG,    Channels.appending(ArrayList::new),
        TRANSACTIONS, Channels.appending(ArrayList::new),
        FLAGGED_TXNS, Channels.appending(ArrayList::new)
    );

    public FraudInvestigationState(Map<String, Object> initData) {
        super(initData);
    }

    // ── Typed accessors ───────────────────────────────────────────────────────

    public String customerId()      { return this.<String>value(CUSTOMER_ID).orElse(""); }
    public String customerMessage() { return this.<String>value(CUSTOMER_MESSAGE).orElse(""); }
    public double riskScore()       { return this.<Double>value(RISK_SCORE).orElse(0.0); }
    public double confidence()      { return this.<Double>value(CONFIDENCE).orElse(0.0); }
    public int iteration()          { return this.<Integer>value(ITERATION).orElse(0); }
    public boolean locationMismatch(){ return this.<Boolean>value(LOCATION_MISMATCH).orElse(false); }
    public String nextAgent()       { return this.<String>value(NEXT_AGENT).orElse(""); }
    public String verdict()         { return this.<String>value(VERDICT).orElse(""); }
    public String responseMessage() { return this.<String>value(RESPONSE_MSG).orElse(""); }
    public String suspiciousIp()    { return this.<String>value(SUSPICIOUS_IP).orElse(null); }
    public String loginLocation()   { return this.<String>value(LOGIN_LOCATION).orElse(null); }

    @SuppressWarnings("unchecked")
    public List<Transaction> transactions() {
        return (List<Transaction>) this.<List<?>>value(TRANSACTIONS).orElse(List.of());
    }

    @SuppressWarnings("unchecked")
    public List<Transaction> flaggedTransactions() {
        return (List<Transaction>) this.<List<?>>value(FLAGGED_TXNS).orElse(List.of());
    }

    @SuppressWarnings("unchecked")
    public List<String> agentLog() {
        return (List<String>) this.<List<?>>value(AGENT_LOG).orElse(List.of());
    }

    // ── Convenience helpers ───────────────────────────────────────────────────

    public boolean hasTransactions()     { return !transactions().isEmpty(); }
    public boolean hasRiskScore()        { return riskScore() > 0.0; }
    public boolean hasGeoVerification()  { return loginLocation() != null; }

    /** Build a single-entry log list for appending via state update map. */
    public static List<String> logEntry(int iteration, String message) {
        return List.of("[iter=" + iteration + "] " + message);
    }
}
