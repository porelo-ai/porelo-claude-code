package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.fuin.porelo.agent.api.AnswerUsage;
import org.fuin.porelo.agent.wire.UsageReaders;
import org.junit.jupiter.api.Test;

/**
 * Porelo knows no provider's wire format: the usage of Claude Code's answers is read here, from
 * what Porelo's proxy saw. Claude Code speaks Messages, to Anthropic and through OpenRouter alike.
 * The answers are written from the provider's documentation, with synthetic values.
 */
class ClaudeUsageTest {

    private final ClaudeAgent agent = new ClaudeAgent();

    @Test
    void readsAWholeMessagesAnswer() {

        final AnswerUsage usage =
                agent.readUsage(
                        "/v1/messages?beta=true",
                        "{\"model\":\"asked-model\"}",
                        false,
                        List.of(
                                "{\"model\":\"answered-model\",\"stop_reason\":\"end_turn\","
                                        + "\"usage\":{\"input_tokens\":70,\"cache_read_input_tokens\":30,"
                                        + "\"cache_creation_input_tokens\":10,\"output_tokens\":20}}"));

        assertThat(usage).as("a generating request is read").isNotNull();
        assertThat(usage.modelAsked())
                .as("the model the request asked for")
                .isEqualTo("asked-model");
        assertThat(usage.modelAnswered())
                .as("the model the answer names")
                .isEqualTo("answered-model");
        assertThat(
                        Arrays.asList(
                                usage.input(),
                                usage.cacheRead(),
                                usage.cacheWrite(),
                                usage.output()))
                .as("the counts the answer reports")
                .containsExactly(70L, 30L, 10L, 20L);
        assertThat(usage.complete()).as("whether the answer ended").isTrue();
        assertThat(usage.error()).as("whether the answer is an error").isFalse();
    }

    @Test
    void readsAMessagesStreamThroughOpenRouter() {

        final AnswerUsage usage =
                agent.readUsage(
                        "/api/v1/messages",
                        "{\"stream\":true}",
                        true,
                        List.of(
                                "event: message_start\ndata: {\"type\":\"message_start\",\"message\":"
                                        + "{\"model\":\"m\",\"usage\":{\"input_tokens\":7,\"output_tokens\":1}}}",
                                "event: content_block_start\ndata: {\"type\":\"content_block_start\","
                                        + "\"index\":0,\"content_block\":{\"type\":\"tool_use\",\"name\":\"Bash\"}}",
                                "event: message_delta\ndata: {\"type\":\"message_delta\","
                                        + "\"usage\":{\"output_tokens\":5}}",
                                "event: message_stop\ndata: {\"type\":\"message_stop\"}"));

        assertThat(usage).as("a generating request is read").isNotNull();
        assertThat(usage.input()).as("the input count").isEqualTo(7L);
        assertThat(usage.output()).as("the closing count, not the opening one").isEqualTo(5L);
        assertThat(usage.tools()).as("the tools called").containsExactly(Map.entry("Bash", 1L));
        assertThat(usage.complete()).as("whether the answer ended").isTrue();
    }

    @Test
    void readsNothingOfARequestThatGeneratesNothing() {

        assertThat(agent.readUsage("/v1/models", "{}", false, List.of("{}")))
                .as("a request that generates nothing is not read")
                .isNull();
    }

    @Test
    void declaresTheRequestsPoreloObservesAsTheReadersKnowThem() {

        // Without the declaration Porelo observes no request, and every usage is unknown.
        assertThat(agent.definition().usage())
                .as("the declaration is the readers' own")
                .isEqualTo(UsageReaders.declaration());
        assertThat(agent.definition().usage().paths())
                .as("the requests this agent sends are observed")
                .contains("/v1/messages");
    }
}
