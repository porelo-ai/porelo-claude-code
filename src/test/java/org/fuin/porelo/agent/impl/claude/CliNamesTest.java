package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The update job's check that a Claude Code release still names the token URL and client id the
 * adapter renews a subscription login with, and the waiver notice the log drops.
 *
 * <p>Prevents two harms: a release taken although it renews elsewhere or words the notice anew, so
 * a task's sign-in stops renewing or the log shows the waiver notice again; and every release
 * stopped because the binary packs the same texts another way, so the update job takes none.
 */
class CliNamesTest {

    private static final Path SCRIPT = Path.of(".github/scripts/cli-names.sh");

    private static final String WAIVER_KEY = "bypass-removal-waiver";

    private static final String WAIVER_TEXT =
            "CLAUDE_CODE_EVEN_MORE_DANGEROUSLY_SKIP_PERMISSIONS is set, so dangerous rm commands";

    /** As Claude Code 2.1.345 holds the texts: end to end, keys apart from their values. */
    private static final String PACKED =
            "tengu_sorted_waterfall"
                    + ClaudeCredentialExtractor.TOKEN_URL
                    + "active_config00000000-0000-4000-8000-00000000c4a"
                    + ClaudeCredentialExtractor.CLIENT_ID
                    + "https://platform.claude.com/oauth/authorize"
                    + "organization policy."
                    + WAIVER_KEY
                    + "policy_limits_await_ms"
                    + WAIVER_TEXT
                    + " are not blocked";

    /** As Claude Code 2.1.332 holds them: an object literal of the production endpoints. */
    private static final String LITERAL =
            "BASE_API_URL:\"https://api.anthropic.com\",TOKEN_URL:\""
                    + ClaudeCredentialExtractor.TOKEN_URL
                    + "\",CLIENT_ID:\""
                    + ClaudeCredentialExtractor.CLIENT_ID
                    + "\"};{key:\""
                    + WAIVER_KEY
                    + "\",text:\""
                    + WAIVER_TEXT
                    + " are not blocked\"}";

    @Test
    void passesAReleaseThatPacksItsTextsEndToEnd(@TempDir final Path dir) throws Exception {

        final ScriptRuns.Run run = check(dir, PACKED);

        assertThat(run.exit()).as("exit for packed texts:%n%s", run.output()).isZero();
    }

    @Test
    void passesAReleaseThatNamesThemInAnObjectLiteral(@TempDir final Path dir) throws Exception {

        final ScriptRuns.Run run = check(dir, LITERAL);

        assertThat(run.exit()).as("exit for an object literal:%n%s", run.output()).isZero();
    }

    @Test
    void stopsAReleaseThatRenewsWithAnotherClientId(@TempDir final Path dir) throws Exception {

        final ScriptRuns.Run run =
                check(
                        dir,
                        PACKED.replace(
                                ClaudeCredentialExtractor.CLIENT_ID,
                                "11111111-2222-4333-8444-555555555555"));

        assertThat(run.exit()).as("exit for another client id:%n%s", run.output()).isEqualTo(1);
        assertThat(run.output())
                .contains("[" + ClaudeCredentialExtractor.CLIENT_ID + "]")
                .doesNotContain("[" + ClaudeCredentialExtractor.TOKEN_URL + "]");
    }

    @Test
    void stopsAReleaseThatRenewsAtAnotherUrl(@TempDir final Path dir) throws Exception {

        final ScriptRuns.Run run =
                check(
                        dir,
                        PACKED.replace(
                                ClaudeCredentialExtractor.TOKEN_URL,
                                "https://platform.claude.com/v2/oauth/token"));

        assertThat(run.exit()).as("exit for another token URL:%n%s", run.output()).isEqualTo(1);
        assertThat(run.output()).contains("[" + ClaudeCredentialExtractor.TOKEN_URL + "]");
    }

    @Test
    void stopsAReleaseThatWordsTheWaiverNoticeAnew(@TempDir final Path dir) throws Exception {

        final ScriptRuns.Run run =
                check(dir, PACKED.replace("dangerous rm commands", "risky rm commands"));

        assertThat(run.exit()).as("exit for new words:%n%s", run.output()).isEqualTo(1);
        assertThat(run.output()).contains("[" + WAIVER_TEXT + "]");
    }

    @Test
    void stopsAReleaseThatRenamesTheWaiverNotice(@TempDir final Path dir) throws Exception {

        final ScriptRuns.Run run = check(dir, PACKED.replace(WAIVER_KEY, "removal-bypass-waiver"));

        assertThat(run.exit()).as("exit for a renamed key:%n%s", run.output()).isEqualTo(1);
        assertThat(run.output()).contains("[" + WAIVER_KEY + "]");
    }

    @Test
    void sayThatABinaryItCannotReadWasNotChecked(@TempDir final Path dir) throws Exception {

        // A file grep cannot read must not read as a release that dropped the texts.
        final Path unreadable = Files.createDirectory(dir.resolve("claude"));
        final ScriptRuns.Run run =
                ScriptRuns.run(
                        "bash " + SCRIPT.toAbsolutePath() + " " + unreadable + " x\n",
                        dir,
                        Map.of());

        assertThat(run.exit()).as("exit for a binary not read:%n%s", run.output()).isEqualTo(2);
        assertThat(run.output()).doesNotContain("missing");
    }

    @Test
    void refusesAnEmptyTextThatEveryBinaryWouldHold(@TempDir final Path dir) throws Exception {

        // A constant the job failed to read out of the source must not pass as found.
        final Path file = dir.resolve("claude");
        Files.writeString(file, PACKED);
        final ScriptRuns.Run run =
                ScriptRuns.run(
                        "bash " + SCRIPT.toAbsolutePath() + " " + file + " ''\n", dir, Map.of());

        assertThat(run.exit()).as("exit for an empty text:%n%s", run.output()).isEqualTo(2);
    }

    private static ScriptRuns.Run check(final Path dir, final String binary) throws Exception {
        final Path file = dir.resolve("claude");
        Files.writeString(file, binary);
        return ScriptRuns.run(
                "bash "
                        + SCRIPT.toAbsolutePath()
                        + " "
                        + file
                        + " '"
                        + ClaudeCredentialExtractor.TOKEN_URL
                        + "' '"
                        + ClaudeCredentialExtractor.CLIENT_ID
                        + "' '"
                        + WAIVER_KEY
                        + "' '"
                        + WAIVER_TEXT
                        + "'\n",
                dir,
                Map.of());
    }
}
