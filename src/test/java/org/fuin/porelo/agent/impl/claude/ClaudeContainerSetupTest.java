package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.fuin.porelo.agent.api.AgentException;
import org.fuin.porelo.agent.api.ContainerFile;
import org.fuin.porelo.agent.api.McpServer;
import org.fuin.porelo.agent.api.SetupContext;
import org.fuin.porelo.contracts.base.Json;
import org.junit.jupiter.api.Test;

/** Tests for {@link ClaudeContainerSetup}. */
class ClaudeContainerSetupTest {

    private static final String TOKEN = "porelo_pt_example";

    private List<ContainerFile> files(String type) {
        return withToken(TOKEN, type);
    }

    private List<ContainerFile> withToken(String token, String type) {
        return new ClaudeContainerSetup()
                .files(
                        new org.fuin.porelo.agent.api.SetupContext(
                                token, type, "/workspace", "", "anthropic"));
    }

    private List<String> paths(List<ContainerFile> files) {
        return files.stream().map(ContainerFile::path).toList();
    }

    private Map<?, ?> parse(ContainerFile file) {
        return (Map<?, ?>) Json.parse(file.content());
    }

    private ContainerFile named(String path, String type) {
        return files(type).stream().filter(f -> f.path().equals(path)).findFirst().orElseThrow();
    }

    private Map<?, ?> settingsAllowing(int subagents) {
        final List<ContainerFile> files =
                new ClaudeContainerSetup()
                        .files(
                                new org.fuin.porelo.agent.api.SetupContext(
                                        TOKEN, "oauth", "/workspace", "", "anthropic", subagents));
        return parse(
                files.stream()
                        .filter(f -> f.path().equals(ClaudeSettings.FILE))
                        .findFirst()
                        .orElseThrow());
    }

    @Test
    void takesEveryToolThatStartsAnAgentAwayFromATaskThatAllowsNone() {

        // Measured on 2.1.311: with any of the three left, a subagent starts, in bypass mode too.
        final Map<?, ?> settings = settingsAllowing(0);

        assertThat(((Map<?, ?>) settings.get("permissions")).get("deny"))
                .as("the subagent tool, a workflow's agents and a forked skill each start one")
                .isEqualTo(List.of("Agent", "Workflow", "Skill"));
        final Map<?, ?> env = (Map<?, ?>) settings.get("env");
        assertThat(env.get("CLAUDE_CODE_MAX_CONCURRENT_SUBAGENTS")).isNull();
        assertThat(env.get("CLAUDE_CODE_MAX_SUBAGENT_SPAWN_DEPTH")).isNull();
    }

    @Test
    void holdsATaskToTheSubagentsItAllowsAtOnceAndNoneOfTheirOwn() {

        final Map<?, ?> settings = settingsAllowing(2);

        assertThat(((Map<?, ?>) settings.get("permissions")).get("deny"))
                .as("a workflow's agents and a forked skill run outside the count and the depth")
                .isEqualTo(List.of("Workflow", "Skill"));
        final Map<?, ?> env = (Map<?, ?>) settings.get("env");
        assertThat(env.get("CLAUDE_CODE_MAX_CONCURRENT_SUBAGENTS")).isEqualTo("2");
        assertThat(env.get("CLAUDE_CODE_MAX_SUBAGENT_SPAWN_DEPTH")).isEqualTo("1");
    }

    @Test
    void answersTheQuestionsAFreshContainerWouldBeAsked() {

        // Measured: without these the CLI runs its first-run wizard, and the login menu it offers
        // there is part of the wizard rather than any check of the credential.
        final Map<?, ?> config = parse(named(ClaudeFirstRun.FILE, "oauth"));

        assertThat(config.get("hasCompletedOnboarding")).isEqualTo(Boolean.TRUE);
        assertThat(
                        ((Map<?, ?>) ((Map<?, ?>) config.get("projects")).get("/workspace"))
                                .get("hasTrustDialogAccepted"))
                .isEqualTo(Boolean.TRUE);
        // Measured on 2.1.292: unanswered, the CLI opens by offering to make auto mode the
        // default, and a task's agent waits at that question instead of reaching work.
        assertThat(config.get("hasSeenAutoDefaultNudge"))
                .as("the auto mode question is answered, so the task's agent is not stopped at it")
                .isEqualTo(Boolean.TRUE);
        // Measured on 2.1.311: without it /status warns that a native installation runs while the
        // configured install method is 'not set'.
        assertThat(config.get("installMethod")).isEqualTo("native");
        // Measured on 2.1.352: without it the diff panel opens by itself at the first edit.
        assertThat(config.get("diffSidebarOpen"))
                .as("the diff panel stays closed until the person opens it")
                .isEqualTo(Boolean.FALSE);
    }

