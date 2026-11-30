package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests for how a script is run by the tests that run one. */
class ScriptRunsTest {

    @Test
    void aScriptThatHangsIsStoppedAtItsLimit(@TempDir final Path dir) {

        // A script that never ends would otherwise hang the whole suite, not fail one test.
        final long start = System.nanoTime();
        assertThatThrownBy(
                        () -> ScriptRuns.run("sleep 20\n", dir, Map.of(), Duration.ofMillis(100)))
                .as("a script that sleeps past its limit")
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("did not end within");
        assertThat(Duration.ofNanos(System.nanoTime() - start))
                .as("how long the hanging script was waited for")
                .isLessThan(Duration.ofMillis(500));
    }
}
