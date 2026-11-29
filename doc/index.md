# Claude Code for Porelo

Runs [Claude Code](https://github.com/anthropics/claude-code) inside [Porelo](https://github.com/porelo-ai/porelo).

- **A hardened container per task**, reaching only what it needs.
- **Your credential stays on the machine**; the task never holds it.
- **Its work waits for your review.**

Sign in once with your Claude subscription, then give Claude Code a repository to work on:

```
porelo vault login claude
porelo project default add <address>
porelo task start <name> -p default -r <repository> --agent claude
```

## Install

Set Porelo's package repository up once, as Porelo's
[getting started](https://github.com/porelo-ai/porelo/blob/main/doc/getting-started.md) describes,
then:

```
sudo apt install porelo-agent-claude      # or: sudo dnf install porelo-agent-claude
```

Setting a machine up from Porelo's interface offers it too. `porelo agents` lists it at once; nothing
has to be registered.

## How it works

- **The package is the adapter only:** the CLI itself is fetched into the task's image at a pinned
  version and checked against its digest.
- **The task never holds your credential:** it gets a token that works for this task only, and
  Porelo's broker swaps the real credential in on the way to Anthropic.
- **The task reaches only what Claude Code needs:** the provider and the hosts Claude Code needs to
  start; nothing else resolves.

- Using it: [sign in, start a task and more](using.md).
- In detail: [how it works inside](details.md).
- Why it works the way it does: [the decisions](https://github.com/porelo-ai/porelo-claude-code/blob/main/doc/decisions.md).