    @Test
    void answersTheBypassModeWarningWhicheverWayTheModeIsEntered() {

        // Measured: in bypass mode the CLI opens with a full-screen warning whose default answer
        // is "No, exit", whether the mode comes from the flag or from defaultMode. It is not a
        // permission prompt, so no flag answers it, and unattended nobody can.
        final Map<?, ?> settings = parse(named(ClaudeSettings.FILE, "oauth"));

        assertThat(((Map<?, ?>) settings.get("permissions")).get("defaultMode"))
                .isEqualTo("bypassPermissions");
        assertThat(settings.get("skipDangerousModePermissionPrompt")).isEqualTo(Boolean.TRUE);
    }

    @Test
    void keepsTheCliAtThePinnedVersion() {

        // Measured on 2.1.267: without this the CLI downloaded 2.1.276 within 90 seconds and
        // announced "Update installed". DISABLE_UPDATES also refuses 'claude update'.
        final Map<?, ?> settings = parse(named(ClaudeSettings.FILE, "oauth"));

        assertThat(((Map<?, ?>) settings.get("env")).get("DISABLE_UPDATES")).isEqualTo("1");
    }

    @Test
    void endsATaskStartSoonWhenTheProviderRefusesItsKey() {

        // Measured on 2.1.337: a refused key cost 10 retries over 187 seconds, none 1 second.
        final Map<?, ?> settings = parse(named(ClaudeSettings.FILE, "oauth"));

        assertThat(((Map<?, ?>) settings.get("env")).get("CLAUDE_CODE_MAX_RETRIES"))
                .as(
                        "a refused key ends the start within seconds, a brief overload is still retried")
                .isEqualTo("3");
    }

    @Test
    void keepsNoMemoryOfItsOwnInATask() {

        // Measured on 2.1.292: before, /memory said "Auto-memory true"; with this in the
        // settings' env it says false (off on 2.1.326), and Enter on that menu entry leaves it so.
        final Map<?, ?> settings = parse(named(ClaudeSettings.FILE, "oauth"));

        assertThat(((Map<?, ?>) settings.get("env")).get("CLAUDE_CODE_DISABLE_AUTO_MEMORY"))
                .as(
                        "what holds across tasks reaches the agent only through reviewed repository rules")
                .isEqualTo("1");
    }

    @Test
    void letsAModelTheCliDoesNotKnowUseItsOwnWindow() {

        // Measured on 2.1.267 with z-ai/glm-5.3-flash over OpenRouter: the CLI says the model
        // "isn't
        // described by this version's model catalog" and holds the session to 200k tokens. With
        // this
        // set it says nothing and leaves the window to the provider, as before 2.1.267.
        final Map<?, ?> settings = parse(named(ClaudeSettings.FILE, "oauth"));

        assertThat(
                        ((Map<?, ?>) settings.get("env"))
                                .get("CLAUDE_CODE_DISABLE_UNKNOWN_MODEL_WINDOW_ENFORCEMENT"))
                .isEqualTo("1");
    }

    @Test
    void switchesClaudesOwnAttributionOffSoOnlyTheTasksTrailerIsWritten() {

        // Measured on 2.1.311: unset, the CLI asks for "Co-Authored-By: <model> <noreply@...>",
        // which the shared rules refuse; empty, its reminder says to add no attribution lines.
        final Map<?, ?> settings = parse(named(ClaudeSettings.FILE, "oauth"));

        assertThat(settings.get("attribution"))
                .as("neither a commit nor a pull request gets Claude Code's own attribution")
                .isEqualTo(Map.of("commit", "", "pr", ""));
    }

