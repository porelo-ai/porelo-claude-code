package org.fuin.porelo.agent.impl.claude;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.fuin.porelo.agent.api.McpServer;
import org.fuin.porelo.contracts.base.Json;

/**
 * The answers a fresh container would otherwise be asked for.
 *
 * <p>Measured, not documented. A container has never been logged in, so the CLI runs its first-run
 * wizard: it asks for a theme, then offers a login menu, then asks whether the workspace is
 * trusted. The login menu belongs to that wizard rather than to any check of the credential - with
 * the wizard marked done, the task's token is used without question, phantom or not.
 *
 * <p><strong>This is the agent's own state, not the provider's.</strong> It would look the same
 * whoever served the model, which is why it is kept apart from the settings beside it. The task's
 * MCP servers stand here too, since this is the file the CLI reads a project's servers from.
 */
final class ClaudeFirstRun {

    /** Where the CLI keeps the answers to its first-run questions. */
    static final String FILE = "/home/agent/.claude.json";

    private ClaudeFirstRun() {
        throw new UnsupportedOperationException("Utility class");
    }

    /** How much of a key the CLI remembers an answer by - measured on 2.1.267. */
    private static final int KEY_TAIL = 20;

    /**
     * Returns the document that marks the first run as done and names the task's MCP servers. With
     * a server in it, it holds the task's token for that server.
     *
     * @param workspace Directory the agent works in.
     * @param apiKey Key the task puts in {@code ANTHROPIC_API_KEY}, or empty when it puts none.
     * @param servers MCP servers the task may use, checked.
     * @return File content.
     */
    static String document(String workspace, String apiKey, List<McpServer> servers) {

        final Map<String, Object> project = new LinkedHashMap<>();
        // Asked once per directory. In a container that directory is new every time, so without
        // this every task begins by asking whether the operator trusts their own project.
        project.put("hasTrustDialogAccepted", true);
        project.put("allowedTools", List.of());
        if (!servers.isEmpty()) {
            // Here and not at the root: a repository's own .mcp.json does not replace these.
            project.put("mcpServers", mcpServers(servers));
        }

        final Map<String, Object> root = new LinkedHashMap<>();
        root.put("hasCompletedOnboarding", true);
        // From 2.1.292 the CLI offers once to make auto mode the default, and a task's agent would
        // wait at that question. Seen, it is not asked again; the task keeps bypass mode, which
        // the container makes safe (ClaudeSettings).
        root.put("hasSeenAutoDefaultNudge", true);
        root.put("theme", "dark");
        // Measured on 2.1.311: unset, /status warns that a native installation runs while the
        // configured install method is 'not set'.
        root.put("installMethod", "native");
        // Measured on 2.1.352: unset, the diff panel opens by itself at the first edit on a wide
        // terminal. What the person then chooses with /diff Claude Code keeps in a file of its own,
        // which wins over this; see doc/decisions.md.
        root.put("diffSidebarOpen", false);
        root.put("projects", Map.of(workspace, project));
        if (!apiKey.isBlank()) {
            // A key in the environment makes the CLI ask whether to use it, recommending No. The
            // key is the phantom token Porelo minted for this task, so No refuses the only
            // credential there is; see doc/decisions.md.
            final String tail = apiKey.substring(Math.max(0, apiKey.length() - KEY_TAIL));
            root.put("customApiKeyResponses", Map.of("approved", List.of(tail)));
        }
        return Json.write(root);
    }

    private static Map<String, Object> mcpServers(List<McpServer> servers) {
        final Map<String, Object> entries = new LinkedHashMap<>();
        for (final McpServer server : servers) {
            final Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("type", "http");
            entry.put("url", server.address());
            entry.put("headers", Map.of("Authorization", "Bearer " + server.token()));
            entries.put(server.name(), entry);
        }
        return entries;
    }
}
