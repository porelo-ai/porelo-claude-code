package org.fuin.porelo.agent.impl.claude;

import java.util.Map;
import org.fuin.porelo.agent.api.AgentEnd;
import org.fuin.porelo.contracts.base.Json;
import org.jspecify.annotations.Nullable;

/** Reads how Claude's run ended from its {@code result} line. */
final class ClaudeRunEnd {

    /** The error of a failed run whose result line says neither a reason nor an error subtype. */
    private static final String NO_REASON = "the run ended with an error and gave no reason";

    /**
     * A provider's refusal, as Claude Code writes it into the result: {@code API Error: 402 ...}.
     */
    private static final java.util.regex.Pattern PROVIDER_STATUS =
            java.util.regex.Pattern.compile("API Error: (\\d{3})\\b");

    private ClaudeRunEnd() {}

    /**
     * Reads one line for how the run ended: the {@code result} line, marked {@code is_error} or
     * with an error subtype when the run stopped before its end.
     *
     * @param line One raw line of output.
     * @return How the run ended, or {@code null} for a line that is not its end.
     */
    static @Nullable AgentEnd ended(String line) {
        final String trimmed = line.strip();
        if (!trimmed.startsWith("{")) {
            return null;
        }
        final Object parsed;
        try {
            parsed = Json.parse(trimmed);
        } catch (RuntimeException ex) {
            return null;
        }
        if (!(parsed instanceof Map<?, ?> event) || !"result".equals(event.get("type"))) {
            return null;
        }
        if (!ClaudeResultLine.failed(event)) {
            return new AgentEnd(true, "", AgentEnd.AGENT, null);
        }
        final String said = ClaudeResultLine.said(event);
        final String error =
                ClaudeStreamJsonFormatter.visible(said.isEmpty() ? errorSubtype(event) : said);
        final java.util.regex.Matcher status = PROVIDER_STATUS.matcher(error);
        return status.find()
                ? new AgentEnd(false, error, AgentEnd.PROVIDER, Integer.valueOf(status.group(1)))
                : new AgentEnd(false, error, AgentEnd.AGENT, null);
    }

    /**
     * The subtype, when it names something other than success; otherwise that the line gave no
     * reason, since "success" or a missing subtype is no error text.
     */
    private static String errorSubtype(Map<?, ?> event) {
        return event.get("subtype") instanceof String subtype && !"success".equals(subtype)
                ? subtype
                : NO_REASON;
    }
}
