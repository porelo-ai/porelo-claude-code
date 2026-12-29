package org.fuin.porelo.agent.impl.claude;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How Porelo hands Claude Code one line without typing it: a command that lays the line down, and a
 * background hook that waits for it.
 *
 * <p>Measured on 2.1.352: a hook with {@code asyncRewake} that ends with exit code 2 starts a turn
 * with what it wrote, at rest, after the running turn, or once an open question is answered; the
 * person's input stays as it was. The CLI's own socket is no way: it marks the line as another
 * session's message, and the model then declined to read the mailbox.
 */
final class ClaudeWake {

    /**
     * The script {@code claude.yaml} names as the wake command; the setup writes it without a mode.
     */
    static final String COMMAND = "/home/agent/.claude/porelo-wake-line";

    /** The hook's script. */
    static final String LISTENER = "/home/agent/.claude/porelo-wake-listen";

    /**
     * In seconds, 23 days: Claude Code ends the hook at its timeout, and a session at rest starts
     * no other. Its timer counts milliseconds in 32 bits, so a longer one would not hold.
     */
    private static final int LISTENER_TIMEOUT = 2_000_000;

    private static final String SCRIPT =
            """
            #!/bin/sh
            # Written by Porelo. Hands one line to the running Claude Code: exit 0 once it took it, otherwise the line
            # is taken back, so Porelo can try again later.
            set -eu
            umask 077
            dir=/home/agent/.claude/porelo-wake
            mkdir -p "$dir"
            # A name of its own: of two commands at once, neither replaces nor takes back the other's line.
            line=$dir/line.$$
            printf '%s\\n' "$1" >"$dir/new.$$"
            # Renamed into place, so the reader never sees half a line.
            mv "$dir/new.$$" "$line"
            tries=0
            while [ -e "$line" ]; do
                if [ "$tries" -ge 20 ]; then
                    if rm "$line" 2>/dev/null; then
                        echo "Claude Code did not take the line within 5 seconds" >&2
                        exit 1
                    fi
                    exit 0
                fi
                tries=$((tries + 1))
                sleep 0.25
            done
            """;

    private static final String LISTENER_SCRIPT =
            """
            #!/bin/sh
            # Written by Porelo. A background hook of Claude Code: waits for the line porelo-wake hands over and ends
            # with exit code 2, which gives the line to the model in a turn of its own.
            set -eu
            umask 077
            cat >/dev/null
            # "cli" is a session a person sees; an unattended run must neither wait for a line nor take one.
            [ "${CLAUDE_CODE_ENTRYPOINT:-}" = cli ] || exit 0
            dir=/home/agent/.claude/porelo-wake
            mkdir -p "$dir"
            # Every turn starts this hook; one waits, the others end. The lock goes with the process that holds it.
            exec 9>"$dir/lock"
            flock -n 9 || exit 0
            claude=$PPID
            while kill -0 "$claude" 2>/dev/null; do
                for line in "$dir"/line.*; do
                    [ -e "$dir/taken" ] || [ ! -e "$line" ] || mv "$line" "$dir/taken" 2>/dev/null || true
                done
                # One a hook had taken when it was stopped is given now: its command has already said 0.
                if [ -e "$dir/taken" ]; then
                    cat "$dir/taken" >&2
                    rm -f "$dir/taken"
                    exit 2
                fi
                # Without the lock, which a sleep that outlives this hook would keep.
                sleep 0.25 9>&-
            done
            """;

    private ClaudeWake() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Returns the command's script.
     *
     * @return File content.
     */
    static String script() {
        return SCRIPT;
    }

    /**
     * Returns the hook's script.
     *
     * @return File content.
     */
    static String listener() {
        return LISTENER_SCRIPT;
    }

    /**
     * Returns the settings' hooks that keep one listener waiting.
     *
     * <p>{@code Stop} replaces the one that took a line. {@code UserPromptSubmit} covers a turn
     * that ends without {@code Stop}: measured, after Esc none waited.
     *
     * @return The value of {@code hooks}.
     */
    static Map<String, Object> hooks() {
        final Map<String, Object> handler = new LinkedHashMap<>();
        handler.put("type", "command");
        // In place of the shell that starts it, so its parent is the CLI, whose end it watches for.
        handler.put("command", "exec /bin/sh " + LISTENER);
        handler.put("asyncRewake", Boolean.TRUE);
        handler.put("timeout", Integer.valueOf(LISTENER_TIMEOUT));
        final List<Object> group = List.of(Map.of("hooks", List.of(handler)));
        final Map<String, Object> hooks = new LinkedHashMap<>();
        hooks.put("SessionStart", group);
        hooks.put("UserPromptSubmit", group);
        hooks.put("Stop", group);
        return hooks;
    }
}
