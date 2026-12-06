@credential
Feature: An imported sign-in is kept as the provider's record and never renewed

    Porelo copies what Claude Code keeps after its own login into the vault, as a record at the Anthropic instance.
    The copy shares its refresh token with the sign-in Claude Code still uses, so Porelo keeps neither that token nor
    the renewal client: a rotated refresh token would end the person's session in Claude Code. Stand-in values only;
    no real provider is reached with them.

    Background:
        Given the suite runs as an unprivileged user

    @slow
    Scenario: an imported subscription is kept without what renews it, and a task never holds it
        # A refresh token kept by Porelo would let a task's renewal end the person's own Claude Code session, and a
        # copied token inside a task could be spent or stolen there.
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
            porelo vault import claude --config-dir "$dir" --provider anthropic; echo "exit $?"
            rm -r "$dir"
            porelo credentials list --json | python3 -c 'import json, sys; text = sys.stdin.read(); print(text); [print("record", e["name"], e["type"], e.get("for", {}).get("adapter", "-")) for e in json.loads(text)]'
            """
        Then its output contains "exit 0"
        And its output has a line matching "imported +anthropic \(oauth, [0-9]+ characters\).*"
        And its output contains "is not renewed and ends when its token does"
        And its output has a line matching "record anthropic-oauth oauth anthropic"
        And its output does not contain "stand-in-access-token"
        And its output does not contain "stand-in-refresh-token"
        And its output does not contain "platform.claude.com"
        And its output does not contain "9d1c250a-e61b-44d9-88ed-5944d1962f5e"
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
        And its output has a line matching "imported +anthropic \(api-key, [0-9]+ characters\).*"
        And its output has a line matching "record anthropic-api-key api-key anthropic"
        And its output does not contain "stand-in-console-key"
