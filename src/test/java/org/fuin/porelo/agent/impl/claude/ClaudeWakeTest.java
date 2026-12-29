package org.fuin.porelo.agent.impl.claude;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.fuin.porelo.agent.api.ContainerFile;
import org.fuin.porelo.agent.api.SetupContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/** Harm: a wake that is lost, or reported as handed over though the model never gets it. */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ClaudeWakeTest {

    private static final String LINE = "A message waits - read it; \"now\" & $(echo x)";

    @TempDir Path home;

    @Test
    void theDefinitionNamesTheCommandTheSetupWrites() {
        assertThat(new ClaudeAgent().definition().wakeCommandFor(LINE))
                .as("through sh, since the file carries no mode, and the line as one argument")
                .containsExactly("/bin/sh", ClaudeWake.COMMAND, LINE);
        assertThat(
                        new ClaudeContainerSetup()
                                .files(new SetupContext("", "api-key", "/workspace", "", "p")))
                .as("a command that is not in the container would leave the agent asleep")
                .contains(ContainerFile.of(ClaudeWake.COMMAND, ClaudeWake.script()));
    }

    @Test
    void theWaitingHookGivesTheLineToTheModel() throws Exception {
        final Process hook = listener("cli", "exec /bin/sh \"$0\"");

        assertThat(ended(wake()).code()).as("the hook took the line").isZero();
        final Ended ended = ended(hook);
        assertThat(ended.code()).as("the exit code that wakes Claude Code").isEqualTo(2);
        assertThat(ended.err()).as("what the model is given").isEqualTo(LINE + "\n");
    }

    @Test
    void aLineItsHookTookButNeverGaveIsGivenByTheNext() throws Exception {
        Files.writeString(
                Files.createDirectories(home.resolve("porelo-wake")).resolve("taken"), LINE);

        final Ended ended = ended(listener("cli", "exec /bin/sh \"$0\""));

        assertThat(ended.code()).isEqualTo(2);
        assertThat(ended.err()).as("the line its command reported as handed over").isEqualTo(LINE);
    }

    @Test
    void aLineNoHookTakesIsTakenBackAndReported() throws Exception {
        final Ended wake = ended(wake());

        assertThat(wake.code()).as("nobody took the line").isEqualTo(1);
        assertThat(wake.err()).contains("did not take the line");
        assertThat(waiting()).as("a line left behind would be handed over twice").isEmpty();
    }

    @Test
    void ofTwoLinesAtOnceTheOneNobodyTookIsReported() throws Exception {
        final Process first = wake();
        final Process second = wake();
        while (waiting().size() < 2) {
            Thread.sleep(20);
        }
        Files.delete(waiting().getFirst());

        assertThat(List.of(ended(first).code(), ended(second).code()))
                .as("one line was taken, the other was not")
                .containsExactlyInAnyOrder(0, 1);
    }

    @Test
    void anUnattendedRunNeitherWaitsNorTakesALine() throws Exception {
        assertThat(ended(listener("sdk-cli", "exec /bin/sh \"$0\"")).code())
                .as("the hook ends at once, so the run does")
                .isZero();
    }

    @Test
    void onlyOneHookWaits() throws Exception {
        final Process first = listener("cli", "exec /bin/sh \"$0\"");
        // Its pause between two looks, which it reaches only with the lock.
        while (first.toHandle()
                .children()
                .noneMatch(child -> child.info().command().orElse("").endsWith("sleep"))) {
            Thread.sleep(20);
        }

        assertThat(ended(listener("cli", "exec /bin/sh \"$0\"")).code())
                .as("a second hook ends, or every turn would leave one more")
                .isZero();
        assertThat(first.isAlive()).isTrue();
        first.destroy();
        assertThat(first.waitFor(20, TimeUnit.SECONDS)).isTrue();
    }

    @Test
    void aHookWhoseCliIsGoneTakesNoLine() throws Exception {
        // The shell in between ends at once, as a CLI that was closed.
        final Process gone = listener("cli", "/bin/sh \"$0\" >/dev/null 2>&1 & sleep 0.3");
        ended(gone);

        assertThat(ended(wake()).code()).as("no session is left to give the line to").isEqualTo(1);
    }

    private List<Path> waiting() throws Exception {
        final Path directory = home.resolve("porelo-wake");
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (var files = Files.list(directory)) {
            return files.filter(file -> file.getFileName().toString().startsWith("line.")).toList();
        }
    }

    private Path written(final String name, final String script) throws Exception {
        final Path file = home.resolve(name);
        // Once: a second run would otherwise empty the script the first still reads.
        return Files.exists(file)
                ? file
                : Files.writeString(file, script.replace("/home/agent/.claude", home.toString()));
    }

    private Process wake() throws Exception {
        return new ProcessBuilder("/bin/sh", written("wake", ClaudeWake.script()).toString(), LINE)
                .start();
    }

    private Process listener(final String entrypoint, final String command) throws Exception {
        final ProcessBuilder builder =
                new ProcessBuilder(
                        "/bin/sh",
                        "-c",
                        command,
                        written("listen", ClaudeWake.listener()).toString());
        builder.environment().put("CLAUDE_CODE_ENTRYPOINT", entrypoint);
        final Process process = builder.start();
        process.getOutputStream().close();
        return process;
    }

    private record Ended(int code, String out, String err) {}

    private static Ended ended(final Process process) throws Exception {
        final String out = new String(process.getInputStream().readAllBytes(), UTF_8);
        final String err = new String(process.getErrorStream().readAllBytes(), UTF_8);
        assertThat(process.waitFor(20, TimeUnit.SECONDS)).as("the script ends").isTrue();
        return new Ended(process.exitValue(), out, err);
    }
}
