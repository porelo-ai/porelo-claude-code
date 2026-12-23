# Claude Code for Porelo in detail

## The sign-in

- **`porelo vault login claude` runs Claude Code's own login** in a throwaway container on this machine.
- **Porelo renews a `vault login` sign-in when it nears its end**, so a task never holds it and a night off needs no
  new sign-in.
- **A subscription sign-in and an API key are not interchangeable.** The vault records which one it holds.
- **`porelo vault import claude` copies the sign-in Claude Code already holds** as Anthropic's record, `oauth`
  or `api-key`, a sign-in with its end. Porelo never renews an import: the copy shares its refresh token with
  Claude Code's own session, which a renewal would end, so the record keeps neither that token nor the renewal
  client. Import again, or sign in with `porelo vault login claude`, once it ends.

## What the task holds

- **Not your credential.** The container gets a token that works for this task only.
- **Porelo's broker swaps the real credential in** on the way to Anthropic.

## What the task reaches

| Host | Why |
|---|---|
| `api.anthropic.com`, or OpenRouter with `--provider openrouter` | the provider |
| `platform.claude.com`, `claude.ai`, `statsig.anthropic.com` | Claude Code needs them to start |
| `raw.githubusercontent.com` | only where the project grants it, by `git-hosting` or by name; the CLI asks for it and does not need it, and a grant opens it to the agent too |

- **Refused on purpose:** a Datadog log intake and the CLI's own downloads. Claude Code works without them.
- **Nothing else resolves.**

`porelo agents --verbose` shows all of it for the installed version.

## What the agent describes

`adapter describe`, in `/usr/libexec/porelo/adapters/claude/`, answers what Porelo asks of every adapter: the
service `agent` on the contract Agent 8.1, the functions it serves and the kinds of credential it takes, `oauth` and
`api-key`. Porelo calls no function the describe leaves out, and refuses an agent describing another major of the
contract.

## The task's usage

Porelo's broker sees every request the task sends its provider and every answer, and counts what each answer
reports, with the model and the tools called. It reads no provider's format itself. The adapter declares which
requests generate, and reads each answer with `read-usage`, from what the broker saw, never from Claude Code's own
output. Claude Code speaks Messages, to Anthropic and through OpenRouter alike, whose answers report input,
cache reads and writes, and output, with no reasoning count.
`porelo task status <task>` shows the sums.

## The broker's log

`vault.log` in `/run/user/<uid>/porelo/<container>/` logs every request of the task. A `401 from the
provider` means the request reached Anthropic, which refused the credential. Every message and what to do
about it: [when it does not work](using.md#when-it-does-not-work).

Why it works the way it does:
[the decisions](https://github.com/porelo-ai/porelo-claude-code/blob/main/doc/decisions.md).
