@credential
Feature: A Claude subscription is not taken over from Claude Code, a Console key is

    A copy of the subscription sign-in Claude Code holds shares its refresh token with Claude Code's own session, so it
    could not be renewed and would end by itself. Porelo refuses it and names its own sign-in. The API key a Console
    sign-in ends in is copied into the vault, as a record at the Anthropic instance. Stand-in values only; no real
    provider is reached with them.

    Background:
        Given the suite runs as an unprivileged user

    @slow
    Scenario: a subscription is not taken over, and a task never holds one stored by a sign-in
        # A copy would end after some hours in the middle of work, and a token inside a task could be spent or stolen
        # there.
        Given a vault of this scenario's own, unlocked with the passphrase "scenario-vault-passphrase"
        And a project called "imported" of class "guarded" with a file in it
        When a script runs:
            """
            dir="$PORELO_VAULT.claude-import"
            mkdir -p "$dir"
            cat > "$dir/.credentials.json" <<'JSON'
            {"claudeAiOauth": {"accessToken": "stand-in-access-token", "refreshToken": "stand-in-refresh-token",
             "expiresAt": 4102444800000, "scopes": ["user:inference"]}}
            JSON
            before=$(porelo credentials list --json) || exit 1
            code=0; said=$(porelo vault import claude --config-dir "$dir" --provider anthropic 2>&1) || code=$?
            # Joined to one line, so a fold in the refusal does not matter.
            echo "import exit $code: $(printf %s "$said" | tr -s '[:space:]' ' ')"
            after=$(porelo credentials list --json) || exit 1
            [ "$after" = "$before" ] && echo "the import stored nothing" || echo "the import stored a record"
            """
        Then its output has a line matching "import exit [1-9][0-9]*: .*"
        And its output contains "the import stored nothing"
        And its output contains "cannot be renewed"
        And its output contains "porelo vault login claude"
        And its output does not contain "--force"
        And its output does not contain "stand-in-access-token"
        And its output does not contain "stand-in-refresh-token"
        And its output does not contain "platform.claude.com"
        And its output does not contain "9d1c250a-e61b-44d9-88ed-5944d1962f5e"
        # Nothing listens at the token URL, so no renewal can reach Anthropic with a stand-in.
        When a script runs:
            """
            dir="$PORELO_VAULT.claude-import"
            porelo vault login claude --credentials-from "$dir" --token-url http://127.0.0.1:9/token; echo "login exit $?"
            rm -r "$dir"
            porelo credentials list --json | python3 -c 'import json, sys; text = sys.stdin.read(); print(text); [print("record", e["name"], e["type"], e.get("for", {}).get("adapter", "-")) for e in json.loads(text)]'
            """
        Then its output contains "login exit 0"
        And its output has a line matching "record anthropic-oauth oauth anthropic"
        And its output does not contain "stand-in-access-token"
        And its output does not contain "stand-in-refresh-token"
        When a task is started in "imported" for the "claude" agent through "anthropic" and left running
        # The stand-in is refused upstream; what counts is that the broker lent the record and the task never saw it.
        And the task's container runs:
            """
            timeout 120 /usr/local/bin/claude -p "Reply with exactly the word PORELOLIVE and nothing else." >/dev/null 2>&1
            env | grep -q -e 'stand-in-access-token' -e 'stand-in-refresh-token'; environment=$?
            grep -rq -e 'stand-in-access-token' -e 'stand-in-refresh-token' "$HOME"; home=$?
            case "$environment $home" in "1 1") echo "no stand-in in the task" ;; 0*|*0) echo "a stand-in is in the task" ;; *) echo "the task could not be searched: environment $environment, home $home" ;; esac
            """
        Then its output contains "no stand-in in the task"
        And the task's broker saw a request
        When a script runs "porelo project remove imported --force"
        Then it exits zero

    Scenario: a Console key is imported as an API key record
        Given a vault of this scenario's own, unlocked with the passphrase "scenario-vault-passphrase"
        When a script runs:
            """
            dir="$PORELO_VAULT.claude-console/.claude"
            mkdir -p "$dir"
            printf '{"primaryApiKey": "stand-in-console-key"}' > "$PORELO_VAULT.claude-console/.claude.json"
            porelo vault import claude --config-dir "$dir" --provider anthropic; echo "exit $?"
            rm -r "$PORELO_VAULT.claude-console"
            porelo credentials list --json | python3 -c 'import json, sys; text = sys.stdin.read(); print(text); [print("record", e["name"], e["type"], e.get("for", {}).get("adapter", "-")) for e in json.loads(text)]'
            """
        Then its output contains "exit 0"
        And its output has a line matching "record anthropic-api-key api-key anthropic"
        And its output does not contain "stand-in-console-key"
