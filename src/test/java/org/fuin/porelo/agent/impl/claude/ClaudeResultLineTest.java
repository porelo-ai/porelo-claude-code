package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.fuin.porelo.contracts.base.Json;
import org.junit.jupiter.api.Test;

/** Tests for how the {@code result} record is said as a log line. */
class ClaudeResultLineTest {

    @Test
    void saysARunEndedWithAnErrorRatherThanDone() {

        // A provider's refusal still ends the stream with a result line; read as "done" it hid why
        // nothing happened.
        assertThat(
                        line(
                                "{\"type\":\"result\",\"subtype\":\"success\",\"is_error\":true,"
                                        + "\"num_turns\":1,\"result\":\"API Error: 402 This request requires more credits\"}"))
                .isEqualTo(
                        "-- ended with an error: API Error: 402 This request requires more credits, 1 turn");
        assertThat(
                        line(
                                "{\"type\":\"result\",\"subtype\":\"error_max_turns\",\"is_error\":true,"
                                        + "\"num_turns\":12}"))
                .isEqualTo("-- ended with an error (error_max_turns), 12 turns");
        assertThat(
                        line(
                                "{\"type\":\"result\",\"subtype\":\"success\",\"is_error\":false,"
                                        + "\"num_turns\":2}"))
                .isEqualTo("-- done, 2 turns");
    }

    private static String line(String record) {
        return ClaudeResultLine.line((Map<?, ?>) Json.parse(record));
    }
}
