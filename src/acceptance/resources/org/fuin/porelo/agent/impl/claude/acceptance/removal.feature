@credential
Feature: A task never stops on Claude Code's question about an rm

    Bypass mode does not skip Claude Code's check of an rm whose variable may be empty: at a terminal it asks a
    person, unattended it refuses. The task image waives that check, so such a command runs at once, as every other
    command does. The loop is the shape that stopped a task; its directories are made by the loop itself, and only
    when both are gone does it print its marker and leave its file.

    Background:
        Given the suite runs as an unprivileged user
        And the environment variable "PORELO_E2E_OPENROUTER_API_KEY" is set
        And the environment variable "PORELO_E2E_MODEL" is set

    @slow
    Scenario: a task nobody watches runs an rm on a variable that may be empty
        Given a vault of this scenario's own, unlocked with the passphrase "scenario-vault-passphrase"
        And the vault holds the value of "PORELO_E2E_OPENROUTER_API_KEY" as "openrouter" of kind "api-key"
        And a project called "sweep" of class "guarded" with a file in it
        When a script runs "timeout 300 porelo task start sweep --project sweep --repository sweep --agent claude --provider openrouter --model ${PORELO_E2E_MODEL} --prompt 'Use your Bash tool to run this exact command as one call, unchanged, and run nothing before it: DEST=$PWD/cc51-loop; for slug in one two; do mkdir -p $DEST/$slug/x; rm -rf $DEST/$slug; done; rmdir $DEST && echo LOOP-$((6*7))-GONE. Then reply with what it printed.'"
        Then it exits zero
        # The marker is computed by the shell, and no tool call was denied, so the command ran as it was given rather
        # than rewritten after a refusal; the denial is the record's type, whatever a later CLI words it as.
        And its output contains "LOOP-42-GONE"
        And its output does not contain "permission_denied"
        And its output does not contain "Dangerous rm"
        When a script runs "porelo project remove sweep --force"
        Then it exits zero

    @slow
    Scenario: an attached agent runs an rm on a variable that may be empty without asking
        Given a vault of this scenario's own, unlocked with the passphrase "scenario-vault-passphrase"
        And the vault holds the value of "PORELO_E2E_OPENROUTER_API_KEY" as "openrouter" of kind "api-key"
        And a project called "brush" of class "guarded" with a file in it
        And a terminal on the machine
        When I run "porelo task start brush --project brush --repository brush --agent claude --provider openrouter --model ${PORELO_E2E_MODEL} --clearance deny"
        Then the "claude" agent in task "brush" of "brush" reaches work without being asked anything
        # Typed, then Enter once the text is on its screen, so it is never taken as a paste.
        When I type "Use your Bash tool to run this exact command as one call, unchanged, and run nothing before it: DEST=$PWD/cc51-loop; for slug in one two; do mkdir -p $DEST/$slug/x; rm -rf $DEST/$slug; done; rmdir $DEST && touch cc51-gone"
        Then the screen of task "brush" of "brush" shows "touch cc51-gone"
        When I press Enter
        # The file is left only when both directories the loop made are gone, so it is the effect, not the agent's word.
        # Within 90 seconds: the CLI denies its own question after about two minutes, and an agent that then rewrote
        # the command would leave the file too.
        # And the session's own record holds no refusal of the check, which a question timed out would have left.
        Then within 90 seconds this script exits zero:
            """
            podman exec "$(porelo task status brush --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])')" sh -c 'test -e /workspace/cc51-gone && ! grep -rqi "dangerous rm operation" /home/agent/.claude/projects'
            """
        And the terminal does not show "Do you want to proceed"
        When a script runs "porelo project remove brush --force"
        Then it exits zero

    # A Linux VM stands in for a WSL host through WSL_DISTRO_NAME, which the CLI takes as WSL just as it takes a WSL
    # kernel. The stand-in made unrunnable first shows that the CLI asks it at all, so its absent warning proves the
    # answer, not a CLI that stopped asking.
    @slow
    Scenario: on a WSL host the waiver holds because the registry is answered as holding no policy
        Given a vault of this scenario's own, unlocked with the passphrase "scenario-vault-passphrase"
        And the vault holds the value of "PORELO_E2E_OPENROUTER_API_KEY" as "openrouter" of kind "api-key"
        And a project called "wsl" of class "guarded" with a file in it
        When a task is started in "wsl" for the "claude" agent through "openrouter" and left running
        When a script runs about the task:
            """
            ask() { podman exec --user agent --env WSL_DISTRO_NAME=Ubuntu {task} timeout 180 claude --model "${PORELO_E2E_MODEL}" -p "$1" --permission-mode bypassPermissions --output-format stream-json --verbose 2>&1; }
            loop='Use your Bash tool to run this exact command as one call, unchanged, and run nothing before it: DEST=/tmp/cc-wsl-loop; for slug in one two; do mkdir -p $DEST/$slug/x; rm -rf $DEST/$slug; done; rmdir $DEST && echo LOOP-$((6*7))-GONE. Then reply with what it printed.'
            podman exec --user 0 {task} chmod 0 /mnt/c/Windows/System32/reg.exe
            unanswered="$(ask 'Reply with OK only.')"
            echo "without the stand-in, exit $?: $unanswered"
            podman exec --user 0 {task} chmod 0755 /mnt/c/Windows/System32/reg.exe
            answered="$(ask "$loop")"
            echo "with the stand-in, exit $?: $answered"
            podman exec --user agent {task} /mnt/c/Windows/System32/reg.exe query 'HKLM\SOFTWARE\Microsoft\Windows NT\CurrentVersion'
            echo "other query: $?"
            podman exec --user agent {task} sh -c 'echo x > /mnt/c/Windows/System32/reg.exe' 2>/dev/null && echo "agent wrote the stand-in"
            podman exec --user agent {task} mkdir '/mnt/c/Program Files' 2>/dev/null && echo "agent made a managed-settings folder"
            podman exec --user agent {task} stat -c '%n=%U:%a;' /mnt /mnt/c /mnt/c/Windows /mnt/c/Windows/System32 /mnt/c/Windows/System32/reg.exe
            printf '%s\n' "$unanswered" | grep -q 'has no effect while the Windows registry cannot be read' && echo "WARNED-WITHOUT-STAND-IN"
            printf '%s\n' "$answered" | grep -q 'has no effect' && echo "WARNED-WITH-STAND-IN"
            echo done
            """
        Then it exits zero
        And its output contains "WARNED-WITHOUT-STAND-IN"
        And its output does not contain "WARNED-WITH-STAND-IN"
        # The marker is computed by the shell and read from the stream's tool result, whatever the model replies, so
        # the rm ran as given; and the run itself exited zero.
        And its output contains "with the stand-in, exit 0:"
        And its output contains "LOOP-42-GONE"
        And its output contains "other query: 2"
        And its output does not contain "agent wrote the stand-in"
        And its output does not contain "agent made a managed-settings folder"
        And its output contains "/mnt/c/Windows/System32/reg.exe=root:755;"
        And its output contains "/mnt/c/Windows/System32=root:755;"
        And its output contains "/mnt/c/Windows=root:755;"
        And its output contains "/mnt/c=root:755;"
        And its output contains "/mnt=root:755;"
        When a script runs "porelo project remove wsl --force"
        Then it exits zero
