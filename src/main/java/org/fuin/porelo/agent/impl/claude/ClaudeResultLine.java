package org.fuin.porelo.agent.impl.claude;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import org.fuin.porelo.agent.support.LogText;

/**
 * Reads Claude's {@code result} record: whether the run stopped before its end, what it said last,
 * and its turns and cost, which the log line and the run's end both draw on.
 */
final class ClaudeResultLine {

    private ClaudeResultLine() {}

    /**
     * Whether a result line reports a run that stopped before its end: a provider's refusal or a
     * turn limit still ends with one, marked {@code is_error} or with an error subtype.
     */
    static boolean failed(Map<?, ?> event) {
        return Boolean.TRUE.equals(event.get("is_error"))
                || String.valueOf(event.get("subtype")).startsWith("error");
    }

    /** What the result line says, on one line, or empty when it says nothing. */
    static String said(Map<?, ?> event) {
        return event.get("result") instanceof String text && !text.isBlank()
                ? text.strip().replaceAll("\\s+", " ")
                : "";
    }

    /** The result record as one log line: how the run ended, its turns and its cost. */
    static String line(Map<?, ?> event) {
        final Object cost = event.get("total_cost_usd");
        final Object turns = event.get("num_turns");
        final boolean failed = failed(event);
        final StringBuilder out = new StringBuilder(failed ? "-- ended with an error" : "-- done");
        if (failed) {
            final Object subtype = event.get("subtype");
            if (subtype != null && !"success".equals(subtype)) {
                out.append(" (").append(subtype).append(')');
            }
            final String said = said(event);
            if (!said.isEmpty()) {
                out.append(": ").append(LogText.cut(said));
            }
        }
        if (turns != null) {
            final String count = number(turns);
            out.append(", ").append(count).append("1".equals(count) ? " turn" : " turns");
        }
        if (cost != null) {
            // Claude Code prices every run at API rates, a subscription's included. Said as such,
            // so a person on a subscription does not read a bill; four places, because a double
            // carries seventeen digits nobody priced.
            out.append(", about $")
                    .append(
                            cost instanceof Number n
                                    ? BigDecimal.valueOf(n.doubleValue())
                                            .setScale(4, RoundingMode.HALF_UP)
                                            .stripTrailingZeros()
                                            .toPlainString()
                                    : String.valueOf(cost))
                    .append(" at API prices");
        }
        return out.toString();
    }

    private static String number(Object value) {
        return value instanceof Number n && n.doubleValue() == Math.floor(n.doubleValue())
                ? String.valueOf((long) n.doubleValue())
                : String.valueOf(value);
    }
}
