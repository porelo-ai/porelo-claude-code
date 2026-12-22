# porelo-claude-code

<img src="doc/images/crazy-chicken.svg" width="350" alt="Crazy chicken - just hatched">

> **Crazy chicken - just hatched.** Interfaces, formats and even the purpose may change any day. Use it only to try ideas, never to build on.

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

Its documentation: **<https://porelo-ai.github.io/claude/>**.

## Install

Once Porelo's package repository is set up, as Porelo's
[getting started](https://github.com/porelo-ai/porelo/blob/main/doc/getting-started.md) describes:

```
sudo apt install porelo-agent-claude      # or: sudo dnf install porelo-agent-claude
```

## How it works

It is an adapter, not Porelo: it describes the agent and shapes in Java only what the agent cannot
express as data, and it depends on Porelo's published agent API, agent support, agent wire, wire and contracts
artifacts alone, never on Porelo's implementation; a test fails the build when its classes use any other Porelo package.

Using it: [doc/using.md](doc/using.md). In detail: [doc/details.md](doc/details.md).

## More

- [build.md](build.md) - building the package, and moving the pinned Claude Code version.
- [CONTRIBUTING.md](CONTRIBUTING.md) - how to change it, and [SECURITY.md](SECURITY.md) - how to report a vulnerability.
- [doc/decisions.md](doc/decisions.md) - why it works the way it does.

## Licence

GNU General Public License v3.0 or later. See [LICENSE](LICENSE).