    @Test
    void writesTheTrailerCommandAndChangesNoGitSetting() {

        assertThat(named(ClaudeCommitTrailer.COMMAND, "oauth").content())
                .as("the command Porelo's commit hook runs lies among the agent's files")
                .isEqualTo(ClaudeCommitTrailer.script());
        assertThat(ClaudeCommitTrailer.arguments())
                .as("run through sh, since the file carries no mode")
                .containsExactly("/bin/sh", ClaudeCommitTrailer.COMMAND);
        assertThat(new ClaudeAgent().definition().commitTrailerArguments())
                .as("the definition names to Porelo's hook the command the setup writes")
                .isEqualTo(ClaudeCommitTrailer.arguments());
        assertThat(parse(named(ClaudeSettings.FILE, "oauth")).get("hooks").toString())
                .as("no session hook installs a git hook or changes git's settings")
                .doesNotContain("git");
    }

    @Test
    void aWaitingHookIsStartedWhereverASessionCanComeToRest() {

        // Measured on 2.1.352: started at the session's start and a turn's end alone, none waited
        // after Esc, and the next line was not taken.
        final Map<?, ?> hooks = (Map<?, ?>) parse(named(ClaudeSettings.FILE, "oauth")).get("hooks");

        assertThat(hooks.keySet()).hasToString("[SessionStart, UserPromptSubmit, Stop]");
        for (final Object event : hooks.values()) {
            final Map<?, ?> group = (Map<?, ?>) ((List<?>) event).getFirst();
            final Map<?, ?> handler = (Map<?, ?>) ((List<?>) group.get("hooks")).getFirst();
            assertThat(handler.get("asyncRewake"))
                    .as("without it the hook would hold the session up instead of waking it")
                    .isEqualTo(Boolean.TRUE);
            assertThat(handler.get("command")).isEqualTo("exec /bin/sh " + ClaudeWake.LISTENER);
        }
        assertThat(named(ClaudeWake.LISTENER, "oauth").content()).isEqualTo(ClaudeWake.listener());
    }

    @Test
    void keepsTheSettingsReadableRatherThanSecret() {

        // Configuration, not a credential: nothing in it is worth hiding, and marking it
        // owner-only would say it was.
        assertThat(named(ClaudeSettings.FILE, "oauth").ownerOnly()).isFalse();
    }

    @Test
    void writesNoCredentialFileForEitherKind() {

        // Measured on 2.1.267: the CLI authenticates from the variable its kind names, and a
        // .credentials.json holding the same token gave no key and no token with the variable gone.
        // A file nothing reads is only a second copy of the token.
        for (final String kind : List.of("api-key", "oauth")) {
            assertThat(paths(files(kind)))
                    .containsExactlyInAnyOrder(
                            ClaudeFirstRun.FILE,
                            ClaudeSettings.FILE,
                            ClaudeCommitTrailer.COMMAND,
                            ClaudeWake.COMMAND,
                            ClaudeWake.LISTENER);
        }
    }

    @Test
    void approvesTheTasksOwnApiKeySoTheCliDoesNotAskAboutIt() {

        // Measured on 2.1.267: started with ANTHROPIC_API_KEY set, the CLI asks whether to use
        // "a custom API key" and recommends No - which refuses the only credential the task has.
        // Its last 20 characters under customApiKeyResponses.approved remove the dialog.
        final String token = "porelo_pt_0123456789abcdefghijklmnopqrstuvwxyz";
        final ContainerFile file = namedIn(withToken(token, "api-key"), ClaudeFirstRun.FILE);

        final Map<?, ?> responses = (Map<?, ?>) parse(file).get("customApiKeyResponses");
        assertThat(responses.get("approved"))
                .isEqualTo(List.of(token.substring(token.length() - 20)));
        // Part of a token is still part of a token.
        assertThat(file.ownerOnly()).isTrue();
    }

    @Test
    void approvesNothingWithoutAnApiKeyToApprove() {

        // No key in the environment, no dialog to answer - and nothing of a token in a file
        // that is readable.
        for (final ContainerFile file :
                List.of(
                        namedIn(withToken("", "api-key"), ClaudeFirstRun.FILE),
                        namedIn(withToken(TOKEN, "oauth"), ClaudeFirstRun.FILE))) {
            assertThat(parse(file).get("customApiKeyResponses")).isNull();
            assertThat(file.ownerOnly()).isFalse();
        }
    }

