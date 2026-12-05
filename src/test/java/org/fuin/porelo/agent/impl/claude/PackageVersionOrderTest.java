package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Whether apt sorts the versions the packages carry as the packaging promises: a snapshot below its
 * release and each run above the last.
 *
 * <p>porelo-release's {@code check-package-version} holds the built packages to the mapped version,
 * but its own tests compare the mapping's text, not what dpkg makes of it; this stays until they
 * do.
 */
class PackageVersionOrderTest {

    @Test
    void aSnapshotSortsBelowItsReleaseAndAboveTheRunBefore()
            throws IOException, InterruptedException {

        // A snapshot that sorted above its release would keep apt from ever installing the
        // release, and one that sorted below the run before would never be installed.
        assumeTrue(onPath("dpkg"), "dpkg is not installed here, so nothing can sort the versions");
        final String before = packageVersion("0.4.0", "5");
        final String run6 = packageVersion("0.4.1-SNAPSHOT", "6");
        final String run7 = packageVersion("0.4.1-SNAPSHOT", "7");
        final String release = packageVersion("0.4.1", "7");

        assertThat(dpkgSorts(run7, "lt", release))
                .as("dpkg sorts %s below %s", run7, release)
                .isTrue();
        assertThat(dpkgSorts(run6, "lt", run7)).as("dpkg sorts %s below %s", run6, run7).isTrue();
        assertThat(dpkgSorts(before, "lt", run6))
                .as("dpkg sorts %s below %s", before, run6)
                .isTrue();
    }

    /** Whether {@code dpkg --compare-versions} holds the relation between two versions. */
    private static boolean dpkgSorts(final String left, final String relation, final String right)
            throws IOException, InterruptedException {
        final Process process =
                new ProcessBuilder("dpkg", "--compare-versions", left, relation, right)
                        .redirectErrorStream(true)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .start();
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new AssertionError("dpkg --compare-versions did not finish within 30 seconds");
        }
        final int exit = process.exitValue();
        assertThat(exit)
                .as("dpkg --compare-versions %s %s %s: 0 or 1", left, relation, right)
                .isIn(0, 1);
        return exit == 0;
    }

    /** Whether a command is found on the {@code PATH}. */
    private static boolean onPath(final String command) {
        return Stream.of(System.getenv().getOrDefault("PATH", "").split(":"))
                .filter(dir -> !dir.isEmpty())
                .anyMatch(dir -> Files.isExecutable(Path.of(dir, command)));
    }

    /**
     * Maps a project version to the version its packages carry.
     *
     * @param project The project's version, as Maven has it.
     * @param run The build's run number.
     * @return The package version.
     */
    static String packageVersion(final String project, final String run) {
        assertThat(project).as("a project version").isNotBlank();
        return project.endsWith("-SNAPSHOT")
                ? project.replaceFirst("-SNAPSHOT$", "~snapshot." + run)
                : project;
    }
}
