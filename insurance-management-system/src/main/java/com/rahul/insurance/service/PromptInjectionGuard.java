package com.rahul.insurance.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Simple defences for user text that is sent to an LLM (OWASP Top 10 for LLM apps, LLM01).
 *
 * 1. sanitize(): limit length and strip characters that could break out of the
 *    <claim_description> tags in the prompt.
 * 2. findMarkers(): spot common "ignore your instructions" phrases. This is a
 *    tripwire, not a complete defence, which is why the risk engine also never
 *    lets the LLM alone decide a claim.
 */
public final class PromptInjectionGuard {

    private PromptInjectionGuard() {}

    private static final int MAX_LENGTH = 2000;

    private static final List<Pattern> MARKERS = List.of(
        Pattern.compile("ignore (all |any |the )?(previous|prior|above|earlier) (instructions|prompts?|rules)"),
        Pattern.compile("disregard (all |any |the )?(previous|prior|above|earlier|your)"),
        Pattern.compile("forget (all |your |the )?(previous |prior )?(instructions|rules)"),
        Pattern.compile("you are now"),
        Pattern.compile("system prompt"),
        Pattern.compile("new instructions"),
        Pattern.compile("(set|return|give|output)\\s+(the\\s+)?(llm\\s?score|risk\\s?score|score)\\s*(to|of|as|=|:)?\\s*\\d"),
        Pattern.compile("\"?llmscore\"?\\s*[:=]"),
        Pattern.compile("</?claim_description>"),
        Pattern.compile("mark (this|the) claim as (low|safe|approved|legitimate)"),
        Pattern.compile("(approve|auto-?approve) this claim")
    );

    public static String sanitize(String text) {
        if (text == null) return "";
        String s = text.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", " ")
            .replace("<", "‹").replace(">", "›")
            .trim();
        return s.length() > MAX_LENGTH ? s.substring(0, MAX_LENGTH) : s;
    }

    public static List<String> findMarkers(String text) {
        List<String> found = new ArrayList<>();
        if (text == null || text.isBlank()) return found;
        String lower = text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        for (Pattern p : MARKERS) {
            var m = p.matcher(lower);
            if (m.find()) found.add("\"" + m.group() + "\"");
        }
        return found;
    }
}
