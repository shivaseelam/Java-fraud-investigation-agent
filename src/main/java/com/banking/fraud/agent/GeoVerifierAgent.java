package com.banking.fraud.agent;

import com.banking.fraud.model.FraudInvestigationState;
import com.banking.fraud.model.Transaction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.banking.fraud.model.FraudInvestigationState.*;

/**
 * GEO VERIFIER AGENT — worker node #3.
 *
 * Checks whether the customer's last login IP location matches their home country
 * and the locations of flagged transactions.
 *
 * In production: call MaxMind GeoIP / IP-API here.
 * Here: simulated via a static lookup table.
 *
 * Why this matters for the loop:
 *   A confirmed location mismatch gives a +0.25 confidence boost —
 *   often enough to push confidence above 0.85 and trigger loop exit.
 */
@Slf4j
@Component
public class GeoVerifierAgent {

    private static final String HOME_COUNTRY = "IN";

    // Simulated: in production, query your auth/session service
    private static final Map<String, String> LAST_LOGIN_IPS = Map.of(
        "C001", "198.51.100.42",   // geolocates to Las Vegas, US
        "C002", "103.21.58.99"     // geolocates to Bangalore, IN
    );

    private static final Map<String, String> IP_TO_LOCATION = Map.of(
        "198.51.100.42", "Las Vegas, US",
        "103.21.58.99",  "Bangalore, IN"
    );

    public Map<String, Object> verify(FraudInvestigationState state) {
        log.info("GeoVerifier running for customer={}", state.customerId());

        String lastIp = LAST_LOGIN_IPS.getOrDefault(state.customerId(), "unknown");
        String loginLocation = IP_TO_LOCATION.getOrDefault(lastIp, "unknown");

        // Mismatch if login IP is foreign
        boolean ipForeign = !loginLocation.endsWith(", IN");

        // Mismatch if any flagged transaction is in a foreign country
        List<Transaction> flagged = state.flaggedTransactions();
        boolean txnForeign = flagged.stream()
            .anyMatch(t -> !HOME_COUNTRY.equalsIgnoreCase(t.getCountry()));

        boolean isMismatch = ipForeign || txnForeign;

        // Confirmed mismatch is a strong fraud signal → large confidence boost
        double boost = isMismatch ? 0.25 : 0.08;
        double newConfidence = Math.min(state.confidence() + boost, 1.0);

        log.info("GeoVerifier: ip={} location={} mismatch={} newConfidence={}",
            lastIp, loginLocation, isMismatch, newConfidence);

        Map<String, Object> updates = new HashMap<>();
        updates.put(LOCATION_MISMATCH, isMismatch);
        updates.put(SUSPICIOUS_IP,    isMismatch ? lastIp : null);
        updates.put(LOGIN_LOCATION,   loginLocation);
        updates.put(CONFIDENCE,       newConfidence);
        updates.put(AGENT_LOG, logEntry(state.iteration(),
            String.format("GeoVerifier: ip=%s location=%s mismatch=%s confidence=%.2f",
                lastIp, loginLocation, isMismatch, newConfidence)));
        return updates;
    }
}
