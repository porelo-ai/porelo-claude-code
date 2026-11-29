# Using Claude Code

## Sign in with your Claude subscription

You want Claude Code to work with your Claude subscription.

1. Run `porelo vault login claude`.
2. Choose the subscription.
3. Open the link it prints in any browser and sign in.
4. Paste the code shown back into the terminal.

You sign in once: Porelo keeps the sign-in on this machine and renews it.

## Sign in with an API key

You have an API key from the Anthropic Console instead.

1. Run `porelo vault put anthropic --type api-key`.
2. Type the key. It is not shown.

`porelo vault list` shows which kind of credential is stored.

## Start a task

You want Claude Code to work on one of your repositories.

```
porelo project default add <address>
porelo task start <name> -p default -r <repository> --agent claude
```

- **The address** is where the repository is cloned from and where its approved work goes.
- **The name after `-r`** is shown by `porelo project default list`.
- **Inside a checkout**, `porelo task start` adds that checkout's repository by itself.
- **No project file is needed.** A project of your own, with a `project.yml`, is for settings beyond that.

## See what a task may reach

You want to know which hosts Claude Code can reach from its task.

```
porelo agents --verbose
```

It lists them for the installed version.

## When it does not work

You want to know why Claude Code gets no answer.

1. Open `vault.log` in `/run/user/<uid>/porelo/<container>/`. It logs every request of the task.
2. Find the message in this table:

| What it says | What to do |
|---|---|
| `401 from the provider` | Anthropic refused the credential: it is wrong, expired, or of the other kind. Store the right one. |
| `the sign-in … was revoked or has expired` | Sign in again with `porelo vault login claude`. |
| `401 token not accepted` | A request came without this task's token. |
| `401 this task's token expired at …` | The task outlived `--token-hours`. Start it with a longer one. |
| `503` | The vault is locked or the entry was removed. Run `porelo vault unlock`. |

In detail: [how the sign-in is kept and what a task reaches](details.md).
