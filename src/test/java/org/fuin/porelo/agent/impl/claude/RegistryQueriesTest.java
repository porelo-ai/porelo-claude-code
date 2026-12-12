package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The update job's check that a Claude Code release still asks the registry as the task image's
 * reg.exe stand-in answers.
 *
 * <p>Prevents two harms: a release taken although it asks other keys, so the rm waiver silently
 * stops holding on a WSL host; and every release stopped because the binary spells the same keys
 * another way, so the update job takes none.
 */
class RegistryQueriesTest {

    private static final Path SCRIPT = Path.of(".github/scripts/registry-queries.sh");

    /** What every release so far names beside the keys, as its binary holds it. */
    private static final String REST =
            """
            E0t="/mnt/c/Windows/System32/reg.exe";var FQl="unable to find the specified registry \
            key or value";process.env.WSL_DISTRO_NAME;"CLAUDE_CODE_EVEN_MORE_DANGEROUSLY_SKIP_\
            PERMISSIONS has no effect while the Windows registry cannot be read for managed \
            settings: dangerous rm commands keep their usual checks"
            """;

    @Test
    void passesAReleaseThatWritesTheKeysOutInFull(@TempDir final Path dir) throws Exception {

        // As Claude Code 2.1.311 holds them.
        final ScriptRuns.Run run =
                check(
                        dir,
                        "a=\"HKLM\\SOFTWARE\\Policies\\ClaudeCode\",b=\"HKCU\\SOFTWARE\\Policies\\"
                                + "ClaudeCode\";"
                                + REST);

        assertThat(run.exit()).as("exit for keys written out:%n%s", run.output()).isZero();
    }

    @Test
    void passesAReleaseThatAssemblesTheKeys(@TempDir final Path dir) throws Exception {

        // As Claude Code 2.1.332 holds them: a template on a variable named ClaudeCode.
        final ScriptRuns.Run run =
                check(
                        dir,
                        "var r=\"ClaudeCode\",rXt=`HKLM\\\\SOFTWARE\\\\Policies\\\\${r}`,"
                                + "m2o=`HKCU\\\\SOFTWARE\\\\Policies\\\\${r}`,GQn=\"Settings\";"
                                + REST);

        assertThat(run.exit()).as("exit for assembled keys:%n%s", run.output()).isZero();
    }

    @Test
    void stopsAReleaseThatAssemblesOtherKeys(@TempDir final Path dir) throws Exception {

        final ScriptRuns.Run run =
                check(
                        dir,
                        "var r=\"ClaudeCodeNext\",rXt=`HKLM\\\\SOFTWARE\\\\Policies\\\\${r}`,"
                                + "m2o=`HKCU\\\\SOFTWARE\\\\Policies\\\\${r}`;"
                                + REST);

        assertThat(run.exit()).as("exit for other keys:%n%s", run.output()).isEqualTo(1);
        assertThat(run.output())
                .contains("[HKLM\\SOFTWARE\\Policies\\ClaudeCode]")
                .contains("[HKCU\\SOFTWARE\\Policies\\ClaudeCode]");
    }

    @Test
    void stopsAReleaseThatAsksOneKeyLess(@TempDir final Path dir) throws Exception {

        final ScriptRuns.Run run =
                check(
                        dir,
                        "var r=\"ClaudeCode\",rXt=`HKLM\\\\SOFTWARE\\\\Policies\\\\${r}`;" + REST);

        assertThat(run.exit()).as("exit for one key:%n%s", run.output()).isEqualTo(1);
        assertThat(run.output())
                .contains("[HKCU\\SOFTWARE\\Policies\\ClaudeCode]")
                .doesNotContain("[HKLM");
    }

    @Test
    void stopsAReleaseThatNoLongerSaysTheRegistryCannotBeRead(@TempDir final Path dir)
            throws Exception {

        final ScriptRuns.Run run =
                check(
                        dir,
                        "a=\"HKLM\\SOFTWARE\\Policies\\ClaudeCode\",b=\"HKCU\\SOFTWARE\\Policies\\"
                                + "ClaudeCode\";"
                                + REST.replace("cannot be read", "is unreadable"));

        assertThat(run.exit()).as("exit without the warning:%n%s", run.output()).isEqualTo(1);
        assertThat(run.output()).contains("[has no effect while the Windows registry");
    }

    @Test
    void stopsATemplateOnAnotherVariableThanTheOneHoldingClaudeCode(@TempDir final Path dir)
            throws Exception {

        // ClaudeCode is declared, but the keys are built on another variable.
        final ScriptRuns.Run run =
                check(
                        dir,
                        "var q=\"Other\";var r=\"ClaudeCode\",rXt=`HKLM\\\\SOFTWARE\\\\Policies\\\\${q}`,"
                                + "m2o=`HKCU\\\\SOFTWARE\\\\Policies\\\\${q}`;"
                                + REST);

        assertThat(run.exit())
                .as("exit for keys on another variable:%n%s", run.output())
                .isEqualTo(1);
        assertThat(run.output())
                .contains("[HKLM\\SOFTWARE\\Policies\\ClaudeCode]")
                .contains("[HKCU\\SOFTWARE\\Policies\\ClaudeCode]");
    }

    @Test
    void passesAReleaseThatPacksTheKeysBetweenOtherTexts(@TempDir final Path dir) throws Exception {

        // As Claude Code 2.1.346 holds them: texts end to end, with nothing between them.
        final ScriptRuns.Run run =
                check(
                        dir,
                        "key or valueHKCU\\SOFTWARE\\Policies\\ClaudeCodeHKLM\\SOFTWARE\\Policies\\"
                                + "ClaudeCodethe value exceeds;"
                                + REST);

        assertThat(run.exit()).as("exit for packed keys:%n%s", run.output()).isZero();
    }

    @Test
    void stopsATemplateThatGoesOnPastClaudeCode(@TempDir final Path dir) throws Exception {

        // Assembled, a key with more after ClaudeCode's variable is another key.
        final ScriptRuns.Run run =
                check(
                        dir,
                        "var r=\"ClaudeCode\",rXt=`HKLM\\\\SOFTWARE\\\\Policies\\\\${r}`,"
                                + "m2o=`HKCU\\\\SOFTWARE\\\\Policies\\\\${r}x`;"
                                + REST);

        assertThat(run.exit()).as("exit for a longer key:%n%s", run.output()).isEqualTo(1);
        assertThat(run.output())
                .contains("[HKCU\\SOFTWARE\\Policies\\ClaudeCode]")
                .doesNotContain("[HKLM");
    }

    @Test
    void sayThatABinaryItCannotReadWasNotChecked(@TempDir final Path dir) throws Exception {

        // A file grep cannot read must not read as a release that dropped the keys.
        final Path unreadable = Files.createDirectory(dir.resolve("claude"));
        final ScriptRuns.Run run =
                ScriptRuns.run(
                        "bash " + SCRIPT.toAbsolutePath() + " " + unreadable + "\n", dir, Map.of());

        assertThat(run.exit()).as("exit for a binary not read:%n%s", run.output()).isEqualTo(2);
        assertThat(run.output()).doesNotContain("missing");
    }

    private static ScriptRuns.Run check(final Path dir, final String binary) throws Exception {
        final Path file = dir.resolve("claude");
        Files.writeString(file, binary);
        return ScriptRuns.run("bash " + SCRIPT.toAbsolutePath() + " " + file + "\n", dir, Map.of());
    }
}
