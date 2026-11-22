package org.fuin.porelo.agent.impl.claude;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The stand-in for Windows' reg.exe that lets the task image's rm waiver hold on a WSL host.
 *
 * <p>Prevents two harms: a task on a WSL host that stops on a question nobody answers, because the
 * CLI ignores the waiver while its managed-settings queries go unanswered; and a stand-in the agent
 * could replace, or one that answers more than "no policy" and so tells the CLI something false.
 */
class RegistryStandInTest {

    static final String PATH = "/mnt/c/Windows/System32/reg.exe";

    static final List<String> DIRECTORIES =
            List.of("/mnt", "/mnt/c", "/mnt/c/Windows", "/mnt/c/Windows/System32");

    static final List<String> KEYS =
            List.of("HKLM\\SOFTWARE\\Policies\\ClaudeCode", "HKCU\\SOFTWARE\\Policies\\ClaudeCode");

    static final String NOT_FOUND = "unable to find the specified registry key or value";

    @Test
    void theImageWritesTheStandInOwnedByRootWithItsDirectories() {

        final String line = standInLine();
        final String dirs = String.join(" ", DIRECTORIES);
        assertThat(line)
                .as("the image line makes each of %s root's and not writable by others", dirs)
                .contains("install -d -o root -g root -m 0755 " + dirs)
                .contains("chown root:root " + dirs)
                .contains("chmod 0755 " + dirs);
        assertThat(line)
                .as("the stand-in itself is root's, mode 0755")
                .endsWith("chown root:root " + PATH + " && chmod 0755 " + PATH);
        assertThat(new ClaudeAgent().definition().installAsAgent())
                .as("no line the agent runs writes under /mnt")
                .noneMatch(agentLine -> agentLine.contains("/mnt"));
    }

    @Test
    void theStandInComesAfterTheWaiverItServes() {

        final List<String> lines = new ClaudeAgent().definition().installAsRoot();
        assertThat(lines.indexOf(standInLine()))
                .as("the stand-in follows the waiver's ENV line")
                .isGreaterThan(
                        lines.indexOf("ENV CLAUDE_CODE_EVEN_MORE_DANGEROUSLY_SKIP_PERMISSIONS=1"));
    }

    @Test
    void bothPolicyQueriesAreAnsweredAsHoldingNoPolicy(@TempDir final Path dir) throws Exception {

        for (final String shell : shells()) {
            for (final String key : KEYS) {
                final Result result = run(shell, dir, "query", key, "/v", "Settings");
                assertThat(result.exit())
                        .as("exit under %s for %s, as Windows answers a missing key", shell, key)
                        .isEqualTo(1);
                assertThat(result.stderr())
                        .as("stderr under %s for %s", shell, key)
                        .isEqualTo(
                                "ERROR: The system was unable to find the specified registry key"
                                        + " or value.\n");
                assertThat(result.stdout()).as("stdout under %s for %s", shell, key).isEmpty();
            }
        }
    }

    @Test
    void everyOtherCallIsRefusedSilently(@TempDir final Path dir) throws Exception {

        final List<List<String>> others =
                List.of(
                        List.of(),
                        List.of("query"),
                        List.of("query", "HKLM\\SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion"),
                        List.of("query", KEYS.get(0), "/v", "Other"),
                        List.of("query", KEYS.get(0), "/ve"),
                        List.of("query", KEYS.get(0), "/v", "Settings", "/reg:64"),
                        List.of("query", KEYS.get(0) + " /v Settings"),
                        List.of("query", "hklm\\software\\policies\\claudecode", "/v", "Settings"),
                        List.of("QUERY", KEYS.get(1), "/v", "Settings"),
                        List.of("add", KEYS.get(0), "/v", "Settings", "/d", "{}"),
                        List.of("query", "HKLMXSOFTWAREXPoliciesXClaudeCode", "/v", "Settings"),
                        List.of("query", "HKLMSOFTWAREPoliciesClaudeCode", "/v", "Settings"));
        for (final String shell : shells()) {
            for (final List<String> call : others) {
                final Result result = run(shell, dir, call.toArray(String[]::new));
                assertThat(result.exit())
                        .as("exit under %s for %s, a call the stand-in does not know", shell, call)
                        .isEqualTo(2);
                assertThat(result.stdout() + result.stderr())
                        .as("output under %s for %s", shell, call)
                        .isEmpty();
            }
        }
    }

    /**
     * The stand-in's text, as the image writes it: the image line's printf run by {@code sh}.
     *
     * @return The script.
     * @throws IOException If the temporary file cannot be written or read.
     * @throws InterruptedException If interrupted while {@code sh} runs.
     */
    static String script() throws IOException, InterruptedException {
        final String line = standInLine();
        final int from = line.indexOf("printf '%s\\n' ");
        final int to = line.indexOf(" > " + PATH);
        assertThat(from).as("the printf that writes the stand-in").isNotNegative();
        assertThat(to).as("the redirection into %s", PATH).isGreaterThan(from);
        final Path file = Files.createTempFile("reg", ".exe");
        try {
            final Process process =
                    new ProcessBuilder(
                                    "sh",
                                    "-c",
                                    line.substring(from, to) + " > \"$1\"",
                                    "sh",
                                    file.toString())
                            .redirectErrorStream(true)
                            .start();
            final String said = new String(process.getInputStream().readAllBytes(), UTF_8);
            assertThat(process.waitFor(10, TimeUnit.SECONDS)).as("the printf ends").isTrue();
            assertThat(process.exitValue()).as("exit of the image's printf: %s", said).isZero();
            final String text = Files.readString(file, UTF_8);
            assertThat(text).as("the stand-in's first line").startsWith("#!/bin/sh\n");
            return text;
        } finally {
            Files.delete(file);
        }
    }

    private static String standInLine() {
        final List<String> lines =
                new ClaudeAgent()
                        .definition().installAsRoot().stream()
                                .filter(
                                        line ->
                                                line.startsWith("RUN ")
                                                        && line.contains(" > " + PATH))
                                .toList();
        assertThat(lines).as("the image line that writes %s", PATH).hasSize(1);
        return lines.get(0);
    }

    private static List<String> shells() {
        // "direct" runs the file as the CLI does, by its first line.
        final List<String> shells = new ArrayList<>(List.of("direct", "sh"));
        // Fedora's /bin/sh is bash, Debian's and Ubuntu's dash: the stand-in answers alike under
        // both.
        if (Files.isExecutable(Path.of("/bin/bash"))) {
            shells.add("bash");
        }
        if (Files.isExecutable(Path.of("/bin/dash"))) {
            shells.add("dash");
        }
        return shells;
    }

    private static Result run(final String shell, final Path dir, final String... args)
            throws IOException, InterruptedException {
        final Path file = dir.resolve("reg.exe");
        Files.writeString(file, script());
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rwxr-xr-x"));
        final List<String> command =
                new ArrayList<>(
                        "direct".equals(shell)
                                ? List.of(file.toString())
                                : List.of(shell, file.toString()));
        command.addAll(List.of(args));
        final Path out = dir.resolve("out");
        final Path err = dir.resolve("err");
        final Process process =
                new ProcessBuilder(command)
                        .directory(dir.toFile())
                        .redirectOutput(out.toFile())
                        .redirectError(err.toFile())
                        .start();
        assertThat(process.waitFor(10, TimeUnit.SECONDS))
                .as("the stand-in under %s ends", shell)
                .isTrue();
        return new Result(
                process.exitValue(), Files.readString(out, UTF_8), Files.readString(err, UTF_8));
    }

    private record Result(int exit, String stdout, String stderr) {}
}
