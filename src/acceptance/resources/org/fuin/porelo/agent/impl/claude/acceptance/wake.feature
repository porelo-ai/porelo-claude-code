@credential
Feature: An agent at rest is woken by a message for it

    Porelo hands a task's session one line, by the wake_command its agent declares, when a message for it arrives
    and the declared at_rest matches the screen; nothing is typed into the console. These scenarios leave tasks running while they wait for the agent, so they
    are in a file of their own that runs after every other: a wake that fails, and skips its clean-up, takes
    no other scenario down with it. Without PORELO_E2E_OPENROUTER_API_KEY and PORELO_E2E_MODEL every scenario
    here is skipped.

    Background:
        Given the suite runs as an unprivileged user
        And the environment variable "PORELO_E2E_OPENROUTER_API_KEY" is set
        And the environment variable "PORELO_E2E_MODEL" is set

    @slow
    Scenario: an agent at rest is woken by a message for it, and answers it
        # Porelo hands the session its one wake line when a message for the task arrives and the agent's
        # declared at_rest matches its screen. The message does not hold its answer, so what
        # shows is the agent's own, not the message read back.
        Given a vault of this scenario's own, unlocked with the passphrase "scenario-vault-passphrase"
        And the vault holds the value of "PORELO_E2E_OPENROUTER_API_KEY" as "openrouter" of kind "api-key"
        # The wake comes from the daemon's passes, which a leased machine's account does not run by itself.
        And a daemon of this scenario's own
        And a project called "wake" of class "guarded" with a file in it
        And a terminal on the machine
        When I run "porelo task start wake --project wake --repository wake --agent claude --provider openrouter --model ${PORELO_E2E_MODEL} --clearance deny"
        Then the "claude" agent in task "wake" of "wake" reaches work without being asked anything
        When I type "Reply with the single word PONG."
        And I press Enter
        # The model's answer, not the typed line, which has the word in it too. A notice Claude Code draws at start can
        # take the Enter, leaving the line in its input box (the line under a rule, after the prompt sign); a person
        # presses Enter again, and so does a try that finds it there.
        Then within 120 seconds this script exits zero:
            """
            screen=$(podman exec --user root "$(porelo task status wake --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])')" tmux -S /run/porelo-tmux/tmux capture-pane -p -t porelo 2>&1)
            printf '%s\n' "$screen" | grep -v 'single word PONG' | grep -qw PONG && exit 0
            if printf '%s\n' "$screen" | grep -A1 '^──' | grep '^❯' | grep -qF 'single word PONG'; then
              podman exec --user root "$(porelo task status wake --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])')" tmux -S /run/porelo-tmux/tmux send-keys -t porelo Enter; echo 'the line still stood in the input box: Enter again'
            fi
            printf 'screen, last lines:\n'; printf '%s\n' "$screen" | grep -v '^ *$' | tail -12
            exit 1
            """
        # An answer is on the screen a moment before its turn ends. At rest is what claude.yaml's at_rest reads, so
        # the message below comes to an agent at rest, not to one still finishing its turn.
        Then within 60 seconds this script exits zero:
            """
            screen=$(podman exec --user root "$(porelo task status wake --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])')" tmux -S /run/porelo-tmux/tmux capture-pane -p -t porelo)
            printf '%s\n' "$screen" | grep -qF 'bypass permissions on' || exit 1
            ! printf '%s\n' "$screen" | grep -qE 'esc to interrupt|esc to cancel'
            """
        # What a person has half written stands in the input while the message comes.
        When I type "half a request, never sent"
        When a script runs "echo 'Which city is the capital of France? Reply with its name only.' | porelo talk tell wake"
        Then it exits zero
        # That it was woken shows in the answer: the screen names no line, only its hook's feedback.
        # A note from the person is answered in the agent's own output, never with a message, as its card says: the
        # answer is read from the task's screen, where one sent only as a message to the person never shows. The kit
        # stops the wait at once when the agent loops.
        Then within 360 seconds this script exits zero:
            """
            container=$(porelo task status wake --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])') || { echo "task status wake --json names no container"; exit 1; }
            screen=$(podman exec --user root "$container" tmux -S /run/porelo-tmux/tmux capture-pane -p -S - -t porelo) || { echo "the task's screen could not be read"; exit 1; }
            printf '%s\n' "$screen" | grep -qF 'Paris' && exit 0
            printf 'screen, last lines:\n'; printf '%s\n' "$screen" | grep -v '^ *$' | tail -15
            exit 1
            """
        # The half-written request still stands in the input, once and unsent: a line typed into the console would
        # have joined it and sent both.
        Then within 30 seconds this script exits zero:
            """
            container=$(porelo task status wake --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])') || { echo "task status wake --json names no container"; exit 1; }
            screen=$(podman exec --user root "$container" tmux -S /run/porelo-tmux/tmux capture-pane -p -S - -t porelo) || { echo "the task's screen could not be read"; exit 1; }
            [ "$(printf '%s\n' "$screen" | grep -cF 'half a request, never sent')" -eq 1 ] &&
              [ "$(printf '%s\n' "$screen" | grep -v '^ *$' | grep -F -B 1 -A 1 'half a request, never sent' | grep -cF '────')" -eq 2 ] && exit 0
            printf 'screen, last lines:\n'; printf '%s\n' "$screen" | grep -v '^ *$' | tail -25
            exit 1
            """
        When a script runs "porelo task remove wake --force"
        And a script runs "porelo project remove wake --force"
        Then it exits zero

    @slow
    Scenario: a message that arrives while the agent works wakes it once it is at rest
        # The case a single look at the screen misses: told while it works, the agent is announced the message when
        # its turn has ended, not never.
        Given a vault of this scenario's own, unlocked with the passphrase "scenario-vault-passphrase"
        And the vault holds the value of "PORELO_E2E_OPENROUTER_API_KEY" as "openrouter" of kind "api-key"
        # The wake comes from the daemon's passes, which a leased machine's account does not run by itself.
        And a daemon of this scenario's own
        # Claude Code tells the model to run this very until-loop in the background, and a model once did. With
        # background tasks off there is no background to send it to: no run_in_background, no Monitor, no block on a
        # foreground sleep. The scenario's choice, set in this project's image alone; claude.yaml stays as it is.
        And a project called "busy" of class "guarded" whose project file also says:
            """
              run: |
                ENV CLAUDE_CODE_DISABLE_BACKGROUND_TASKS=1
            """
        And a terminal on the machine
        When I run "porelo task start busy --project busy --repository busy --agent claude --provider openrouter --model ${PORELO_E2E_MODEL} --clearance deny"
        Then the "claude" agent in task "busy" of "busy" reaches work without being asked anything
        # A wait that ends when the scenario says, so the message below comes while the tool still runs, however slow
        # the steps before it. A loop on a check: measured on 2.1.311, Claude Code refuses a long foreground sleep and
        # names this very form instead. In the foreground, since a wait in the background ends the turn at once, as
        # GLM 5.3 Flash once chose. The path is on the input box's first line, so the try below finds it there.
        When I type "Run 'until [ -e /tmp/porelo-busy-done ]; do sleep 2; done' in the foreground with your shell tool, then reply with the single word DONE."
        And I press Enter
        # Working, seen rather than assumed: its loop runs in the task, and its tool shows it running in the foreground,
        # so the message below comes while it works. The loop alone is not work: one in the background leaves the agent
        # at rest, and the try says so rather than reaching the message. A line still standing in the input box gets
        # Enter again, as above. A try that sees neither says what it saw.
        Then within 120 seconds this script exits zero:
            """
            top=$(podman top "$(porelo task status busy --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])')" args 2>&1)
            screen=$(podman exec --user root "$(porelo task status busy --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])')" tmux -S /run/porelo-tmux/tmux capture-pane -p -t porelo 2>&1)
            if printf '%s\n' "$top" | grep -qF '/tmp/porelo-busy-done'; then
              printf '%s\n' "$screen" | grep -qF 'Bash(until [ -e /tmp/porelo-busy-done ]' && printf '%s\n' "$screen" | grep -qF 'Running…' \
                && printf '%s\n' "$screen" | grep -qE 'esc to interrupt|esc to cancel' && exit 0
              if printf '%s\n' "$screen" | grep -qF 'bypass permissions on' && ! printf '%s\n' "$screen" | grep -qE 'esc to interrupt|esc to cancel'; then
                echo 'the loop runs, but in the background: the agent is at rest'
              fi
            fi
            if printf '%s\n' "$screen" | grep -A1 '^──' | grep '^❯' | grep -qF "porelo-busy-done"; then
              podman exec --user root "$(porelo task status busy --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])')" tmux -S /run/porelo-tmux/tmux send-keys -t porelo Enter; echo 'the line still stood in the input box: Enter again'
            fi
            printf 'podman top:\n%s\nscreen, last lines:\n' "$top"; printf '%s\n' "$screen" | grep -v '^ *$' | tail -12
            exit 1
            """
        When a script runs "echo 'Which city is the capital of France? Reply with its name only.' | porelo talk tell busy"
        Then it exits zero
        # Still at work once the message is in, seen rather than assumed: a turn that had ended before it would make
        # this the wake at rest the scenario above proves. Its loop in the foreground, so a loop sent to the background
        # does not pass for work, and the message not yet announced, since the agent is not at rest.
        Then within 5 seconds this script exits zero:
            """
            top=$(podman top "$(porelo task status busy --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])')" args 2>&1)
            screen=$(podman exec --user root "$(porelo task status busy --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])')" tmux -S /run/porelo-tmux/tmux capture-pane -p -t porelo 2>&1)
            printf '%s\n' "$top" | grep -qF '/tmp/porelo-busy-done' && printf '%s\n' "$screen" | grep -qF 'Running…' \
              && printf '%s\n' "$screen" | grep -qE 'esc to interrupt|esc to cancel' \
              && ! printf '%s\n' "$screen" | grep -qF 'Stop hook feedback' && exit 0
            printf 'podman top:\n%s\nscreen, last lines:\n' "$top"; printf '%s\n' "$screen" | grep -v '^ *$' | tail -12
            exit 1
            """
        # Its wait ends now, so its turn does, and the message is announced to an agent at rest.
        When a script runs "podman exec \"$(porelo task status busy --json | python3 -c 'import json, sys; print(json.load(sys.stdin)[\"container\"])')\" touch /tmp/porelo-busy-done"
        Then it exits zero
        # A note from the person is answered in the agent's own output, never with a message, as its card says: the
        # answer is read from the task's screen, where one sent only as a message to the person never shows. The kit
        # stops the wait at once when the agent loops.
        Then within 360 seconds this script exits zero:
            """
            container=$(porelo task status busy --json | python3 -c 'import json, sys; print(json.load(sys.stdin)["container"])') || { echo "task status busy --json names no container"; exit 1; }
            screen=$(podman exec --user root "$container" tmux -S /run/porelo-tmux/tmux capture-pane -p -S - -t porelo) || { echo "the task's screen could not be read"; exit 1; }
            printf '%s\n' "$screen" | grep -qF 'Paris' && exit 0
            printf 'screen, last lines:\n'; printf '%s\n' "$screen" | grep -v '^ *$' | tail -15
            exit 1
            """
        When a script runs "porelo task remove busy --force"
        And a script runs "porelo project remove busy --force"
        Then it exits zero
