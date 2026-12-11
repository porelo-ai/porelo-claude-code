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

    // A reached subscription limit and a per-minute limit share this body, so only the unified
    // headers tell them apart; its shape is read from another client's source, not recorded.
    private static final String RATE_LIMIT_BODY =
            "{\"type\":\"error\",\"error\":{\"type\":\"rate_limit_error\","
                    + "\"message\":\"This request would exceed your rate limit.\"}}";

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
                                        + "\"cache_creation_input_tokens\":10,\"output_tokens\":20}}"),
                        200,
                        Map.of());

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
        assertThat(usage.limitReached()).as("a normal answer reaches no limit").isNull();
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
                                "event: message_stop\ndata: {\"type\":\"message_stop\"}"),
                        200,
                        Map.of());

        assertThat(usage).as("a generating request is read").isNotNull();
        assertThat(usage.input()).as("the input count").isEqualTo(7L);
        assertThat(usage.output()).as("the closing count, not the opening one").isEqualTo(5L);
        assertThat(usage.tools()).as("the tools called").containsExactly(Map.entry("Bash", 1L));
        assertThat(usage.complete()).as("whether the answer ended").isTrue();
    }

    @Test
    void answersTheReachedSubscriptionLimitAndItsResetFromTheUnifiedHeaders() {

        final AnswerUsage usage =
                agent.readUsage(
                        "/v1/messages?beta=true",
                        "{\"model\":\"asked-model\"}",
                        false,
                        List.of(RATE_LIMIT_BODY),
                        429,
                        Map.of(
                                "anthropic-ratelimit-unified-status", "rejected",
                                "anthropic-ratelimit-unified-reset", "1765443600"));

        assertThat(usage).as("a refused generating request is read").isNotNull();
        assertThat(usage.limitReached())
                .as("the unified status rejected is the subscription's limit")
                .isTrue();
        assertThat(usage.limitResets())
                .as("the reset Anthropic names, in epoch seconds, as UTC")
                .isEqualTo("2025-12-11T09:00:00Z");
    }

    @Test
    void answersNoLimitForAShortRateLimitWithoutTheUnifiedHeaders() {

        final AnswerUsage usage =
                agent.readUsage(
                        "/v1/messages",
                        "{\"model\":\"asked-model\"}",
                        false,
                        List.of(RATE_LIMIT_BODY),
                        429,
                        Map.of());

        assertThat(usage).as("a refused generating request is read").isNotNull();
        assertThat(usage.limitReached()).as("a per-minute limit is no usage limit").isNull();
        assertThat(usage.limitResets()).as("no reset is guessed").isNull();
    }

    @Test
    void answersNoLimitWhileTheUnifiedStatusStillAllows() {

        // A 429 beside an allowing unified status is a per-minute limit; taking it as the
        // subscription's would hold the agent back for hours.
        final AnswerUsage usage =
                agent.readUsage(
                        "/v1/messages",
                        "{\"model\":\"asked-model\"}",
                        false,
                        List.of(RATE_LIMIT_BODY),
                        429,
                        Map.of(
                                "anthropic-ratelimit-unified-status", "allowed_warning",
                                "anthropic-ratelimit-unified-reset", "1765443600"));

        assertThat(usage).as("a refused generating request is read").isNotNull();
        assertThat(usage.limitReached()).as("an allowing status is no usage limit").isNull();
        assertThat(usage.limitResets()).as("no reset is taken without the limit").isNull();
    }

    @Test
    void answersNoLimitForAnOverload() {

        final AnswerUsage usage =
                agent.readUsage(
                        "/v1/messages",
                        "{\"model\":\"asked-model\"}",
                        false,
                        List.of(
                                "{\"type\":\"error\",\"error\":{\"type\":\"overloaded_error\","
                                        + "\"message\":\"Overloaded\"}}"),
                        529,
                        Map.of());

        assertThat(usage).as("a refused generating request is read").isNotNull();
        assertThat(usage.limitReached()).as("an overload is no usage limit").isNull();
    }

    @Test
    void declaresTheUnifiedLimitHeaders() {

        // Porelo passes on only the headers a definition declares; without these two the limit is
        // never seen.
        assertThat(agent.definition().usage().headers())
                .as("the headers that tell Anthropic's usage limit apart")
                .contains(
                        "anthropic-ratelimit-unified-status", "anthropic-ratelimit-unified-reset");
    }

    @Test
    void readsNothingOfARequestThatGeneratesNothing() {

        assertThat(agent.readUsage("/v1/models", "{}", false, List.of("{}"), 200, Map.of()))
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
