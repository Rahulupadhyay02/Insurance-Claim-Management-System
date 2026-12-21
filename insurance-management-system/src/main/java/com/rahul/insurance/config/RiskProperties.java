package com.rahul.insurance.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Risk engine tuning. These used to be magic numbers in the Java code;
 * now they live in config, so they can be changed without a code change.
 */
@ConfigurationProperties(prefix = "risk")
public record RiskProperties(
    @DefaultValue("0.45") double anomalyWeight,
    @DefaultValue("0.55") double llmWeight,
    /** Scores below this are LOW (straight-through processing). */
    @DefaultValue("35") int mediumThreshold,
    /** Scores at or above this are HIGH (send to investigation). */
    @DefaultValue("70") int highThreshold,
    /** If both branches score at least this, the final score is raised to bothElevatedFloor. */
    @DefaultValue("60") double bothElevatedTrigger,
    @DefaultValue("75") double bothElevatedFloor,
    /** A very high anomaly score alone raises the final score to severeAnomalyFloor. */
    @DefaultValue("75") double severeAnomalyTrigger,
    @DefaultValue("70") double severeAnomalyFloor,
    /** If both branches score at most this, the final score is capped at it. */
    @DefaultValue("20") double bothCleanCap,
    /** Minimum LLM score when the description looks like a prompt-injection attempt. */
    @DefaultValue("80") double promptInjectionFloor
) {
    /** Defaults, used by unit tests. */
    public static RiskProperties defaults() {
        return new RiskProperties(0.45, 0.55, 35, 70, 60, 75, 75, 70, 20, 80);
    }
}
