package org.fuin.porelo.agent.impl.claude;

import java.util.List;
import java.util.Map;
import org.fuin.porelo.agent.api.AgentContracts;
import org.fuin.porelo.agent.api.AgentEnd;
import org.fuin.porelo.agent.api.AgentMain;
import org.fuin.porelo.agent.api.AnswerUsage;
import org.fuin.porelo.agent.api.ContainerSetup;
import org.fuin.porelo.agent.api.CredentialExtractor;
import org.fuin.porelo.agent.api.Finder;
import org.fuin.porelo.agent.api.HeadlessCommandBuilder;
import org.fuin.porelo.agent.api.HeadlessFlags;
import org.fuin.porelo.agent.api.ImageLayer;
import org.fuin.porelo.agent.api.LogFormatter;
import org.fuin.porelo.agent.api.RunRequest;
import org.fuin.porelo.agent.api.ToolEvent;
import org.fuin.porelo.agent.api.YamlAgent;
import org.fuin.porelo.agent.wire.UsageReaders;
import org.fuin.porelo.wire.adapter.AdapterDescription;
import org.jspecify.annotations.Nullable;

/**
 * Claude Code.
 *
 * <p>Seven overrides, all because the definition genuinely cannot express them, and all living here
 * rather than in Porelo:
 *
 * <ul>
 *   <li>the credential is an OAuth token nested in a JSON file Claude writes at login;
 *   <li>what it finds of itself on the host depends on several files read in Claude's own order;
 *   <li>a fresh container needs the files Claude reads at its first run and its settings;
 *   <li>the output is a stream of JSON objects rather than lines of text;
 *   <li>how the run ended is read from the last of those objects, the result line;
 *   <li>the tool calls are read from those objects, by the ids that join a call's start and end;
 *   <li>the usage its provider's answers show is read in their wire format, by porelo-agent-wire.
 * </ul>
 *
 * Everything else is {@code claude.yaml}: the command, the image layer and the headless flags are
 * answered from it. The describe names every function this class answers, since Porelo calls no
 * other.
 */
public final class ClaudeAgent extends YamlAgent {

    /** Constructor. */
    public ClaudeAgent() {
        super("claude", UsageReaders.declaration());
    }

    @Override
    public AdapterDescription describe() {
        return AdapterDescription.of(
                "claude",
                List.of(),
                AdapterDescription.Service.of(
                        AgentContracts.AGENT,
                        List.of("oauth", "api-key"),
                        "definition",
                        "build-command",
                        "extract-credential",
                        "find",
                        "container-setup",
                        "format-log",
                        "ended",
                        "tool-events",
                        "image-layer",
                        "headless",
                        "read-usage"));
    }

    @Override
    public List<String> headlessCommand(RunRequest request) {
        return HeadlessCommandBuilder.build(definition(), request);
    }

    @Override
    public CredentialExtractor credentialExtractor() {
        return new ClaudeCredentialExtractor();
    }

    /**
     * Says what Claude Code finds of itself on the host; overrides the agent API's default once
     * Porelo publishes it.
     *
     * @return Finder reading Claude Code's own files.
     */
    @Override
    public Finder finder() {
        return ClaudeFindings.onThisMachine();
    }

    @Override
    public ContainerSetup containerSetup() {
        return new ClaudeContainerSetup();
    }

    @Override
    public LogFormatter logFormatter() {
        return new ClaudeStreamJsonFormatter();
    }

    @Override
    public @Nullable AgentEnd ended(String line) {
        return ClaudeRunEnd.ended(line);
    }

    @Override
    public List<ToolEvent> toolEvents(String line) {
        return ClaudeToolEvents.of(line);
    }

    @Override
    public @Nullable AnswerUsage readUsage(
            String target,
            String request,
            boolean stream,
            List<String> events,
            int status,
            Map<String, String> headers) {
        return UsageReaders.read(target, request, stream, events, status, headers);
    }

    @Override
    public ImageLayer imageLayer() {
        return definition().imageLayer();
    }

    @Override
    public HeadlessFlags headless() {
        return definition().headless();
    }

    /**
     * Entry point of the {@code adapter} binary.
     *
     * @param args Command line arguments.
     */
    public static void main(String[] args) {
        AgentMain.run(new ClaudeAgent(), args);
    }
}
