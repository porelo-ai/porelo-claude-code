package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;

import org.fuin.porelo.agent.api.AgentEnd;
import org.junit.jupiter.api.Test;

/** Tests for how {@link ClaudeRunEnd} reads the end of its run. */
class ClaudeRunEndTest {

    @Test
    void readsAProvidersRefusalWithItsStatus() {

        assertThat(
                        ClaudeRunEnd.ended(
                                "{\"type\":\"result\",\"subtype\":\"success\",\"is_error\":true,"
                                        + "\"result\":\"API Error: 402 This request requires more credits\"}"))
                .isEqualTo(
                        new AgentEnd(
                                false,
                                "API Error: 402 This request requires more credits",
                                AgentEnd.PROVIDER,
                                402));
    }

    @Test
    void readsATurnLimitAsTheAgentsOwnStop() {

        assertThat(
                        ClaudeRunEnd.ended(
                                "{\"type\":\"result\",\"subtype\":\"error_max_turns\",\"is_error\":true}"))
                .isEqualTo(new AgentEnd(false, "error_max_turns", AgentEnd.AGENT, null));
    }

    @Test
    void readsAFinishedRun() {

        assertThat(
                        ClaudeRunEnd.ended(
                                "{\"type\":\"result\",\"subtype\":\"success\",\"is_error\":false,"
                                        + "\"result\":\"Done.\"}"))
                .isEqualTo(new AgentEnd(true, "", AgentEnd.AGENT, null));
    }

    @Test
    void answersNothingForALineThatIsNotTheEnd() {

        assertThat(ClaudeRunEnd.ended("{\"type\":\"assistant\",\"message\":{\"content\":[]}}"))
                .isNull();
        assertThat(ClaudeRunEnd.ended("not json")).isNull();
    }
}
