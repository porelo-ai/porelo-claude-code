package org.fuin.porelo.agent.impl.claude;

import java.util.List;

/**
 * The command Porelo's commit-msg hook runs for the trailer naming the model that served a commit.
 *
 * <p>The hook runs {@link #arguments()} in the task as the agent user, in the repository's top
 * folder and with the commit's environment, and appends the message file's path. The command only
 * reads that file: it prints the trailer lines, and the hook writes them with {@code git
 * interpret-trailers --if-exists replace} and removes every {@code Co-Authored-By}. A non-zero exit
 * refuses the commit, and the hook shows what the command wrote to standard error.
 *
 * <p><strong>Only the session knows its model.</strong> Measured on 2.1.311: the setup is told no
 * model, a run may leave it to the CLI's default, {@code attribution.commit} is written literally
 * with nothing filled in, and a {@code SessionStart} hook's input named none in a {@code -p} run.
 * The session's transcript does: every assistant record carries the model that answered, so a
 * {@code /model} change is followed too.
 *
 * <p><strong>A commit without its trailer is refused, not made bare.</strong> The forge's checks
 * would find it only after the push, and a missing attribution there is a commit to rewrite.
 *
 * <p>POSIX {@code sh} with {@code grep} and {@code sed}, since a project's own image may lack
 * {@code python3}, and git is there wherever a commit is made.
 */
final class ClaudeCommitTrailer {

    /** The script, among the agent's own files; the setup writes it without a mode. */
    static final String COMMAND = "/home/agent/.claude/porelo-commit-trailer";

    private static final String SCRIPT =
            """
            #!/bin/sh
            # Prints the trailer naming the model that served the session, for Porelo's commit-msg
            # hook; reads the message file the hook names and never writes it.
            set -eu
            msg=$1
            # What git keeps once it strips comments and the verbose diff, and the hook every
            # Co-Authored-By, whichever it does first: nothing, and git aborts.
            if ! sed '/^# -* >8 -*$/,$d; /^#/d' "$msg" | grep -v -i '^co-authored-by:' |
                grep -q '[^[:space:]]'; then
                exit 0
            fi
            projects=${CLAUDE_CONFIG_DIR:-$HOME/.claude}/projects
            # The model of the record that answered, as 2.1.311 writes it after the content and a
            # later CLI first in the message; never one inside a tool call's input or result.
            model_in() {
                grep -a '"model":"' "$1" |
                    sed -n -e 's/"message":{"model":"\\([^"]*\\)","id":".*/\t\\1/' -e 's/^.*\t//p' \\
                        -e 's/.*}],"model":"\\([^"]*\\)","stop_reason":.*/\\1/p' |
                    grep -v '^<synthetic>$' | tail -n 1
            }
            plain() {
                case $1 in
                '' | *[!A-Za-z0-9._/:@-]*) return 1 ;;
                esac
            }
            model=
            own=
            if [ -n "${CLAUDE_CODE_SESSION_ID:-}" ]; then
                for f in "$projects"/*/"$CLAUDE_CODE_SESSION_ID".jsonl; do
                    if [ -f "$f" ]; then
                        own=$f
                        model=$(model_in "$f") || true
                        break
                    fi
                done
            fi
            if [ -z "$own" ]; then
                for f in $(ls -t "$projects"/*/*.jsonl 2>/dev/null || true); do
                    model=$(model_in "$f") || true
                    if [ -n "$model" ]; then
                        break
                    fi
                done
            fi
            why="no model found in the session's transcript under $projects"
            if [ -n "$model" ] && ! plain "$model"; then
                why="the model the session's transcript names is no plain identifier, so it is not written"
                model=
            fi
            if [ -z "$model" ]; then
                # Kept, by printing nothing, only when every Assisted-by trailer names a tool and a
                # plain model.
                written=$(git interpret-trailers --parse "$msg" | grep '^Assisted-by: ' || true)
                if [ -n "$written" ] && ! printf '%s\\n' "$written" |
                    grep -q -v -E '^Assisted-by: [^,]+, [A-Za-z0-9._/:@-]+$'; then
                    exit 0
                fi
                echo "porelo-commit-trailer: $why; end the message with" \\
                    "'Assisted-by: Claude Code, <model>' yourself" >&2
                exit 1
            fi
            printf 'Assisted-by: Claude Code, %s\\n' "$model"
            """;

    private ClaudeCommitTrailer() {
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
     * Returns the command line Porelo's hook runs, before the message file's path it appends.
     *
     * <p>Through {@code sh}, since a file the setup writes carries no mode.
     *
     * @return Absolute arguments inside the task container.
     */
    static List<String> arguments() {
        return List.of("/bin/sh", COMMAND);
    }
}