    private ContainerFile namedIn(List<ContainerFile> files, String path) {
        return files.stream().filter(f -> f.path().equals(path)).findFirst().orElseThrow();
    }

    @Test
    void placesWhatIsNotACredentialForATaskThatHasNone() {

        // Measured on a VM: none of the files were placed without a token, so a person
        // logging in inside the container met every dialog these files exist to answer.
        assertThat(paths(withToken("", "oauth")))
                .contains(ClaudeFirstRun.FILE, ClaudeSettings.FILE);
    }

    @Test
    void refusesACredentialKindThisProviderDoesNotStore() {

        // An unknown kind would reach the CLI in the default variable and fail looking exactly like
        // a wrong key, which sends whoever reads it looking at the credential, not at the mistake.
        assertThatThrownBy(() -> files("subscription"))
                .isInstanceOf(AgentException.class)
                .hasMessageContaining("subscription")
                .hasMessageContaining("api-key")
                .hasMessageContaining("oauth");
    }

    @Test
    void setsUpBothKindsThisProviderDoesStore() {

        // The other half of the refusal above: the two known kinds still set a task up, so the
        // guard cannot be satisfied by rejecting everything.
        assertThat(files("api-key")).isNotEmpty();
        assertThat(files("oauth")).isNotEmpty();
    }

    private static final String GATEWAY = "http://127.0.0.1:9420/mcp";

    private static final List<McpServer> SERVERS =
            List.of(
                    new McpServer("tickets", GATEWAY, "porelo_pt_tickets"),
                    new McpServer("wiki", GATEWAY, "porelo_pt_wiki"));

    private static List<ContainerFile> withServers(
            String token, String endpoint, List<McpServer> servers) {
        return new ClaudeContainerSetup()
                .files(
                        new SetupContext(
                                token, "oauth", "/workspace", endpoint, "anthropic", 0, servers));
    }

    private static Map<?, ?> projectOf(ContainerFile file) {
        final Map<?, ?> root = (Map<?, ?>) Json.parse(file.content());
        return (Map<?, ?>) ((Map<?, ?>) root.get("projects")).get("/workspace");
    }

    private static ContainerFile firstRun(List<McpServer> servers) {
        return withServers(TOKEN, "", servers).stream()
                .filter(file -> file.path().equals(ClaudeFirstRun.FILE))
                .findFirst()
                .orElseThrow();
    }

    // Harm: a server the task may use is missing, or one is asked with the other's token. Under the
    // project, since there a repository's own .mcp.json does not replace it.
    @Test
    void namesEachServerWithItsOwnTokenUnderTheProject() {
        final ContainerFile file = firstRun(SERVERS);

        assertThat(file.ownerOnly()).as("it holds the task's tokens").isTrue();
        assertThat(projectOf(file).get("mcpServers"))
                .isEqualTo(
                        Map.of(
                                "tickets", server("porelo_pt_tickets"),
                                "wiki", server("porelo_pt_wiki")));
    }

    private static Map<String, Object> server(String token) {
        return Map.of(
                "type",
                "http",
                "url",
                GATEWAY,
                "headers",
                Map.of("Authorization", "Bearer " + token));
    }

    @Test
    void namesNoServerForATaskWithoutServers() {
        final ContainerFile file = firstRun(List.of());

        assertThat(projectOf(file).containsKey("mcpServers")).isFalse();
        assertThat(file.ownerOnly()).as("it holds no token").isFalse();
    }

    // Harm: a value that leaves its place in the file, or a token repeated in an error.
    @Test
    void refusesAServersBadAddressOrTokenWithoutRepeatingIt() {
        for (final McpServer bad :
                List.of(
                        new McpServer("tickets", "ftp://marker.example/mcp", "porelo_pt_x"),
                        new McpServer("tickets", GATEWAY, "marker\"\nx"))) {
            assertThatThrownBy(() -> firstRun(List.of(bad)))
                    .as("the refused value must not be in the message")
                    .isInstanceOf(AgentException.class)
                    .hasMessageNotContaining("marker");
        }
    }
}
