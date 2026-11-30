package org.fuin.porelo.agent.impl.claude;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Runs a script as a CI runner runs one, with {@code bash -e}, a bare environment and a time limit,
 * against stand-ins for the commands it calls.
 */
final class ScriptRuns {

    /** How long a script may take before the test stops it and fails. */
    static final Duration LIMIT = Duration.ofSeconds(30);

    private ScriptRuns() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * What a script printed and how it exited.
     *
     * @param exit Its exit code.
     * @param output Its standard output and error, in the order written.
     */
    record Run(int exit, String output) {}

    /**
     * Runs a script with {@code bash -e}, as a runner runs a step without a {@code shell}, in a
     * directory and with only the environment given, the machine's git configuration left out.
     *
     * @param script The script.
     * @param dir The working directory.
     * @param env Variables beside {@code PATH} and {@code HOME}; a {@code PATH} given replaces it.
     * @param limit How long it may take.
     * @return What it printed and how it exited.
     * @throws IOException If it cannot be started.
     * @throws InterruptedException If the test is interrupted.
     */
    static Run run(
            final String script,
            final Path dir,
            final Map<String, String> env,
            final Duration limit)
            throws IOException, InterruptedException {
        final Path file = Files.createTempFile("script-run", ".sh");
        // To a file rather than a pipe: reading a pipe to its end would wait out a hang, not the
        // limit.
        final Path out = Files.createTempFile("script-run", ".out");
        try {
            Files.writeString(file, script);
            final ProcessBuilder builder =
                    new ProcessBuilder("bash", "--noprofile", "--norc", "-e", file.toString())
                            .directory(dir.toFile())
                            .redirectErrorStream(true)
                            .redirectOutput(out.toFile());
            builder.environment().clear();
            builder.environment()
                    .put("PATH", System.getenv().getOrDefault("PATH", "/usr/bin:/bin"));
            builder.environment().put("HOME", dir.toString());
            builder.environment().put("LC_ALL", "C");
            builder.environment().put("GIT_CONFIG_GLOBAL", "/dev/null");
            builder.environment().put("GIT_CONFIG_NOSYSTEM", "1");
            builder.environment().putAll(env);
            final Process process = builder.start();
            if (!process.waitFor(limit.toMillis(), TimeUnit.MILLISECONDS)) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
                throw new AssertionError(
                        "the script did not end within "
                                + limit
                                + ":\n"
                                + Files.readString(out, StandardCharsets.UTF_8));
            }
            return new Run(process.exitValue(), Files.readString(out, StandardCharsets.UTF_8));
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(out);
        }
    }

    /**
     * Runs a script as {@link #run(String, Path, Map, Duration)} does, within {@link #LIMIT}.
     *
     * @param script The script.
     * @param dir The working directory.
     * @param env Variables beside {@code PATH} and {@code HOME}.
     * @return What it printed and how it exited.
     * @throws IOException If it cannot be started.
     * @throws InterruptedException If the test is interrupted.
     */
    static Run run(final String script, final Path dir, final Map<String, String> env)
            throws IOException, InterruptedException {
        return run(script, dir, env, LIMIT);
    }

    /**
     * Writes an executable stand-in for a command.
     *
     * @param bin The directory put first on the script's {@code PATH}.
     * @param name The command's name.
     * @param body Its bash script, after the shebang line.
     * @throws IOException If it cannot be written.
     */
    static void stub(final Path bin, final String name, final String body) throws IOException {
        Files.createDirectories(bin);
        final Path file = bin.resolve(name);
        Files.writeString(file, "#!/bin/bash\n" + body);
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rwx------"));
    }

    /**
     * Returns a {@code PATH} that finds the stand-ins first.
     *
     * @param bin The directory holding them.
     * @return The value for the script's {@code PATH}.
     */
    static String pathWith(final Path bin) {
        return bin + ":" + System.getenv().getOrDefault("PATH", "/usr/bin:/bin");
    }
}
