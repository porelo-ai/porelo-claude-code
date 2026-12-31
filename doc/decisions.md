# Decisions

Settled reasoning that outlives the change that produced it. A decision is written here when
somebody would otherwise ask "why is it like this?" and find only code. When one was taken is in
`git log`.

Accepted risks live here too. An accepted risk is not a forgotten one: it says what the exposure
is, why it is not being removed, and what would change the answer.

Ordered by what each covers: the task container first, then the pinned CLI, then how the
repository is built.

| What | Decided |
|---|---|
| **The task container** | |
| [A task gets its credential in a variable and no credential file](#a-task-gets-its-credential-in-a-variable-and-no-credential-file) | the CLI reads the variable and ignores the file, for both kinds |
| [Why this agent needs container setup at all](#why-this-agent-needs-container-setup-at-all) | it calls the vendor before a session, and a fresh container has never logged in |
| [What was actually proven about brokering this agent](#what-was-actually-proven-about-brokering-this-agent) | a URL, with either credential kind, against what |
| [`api.anthropic.com` stays reachable, and a log intake is refused](#apianthropiccom-stays-reachable-and-a-log-intake-is-refused) | the CLI connects there on its own and works without it; the task's token is all a deny would keep in |
| [The API-key dialog is answered, because the key is the task's own](#the-api-key-dialog-is-answered-because-the-key-is-the-tasks-own) | the key shown is a phantom token, and the recommended answer refuses it |
| [Reaching work is checked by what the screen shows, not by the dialogs known](#reaching-work-is-checked-by-what-the-screen-shows-not-by-the-dialogs-known) | a declared marker, waited for attended; proven to fail against the dialog put back |
| [Waiting for a person is read from the question's own last line](#waiting-for-a-person-is-read-from-the-questions-own-last-line) | the line only a question draws, in the last lines of the screen |
| [A wake line is handed over, never typed](#a-wake-line-is-handed-over-never-typed) | a background hook takes it; a person's half-written request stays in the input |
| [A task that comes back continues its conversation](#a-task-that-comes-back-continues-its-conversation) | the session id read from Claude Code's own record, unattended or attached |
| [The diff panel waits for the person](#the-diff-panel-waits-for-the-person) | an undocumented key closes it, `/diff` opens it, and the update job starts each new version to see both |
| [The agent keeps no memory of its own in a task](#the-agent-keeps-no-memory-of-its-own-in-a-task) | what holds across tasks is the repository's reviewed `AGENTS.md` |
| [The MCP servers of a task are named in the agent's own file](#the-mcp-servers-of-a-task-are-named-in-the-agents-own-file) | under the project in `.claude.json`, where a repository's `.mcp.json` does not replace them |
| [Accepted risk: the CLI's rm check is waived in a task](#accepted-risk-the-clis-rm-check-is-waived-in-a-task) | a task never stops on it; the container, not the check, is the boundary |
| [A WSL host's registry is answered as holding no policy](#a-wsl-hosts-registry-is-answered-as-holding-no-policy) | a root-owned stand-in for `reg.exe` answers the two policy queries and refuses the rest, so the waiver holds on WSL |
| **On the host** | |
| [What the adapter finds of Claude Code on the host](#what-the-adapter-finds-of-claude-code-on-the-host) | files only, never a value; "cannot say" where the shell or a project could change the answer |
| **The pinned CLI** | |
| [The CLI does not update itself in a task](#the-cli-does-not-update-itself-in-a-task) | the pinned version is the one that runs |
| [A model the CLI does not know keeps its own window](#a-model-the-cli-does-not-know-keeps-its-own-window) | the provider says when the context is full, not a window the CLI assumes |
| [A request is tried four times at most](#a-request-is-tried-four-times-at-most) | a refused key ends a start within seconds, a brief overload is still ridden out |
| [Accepted risk: the release binary and its digest share one trust root](#accepted-risk-the-release-binary-and-its-digest-share-one-trust-root) | nothing independent to verify the download against, and why that stays |
| **The build** | |
| [The release tooling is Porelo's, configured from the pom](#the-release-tooling-is-porelos-configured-from-the-pom) | data beside the pin, never a copy of code |
| [A release is built from releases only](#a-release-is-built-from-releases-only) | on a tag no snapshot repository, Central's, the forge's or the upstream one, and a tag on a Porelo snapshot refused by the step itself |
| [Accepted risk: a forge's snapshot can lose to the upstream's](#accepted-risk-a-forges-snapshot-can-lose-to-the-upstreams) | the newer timestamp wins for one version; nothing here builds against a snapshot it publishes |
| [Actions run from a commit, and Dependabot moves them](#actions-run-from-a-commit-and-dependabot-moves-them) | every `uses:` by commit, GraalVM by Porelo's pin, checked by `check-actions` |
| [What an update takes, and when](#what-an-update-takes-and-when) | three days old and still the newest, verified on rented machines before the pull request |
| [An acceptance leg rides out Central's rate limit](#an-acceptance-leg-rides-out-centrals-rate-limit) | the suite comes from the build job's cache, a leg asks nothing anew, and a 429 is retried eight times |
| [NullAway comes from `porelo-parent`](#nullaway-comes-from-porelo-parent) | one compiler configuration for every repository; `.mvn/jvm.config` stays here |
| [No check requires a changelog entry](#no-check-requires-a-changelog-entry) | requiring one belongs to Porelo's changelog check, on logchange |
| [Accepted risk: a task's subagent bound is the agent's own](#accepted-risk-a-tasks-subagent-bound-is-the-agents-own) | the CLI holds it, and its shell can start another copy; a hard bound is Porelo's |

## Why this agent needs container setup at all

Two measured facts are the reason `ClaudeContainerSetup` exists rather than the agent simply being
installed and started.

- **It contacts the vendor directly before an interactive session**, ignoring the endpoint it was
  given. So that host has to be reachable even when every model request goes through the broker,
  which is why `claude.yaml` lists `platform.claude.com`, `claude.ai` and `statsig.anthropic.com`
  in `allowed_domains` rather than relying on the provider's host alone.
- **A fresh container has never been logged in**, so the first-run wizard must be answered for it
  or the session stops waiting for input nobody will type. That is what `ClaudeFirstRun` writes,
  with the answer to the question 2.1.292 added, whether to make auto mode the default: it is marked
  seen, so the task stays in bypass mode, which the container is what makes safe.
  The file is readable by others unless it approves an API key, which puts part of the key in it.

## What was actually proven about brokering this agent

Written down because "verified" without the shape of the verification is a claim rather than a
record.

It honors a base URL with **either** credential kind - an API key or a subscription token - **including
a token minted for the task** rather than the real credential. So `claude.yaml` declares a URL and sets
`ANTHROPIC_BASE_URL` to the task's own broker on the host; without it the CLI falls back to its
compiled-in endpoint. Measured on 2.1.352 through the broker to OpenRouter, in a task that cannot resolve
`api.anthropic.com`: the model answered at a terminal with the token in either variable, and unattended.

The CLI takes a unix socket too. The URL is used, since it serves every agent alike and needs nothing
mounted into the task.

At each start the CLI sends one `HEAD /api/hello` to the base URL, without the token. The broker refuses it
with a 401, and the session works all the same.

## `api.anthropic.com` stays reachable, and a log intake is refused

**`api.anthropic.com` is reachable from the container on purpose.** The CLI asks for that host on its own,
whatever the base URL says; its model requests go to the base URL. It does not need the host: measured on
2.1.352 at a terminal, a session starts and reaches its prompt where the name does not resolve, and where it
resolves and nothing listens.

Denying it would still gain nothing. What a deny would keep inside is the task's token, which is random,
ends with the task and is worth nothing to Anthropic. The real credential never enters the container.

`platform.claude.com` stays reachable because the CLI needs it: it is contacted before an interactive
session starts, and the CLI quits without it. Its token endpoint is reachable from a task, so what keeps a
renewal out of the task is that the task holds no refresh token; `subscription.feature` signs in a
subscription against a stand-in endpoint, searches the task for every token, and sees only the host renew.

**A Datadog log intake is refused, not left out.** Measured on 2.1.236, the CLI resolves
`http-intake.logs.us5.datadoghq.com` during a normal run and works without it. It is declared under
`refused` so a test can tell a policy from a mistake, and a person can see what is blocked.

## A task gets its credential in a variable and no credential file

**The token reaches Claude Code in the variable the definition names for its kind** -
`ANTHROPIC_API_KEY` or `CLAUDE_CODE_OAUTH_TOKEN` - and the container gets no `.credentials.json`.
Measured on 2.1.267 at a terminal, a fresh task per run: with the variable removed, a
`.credentials.json` holding the same token gave no API key and no auth token at all, for both kinds;
with the file removed and the variable set, the task authenticated. The OAuth shape is read only once
it carries the `scopes` a real login writes. So the file would be a second copy of the token that nothing
reads, and a claim of a subscription nobody checks.

An unknown credential kind is still refused when the task is set up, rather than passed on in the
default variable where it would fail looking like a wrong key. A person logging in inside a container
gets the file from the login itself.

## The API-key dialog is answered, because the key is the task's own

Started with a key in `ANTHROPIC_API_KEY`, Claude Code asks whether to use *"a custom API key"* and
recommends **No**. Answering it is not a billing decision: the key shown is the **phantom token
Porelo minted for this task**, not a payment credential. The billing decision is made elsewhere -
when the real credential goes into the vault and a provider is chosen.

**The recommended answer is the harmful one.** Taking *No* refuses the only credential the task
has, in a dialog that describes it as suspicious. Unattended there is nobody to answer at all.

**How it is answered, measured on Claude Code 2.1.267:** the last 20 characters of the key under
`customApiKeyResponses.approved` in `.claude.json` remove the dialog completely. `ClaudeFirstRun`
writes the approval only for an `api-key` task, the one kind the dialog is about - an OAuth token
travels in `CLAUDE_CODE_OAUTH_TOKEN`, which the CLI does not ask about. Measured a fresh task per
run at a real terminal: with the approval the CLI reaches its prompt; without it, it opens at the
dialog, recommending No. The file then holds part of the key, so it is written owner-only. **A
headless run never shows the dialog either way** - with and without the approval it answers and
exits - so only an attended start tells the two apart.

**What would change the answer:** the environment carrying a real payment credential instead of a
task-scoped token. Then this would be a billing decision again, and it would be asked.

## The diff panel waits for the person

**Measured on Claude Code 2.1.352**, 160 columns wide in its fullscreen screen: the panel with the changes opens
by itself at the right side after the agent's first edit, and takes the width from the conversation. At 130 columns
it stays closed.

**How it is kept closed:** `ClaudeFirstRun` writes `"diffSidebarOpen": false` into `.claude.json`. `/diff` then opens
the panel at the first call and closes it at the next.

- **The person's choice wins.** Claude Code takes the key over at its first start into a file of its own under
  `.claude/plugins/store/`, which the adapter never writes, and keeps there what the person chooses with `/diff`.
  Measured in a task that was stopped and resumed: a panel the person had opened comes back with the next edit, a
  closed one stays closed.
- **Not the plugin switched off** (`cc-plugin-diff@builtin` under `enabledPlugins`): `/diff` then opens the panel only
  when typed a second time.
- **Not the fullscreen screen switched off** (`tui`): that changes the whole terminal, not the panel.

**The key is not documented**, so a release may drop its effect and keep its name. `DiffPanelCheck` therefore starts
the program at a terminal, against a stand-in for the API that has it write one file: without the key the panel must
open, with the adapter's files it must not. The first is the control; where it fails, the check proves nothing and
says so. It runs in a job of its own in the update workflow, since it starts a downloaded program on the runner: that
job holds neither the update app's token nor any provider's key, and the program runs there as a user of no rights.

**What would change it:** a documented setting for the panel.

## The agent keeps no memory of its own in a task

What holds across tasks reaches the agent only through the repository's `AGENTS.md`, changed by a
commit that is reviewed like any other. A memory the agent writes for itself would reach a later run
unseen.

**Measured on Claude Code 2.1.292** in a task: as shipped before, `/memory` shows *"Auto-memory
true"*. With `CLAUDE_CODE_DISABLE_AUTO_MEMORY=1` in the `env` of the container's `settings.json` it
shows *"false"*, and Enter on that menu entry leaves it false and the file unchanged. Claude Code
2.1.326 shows the same switch as *"off"*.

- **Not `autoMemoryEnabled: false`**, which turns it off too, but is the setting the `/memory` menu
  writes, so the agent could switch it back on.
- **Nothing in a task's home reaches the next task today:** a file left in one task's `/home/agent`
  was gone in the next, `.claude/projects` in the home with it. So the switch matters within a task stopped and
  started again, and for whatever a later change keeps or mounts.

## The MCP servers of a task are named in the agent's own file

Porelo hands the adapter the MCP servers a task may use, each with a name, the gateway's address and the task's own
token for it. The adapter writes them into `.claude.json` in the agent's home, under
`projects.<workspace>.mcpServers`, each with the address and the token as an `Authorization` header. The address is
the same for all; the token alone says which server is meant. The server's real key never reaches the task. A file
that names a server is readable by the agent alone, and a task without servers gets exactly the files it got
before.

That place, since the file is written anyway and an entry there is not replaced by the repository.

Measured on the pinned 2.1.352 with two servers at one address: it sent each server its own token, read both tool
lists and called a tool of each.

**A repository's own entry with the same name:** Porelo's entry wins over the repository's `.mcp.json`; the address
named there got no request.

**What would change it:** a release that reads its servers from another place, or ranks the two entries otherwise.

## Accepted risk: the CLI's rm check is waived in a task

A task's Claude Code never stops to ask a person whether to run a command: unattended there is nobody to ask, and a
task waiting at a question is a task that does nothing. Bypass mode does not skip one check: an `rm` whose target
can expand to `/`, `/*` or a top-level directory when a variable is empty, such as `rm -rf $DEST/$slug` in a loop.

**Measured on Claude Code 2.1.311**, attended and headless, with the settings the adapter writes: the check asked
within seconds attended and denied at once headless. A `PreToolUse` hook answering `allow` was called and did not
reach past it. `CLAUDE_CODE_EVEN_MORE_DANGEROUSLY_SKIP_PERMISSIONS=1` waived it from the process environment, with
the adapter's deny rules in place, and changed nothing in the settings' `env`. So the task image sets it with an
`ENV` line, and the settings keep no `PermissionRequest` hook, which the binary says makes the variable have no
effect.

- **The exposure:** an `rm` whose variable is empty removes what the agent may write under `/`: the workspace, its
  home, and its own mailbox. Nothing else of the host is mounted where the agent may write.
- **Why it stays:** the check reads only the text of an `rm` and is no boundary; the container and its egress are,
  and the workspace is a clone whose work leaves only through the gate. A person at a terminal outside a task keeps
  the check, since nothing sets the variable there.
- **What would change the answer:** a task that mounts a host path writable beyond its own mailbox, or a CLI whose
  variable waives more than this check.
- **What still asks:** the CLI's own question when its permission check fails to finish ("its safety checks did not
  run"); no setting waives it, and it was not seen in a task.

## A WSL host's registry is answered as holding no policy

Under WSL the CLI keeps the rm waiver off unless both of its managed-settings queries are answered:
`/mnt/c/Windows/System32/reg.exe query HKLM\SOFTWARE\Policies\ClaudeCode /v Settings` and the same for `HKCU`.
A query counts as answered on exit 0, whose output is the policy, or on exit 1 with "unable to find the specified
registry key or value". It takes itself to be under WSL from `WSL_DISTRO_NAME` or from `/proc/version`, which a
container shares with a WSL2 kernel. A task has no `/mnt/c`, so on a WSL host it warned that the waiver "has no
effect while the Windows registry cannot be read" and its rm check stopped the task again.

**Measured on Claude Code 2.1.311** in the binary: the path is fixed, each query has a 5 s limit, and no setting or
variable turns the queries off. Its other `reg.exe` calls run only on Windows itself, by a `C:\Windows` path.

**What the image does:** a root-owned script at that path, its directories root's at 0755, answers exactly the two
queries as Windows answers where no policy is set (that line on stderr, exit 1) and refuses every other call with
exit 2. A later CLI that asks more is told nothing false, and its warning comes back. The update job stops a
release whose binary no longer names the path, the keys, the answer it takes, `WSL_DISTRO_NAME` or the warning;
a key counts as named written out in full or, as from 2.1.332 on, assembled from a variable holding `ClaudeCode`.

- **What it gives up:** a Windows administrator's `HKLM` or `HKCU\SOFTWARE\Policies\ClaudeCode` on a WSL host is
  not enforced in a task. It never was: a task cannot read the host's registry, and before this the CLI only kept
  the waiver off, it did not apply the policy. Now the CLI is told positively that no policy is set, where before it
  refused the waiver because it could not tell.
- **Not done, and why:** a fake `/proc/version` would lie about the kernel to every tool in the task; passing
  `/mnt/c` and WSL interop into the task would let it start Windows programs as the person on the host.
- **What else sees it:** a tool in the task that takes a `/mnt/c/Windows` folder for WSL is misled on every host.
  Nothing the image ships does so.
- **The agent and the stand-in:** the agent cannot change the script or its directories, nor make
  `/mnt/c/Program Files`, where the CLI looks for managed settings under WSL. It can still start its own CLI with
  any environment it likes and so change what that process is told; that reaches only the agent's own process,
  since the container is a task's boundary, as for the waiver itself.

## The CLI does not update itself in a task

**Measured on Claude Code 2.1.267**, in a home laid out like the container's: within 90 seconds of
starting, the CLI asks `downloads.claude.ai/claude-code-releases/latest`, downloads a newer version
into `.local/share/claude/versions/` in the home and shows *"Update installed · Restart to update"*. The next
start would run a version nobody pinned and whose digest nobody compared.

**How it is stopped:** `DISABLE_UPDATES=1` in the `env` of the container's `settings.json`. With it,
the same run downloads nothing, and `claude update` answers *"Updates are disabled by your
administrator"*.

- **Not `DISABLE_AUTOUPDATER`**, which stops only the background update. The agent has a shell and
  could run `claude update` itself.
- **Not `autoUpdates: false`**, which the CLI writes into `.claude.json` itself and then ignores for a
  native install, because it also sets `autoUpdatesProtectedForNative`.
- **In `settings.json` rather than the container's environment**, because that file is this
  repository's and the environment is Porelo's. Measured to work from there.

**Behind it, the network:** `downloads.claude.ai` is in `refused_domains`, so inside a task it
answers NXDOMAIN - although `claude.ai` above it is allowed - while `claude.ai` and
`platform.claude.com` still resolve and the CLI starts. Measured in a task; without the entry the name
resolved. It is a second line and a weak one: a name that shares an address with an allowed host keeps
that address reachable, and nothing finer than a host can be refused, since the traffic is TLS and not
terminated.

**Behind both, the owner:** the binary is root's, in `/usr/local/share/claude/versions/`, and `claude` on
the task's path is root's link to it. An update the agent forces anyway can only write into its own home, and the
next start still runs the pinned file.

**What would change it:** nothing in the CLI's behavior. A new version comes through the weekly
update job, which verifies it on both distributions before anything is published.


## A model the CLI does not know keeps its own window

**Measured on Claude Code 2.1.267** with `z-ai/glm-5.3-flash` over OpenRouter, in a task: at every
start the CLI says the model *"isn't described by this version's model catalog"*, and that until it is
mapped *"auto-compact keeps this session within 200k tokens (the context window it assumes)"*. That
holds for every model outside the CLI's catalog, which other vendors' models over OpenRouter are.

**How it is answered:** `CLAUDE_CODE_DISABLE_UNKNOWN_MODEL_WINDOW_ENFORCEMENT=1` in the `env` of the
container's `settings.json`. With it the notice is gone, the model answers, and the CLI compacts when
the provider reports the context full, as it did before 2.1.267. By the CLI's own check it applies
only to a model outside its catalog. Measured to work from `settings.json`.

- **Not `CLAUDE_CODE_MAX_CONTEXT_TOKENS`**, which also silences the notice but needs each model's real
  window. The adapter does not know it; the provider does.
- **Not a `modelPicker` row with `behavesAs`**, which silences it by giving the model the prompt profile,
  capabilities and effort defaults of a model the CLI knows. That claims for an arbitrary model what
  nobody measured.
- **Not `[1m]` on the model name**, which asserts a 1M window for whatever model is named.

## A request is tried four times at most

**Measured on Claude Code 2.1.337** in print mode against OpenRouter's Anthropic endpoint with a key
it does not know: the CLI retries the 401 ten times, its pauses growing from 0.6 to 38.7 seconds, and
ends after 187 seconds with *"Failed to authenticate. API Error: 401 User not found."*. With no retries
it ends after 1 second with the same result. A person whose key is refused waited minutes to learn it.

**How it is answered:** `CLAUDE_CODE_MAX_RETRIES=3` in the `env` of the container's `settings.json`.
A refused key then ends a task's start in seconds.

**What it costs:** the count holds for every request of the task, not only a refused one; the CLI
offers no setting that retries some answers and not others. A provider still overloaded after three
retries ends the task with its error instead of a late answer, and the person starts it again.

## Reaching work is checked by what the screen shows, not by the dialogs known

**The acceptance run fails when anything comes before Claude Code's prompt**, known or not. The
definition declares the text the CLI shows once at work - `bypass permissions on`, the footer at the
prompt - and the kit's step waits for it attended, typing nothing; a second scenario requires an
unattended run to end within its bound. Measured on a test VM: both pass, and with the API-key
approval taken out of the build the attended step waits its 300 s and fails with the dialog on the
screen it reports. So a release that adds a question fails the run the day it arrives, which "the
known dialogs are absent" would not.

## Accepted risk: the release binary and its digest share one trust root

This package installs Claude Code from `downloads.claude.ai`, pinned to a version and checked
against a SHA-256 recorded in `agent/claude.yaml`. The digest that pin is compared with comes from
`manifest.json` on **the same service**.

That protects against a corrupted or partial download, a mismatched pin and an accidental version
drift. It does **not** prove authenticity: anybody who can change both objects - a compromised CDN,
release account, publication path or TLS termination - passes every check this repository makes.

**Why it is accepted rather than fixed:** the vendor publishes no signature, attestation or
independent digest source that we could verify against. A check we cannot perform cannot be
written. The alternative - refusing to ship the agent at all - removes a product rather than a
risk.

**What would change it:** a signed release, a provenance attestation, or a digest published
through a channel with a different operator.

**What reduces it:** the version is pinned rather than floating, so an unreviewed release cannot
arrive on its own; the digest is checked before installation in the image layer; and the update job
opens a pull request rather than publishing by itself.

## Waiting for a person is read from the question's own last line

Porelo tells a person the agent is waiting for them from `session.waiting` in the agent's YAML: literal
lines on the attached screen that only a question draws. Measured on 2.1.345 at a terminal, a
question Claude Code puts ends with `↑/↓ to navigate · enter to select · esc to cancel`; its first-run consents ended with `Enter to confirm · Esc to cancel` on 2.1.267 and are not measured since. The rule is `esc to cancel` in the last 5 lines. At work its last lines say `esc to interrupt`, never "cancel", and the waiting rule's matching ignores case, so it cannot be the shorter `esc to`. `at_rest`, which decides when Porelo may wake it, is matched with case, so its `lacks` holds the hint as the pinned release writes it.

**Proven three ways.** `WaitingDeclarationTest` reads the declaration against the measured screens, and
fails without it. By hand on the VM, Porelo read the agent as not waiting at rest and as waiting once it
asked. `waiting.feature` drives it to a question at the version it pins and asks Porelo, never the
screen - so a release that words its questions differently fails the build instead of going quiet. The scenario types the prompt, then presses Enter as a separate step. A line feed is a new line in its prompt, and text with its carriage return in one write reads as a paste, whose carriage return does not submit either - so `I enter` alone never asks anything here.

**Unattended there is nothing to declare**: a run that wanted to ask ends, and Porelo says what it said
last rather than that it waits.

**What would change the answer:** a release that draws its questions differently, which the scenario is
there to catch.

## A wake line is handed over, never typed

Porelo wakes an agent at rest with one fixed line. Typed into the console, that line joined whatever a person had
half written there, and its Enter sent both. So the definition names `session.wake_command`, which Porelo runs in the
container as the agent's user, and nothing is typed.

**For Claude Code a background hook takes it.** The settings start `porelo-wake-listen` with `asyncRewake` when a session
starts, a prompt is submitted and a turn ends. It waits for the line and ends with exit code 2, which gives the line to
the model as a system reminder. Measured on 2.1.352 at a terminal: at rest a turn begins at once; at work the line is
read within or after the turn; an open question stays open and the line comes after its answer; a two-line draft stays
as it was. The screen shows `Stop hook feedback`, not the line itself.

The command lays the line down in a directory only the agent's user can read and waits until it is taken. After 5
seconds it takes the line back and fails, so Porelo tries again later: a line is not lost, and one left behind does not
arrive a second time.

**Why three events:** the hook that took a line has ended, and `Stop` starts the next one. A turn ended with Esc runs no
`Stop`: with the session's start and `Stop` alone none waited afterwards, with `UserPromptSubmit` too the line was
taken. A lock keeps it to one waiting hook. Only a session a person sees has one (`CLAUDE_CODE_ENTRYPOINT` is `cli`), so
an unattended run neither waits for a line nor takes it.

**Rejected: the CLI's own message socket** (`crossSessionInbound`). It marks the line as sent by another Claude session,
and the model, asked with a real key, declined to read the mailbox for that reason.

## A task that comes back continues its conversation

Porelo records the session a task's agent ran and passes it back with `--resume` when the task starts
again. Where the id is, `claude.yaml` declares under `session.session_id`. Measured on 2.1.267: an
unattended run's first record, `{"type":"system","subtype":"init"}`, carries `session_id`, and the same id
names the session file of any run, `.claude/projects/-workspace/<id>.jsonl` in the home - the working directory with
`/` as `-`, and Porelo's is always `/workspace`. So one id serves an unattended and an attached task alike.

**Proven at the version it pins.** `SessionIdDeclarationTest` reads the declaration against the measured
records and file names. `session.feature` drives it through Porelo on a VM: a word to remember in one run,
the task started again, Porelo reporting that it continues the session, and the word given back although
the second prompt never names it.
The attached half is proven the same way: a message, the task stopped and started
again, and the earlier message back on its screen.

## What the adapter finds of Claude Code on the host

The adapter says what it finds by reading files only: it runs no helper, reads no environment, and only names and
kinds go out, never a value. Where it cannot tell it says "cannot say", never "not signed in", because the person's
shell and a project's own settings are out of its sight. Each route is taken in the order Claude Code takes it, so the
table below is what the code is held to.

Measured on 2.1.311 with `claude auth status --json`, in an empty home with made-up values, and read in its binary
where noted. That command reports `apiProvider` and `authMethod`, but not a base URL.

| In the files or the environment | Claude Code says |
|---|---|
| nothing; a `.credentials.json` with neither block, or broken | not signed in |
| `claudeAiOauth` with a token and `user:inference` | signed in, subscription; also when `expiresAt` has passed |
| `claudeAiOauth` with no or an empty token, without that scope, or with no `scopes` | not signed in |
| `apiKey` alone in `.credentials.json` | not signed in |
| `primaryApiKey` in `.claude.json`; beside a subscription | signed in, API key; the subscription wins |
| `oauthAccount` alone in `.claude.json` | not signed in |
| `ANTHROPIC_API_KEY` in the shell or in `settings.json`'s `env`; beside a subscription | signed in, API key; the key wins |
| `ANTHROPIC_AUTH_TOKEN` or `CLAUDE_CODE_OAUTH_TOKEN`, either place | signed in, `oauth_token` |
| `apiKeyHelper` in `settings.json`; beside a subscription | signed in, `api_key_helper`, command not run; the helper wins |
| a provider switch in the shell or in `settings.json`'s `env` | that provider, `third_party`; wins over a subscription |
| the switch as `0`, `false`, `no`, `off`, `2`, `x` or empty | no switch |
| `CLAUDE_CODE_USE_GATEWAY=1`, or `ANTHROPIC_BEDROCK_BASE_URL` alone | no switch |
| `settings.json` broken, or `env` not an object | ignored |
| `ANTHROPIC_BASE_URL`, either place | `firstParty`, yet the requests go there: one reached a listener named in `settings.json` |
| `settings.local.json` in the config directory | ignored |
| `.claude/settings.json` in the working directory | applied |
| `CLAUDE_CONFIG_DIR` | moves `.credentials.json`, `settings.json` and `.claude.json` inside it; `.claude` and `.claude.json` in the home are then ignored. Set to `.claude` in the home it reads `.claude.json` inside as well |

Not run here: the Keychain (the binary reads it with `security find-generic-password -w`; a fallback file is used only
when the Keychain refuses the write); managed settings, which need root to write; a profile in `.config/anthropic` in the home,
which the login without a key writes and which ranks below a working subscription.

Declined, so the answer stands:

- **A directory named `.claude` elsewhere** counts as the default, so its account file is read beside it, and
  `CLAUDE_CONFIG_DIR=<home>/.claude` reads inside where this looks beside it. Only the environment tells them apart, and
  the adapter reads none; Porelo passes the definition's directory.
- **`importable: true` while a file that may redirect could not be read:** the adapter can still read the route,
  which is all the field says, and `provider` stays open beside a "cannot say". Of what it can read, Porelo's import
  takes a key and refuses a subscription.
- **A login in the Keychain outranks a Console key this reports first:** the Keychain is never read, a "cannot say" stands
  beside it, and no package is built for macOS today.
- **A file that is not UTF-8 is "cannot say"**, not broken: Claude Code's answer to one was not measured, and "cannot say"
  claims nothing.
- **`isRegularFile` in the extractor reads an unsearchable directory as absent**, as it did before; `Find` says "cannot
  say" there, so no import is offered on a wrong premise.

## The release tooling is Porelo's, configured from the pom

The release tooling is the shared `porelo-release`, not tools copied into each agent repository:
copies drift apart.

**What differs between agents is data**, and it lives in `pom.xml` as `porelo.release.*`, beside
`agent.cli.version`: the label, the source definition, where upstream is read, the channel, where
the digest is read. The pin lives there and every command reads it there. The alternative, flags on
each call, would put the same five facts on every workflow line - twice in `update.yml` - and the
second copy is the one that goes stale.

**At package time the tool is a plugin dependency of the exec plugin**, put on the classpath with
`includePluginDependencies`, not a dependency of the project: a project dependency would land in the
bill of materials and on the native image's classpath. The workflows resolve it through
`-Pci-tools`, beside `porelo-machines`.

**Measured against the tools it replaces, on the same inputs:** the component `add-fetched-cli`
records is identical; `compare-bills` stops with exit 1 on a new component and on a changed
license; `upstream-version` answers `rollback` for a channel pointer
older than the pin; `check-pin` fails on a digest changed by one character.

**What would change it:** a second agent-specific fact that is not a property of the pin - then it
belongs in the tool as a named strategy, as the three upstream kinds are.


## A release is built from releases only

Between releases everything is built on snapshots: `porelo.version`, the parent, and with the parent the release
tooling. A tag's build takes none of them.

- **No snapshot repository on a tag.** The snapshot repositories are three profiles in `settings.xml`: `standard`
  (Central's snapshots, under the id `central.sonatype.snapshots`, asked only for `org.fuin.porelo`) wherever the
  filter's switch in `.mvn/maven.config` and its file in `.mvn/rrf/` are, on a forge too, `forge` where
  `MAVEN_SNAPSHOTS_URL` does, and `upstream` where `MAVEN_UPSTREAM_SNAPSHOTS_URL` names where the snapshots a forge's
  registry does not hold come from. On a forge Sonatype is so asked beside its registry: on the local Forgejo a newer
  snapshot of `main` on Sonatype can shadow one the forge published from a branch, and a forge that cannot reach
  Sonatype waits on it; on GitHub the forge's repository is Sonatype itself and unfiltered. Accepted with the filter,
  by the coordinator on 2026-11-12. A profile's activation takes one property only, so `build.yml` sets `MAVEN_ARGS`
  to `-P!standard,!forge,!upstream` on a tag and to `-U` elsewhere; a tag's run on GitHub proves that list. Measured: with it, a build from an empty local repository cannot resolve the
  snapshot parent, with `MAVEN_SNAPSHOTS_URL` set and without, and with both variables set; without it, it does in
  each case.
- **Nothing asked for again on a tag.** `-U` is in no command; `MAVEN_ARGS` carries it where it belongs, also into
  the `pinned-jdk` action.
- **A tag on a snapshot is refused.** "Which channel" refuses a `porelo.version` that names a snapshot, in the build
  job and in the release job; a tag's run on GitHub proves the refusal. `check-releases` then refuses any
  snapshot left in the effective pom.
- **Secrets only where a tool needs them.** The channel is decided in a step that holds no secret, and the tooling
  is resolved in steps that hold only the token that reads the forge's snapshots, as every step that calls Maven
  does. The other steps that hold one run only what needs it: the acceptance legs and their clean-up the cloud's key
  and the provider's, publishing the repository's token.

## Accepted risk: a forge's snapshot can lose to the upstream's

A forge's own registry holds only what its organization publishes, so the `upstream` profile reads every other Porelo
snapshot from the repository `MAVEN_UPSTREAM_SNAPSHOTS_URL` names, anonymously: its id has no `<server>`, so the
forge's token goes to the forge's registry alone, which porelo-release's `check-upstream-snapshots` holds.

**The exposure:** for one snapshot version, Maven reads the metadata of every repository and takes the newest
timestamp. Where the forge and the upstream repository both hold the same snapshot version, the upstream one can win,
and a build is made against what the central forge published instead of what the organization's own forge did.

**Why it stays:** this repository builds against no snapshot it publishes itself, and the snapshots it takes from
upstream are published by the central forge's builds of the same repositories.

**What would change it:** a forge that publishes a Porelo snapshot this repository builds against, under a version
the central forge also publishes. Then the upstream profile names only what the forge does not hold, or the forge
mirrors upstream itself.

## Actions run from a commit, and Dependabot moves them

Every `uses:` names a full commit with its release beside it, `@<commit> # vX.Y.Z`. A tag is a name its
owner may point anywhere, and these jobs hold the publishing token, the machine credentials and a
token that merges pull requests. GitHub's own actions are held to the same rule: the argument does not
depend on who publishes the action.

**Dependabot keeps the pins current**, in every repository. A
pin nobody moves rots, and a stale action with a known flaw is not safer than the current tag. Each
release arrives as a pull request with the new commit and its version, and nothing merges it
automatically: the review is what the pin buys.

**`porelo-release check-actions` fails the build on a step that names a tag, a branch, a bare hash or a
line of releases like `# v7`**, and says how to pin it, so a new workflow cannot bring a tag back. It is
Porelo's one check for this rule, run in the build job, and this repository keeps no second test for it.
A step of this repository and an image by digest pass. Measured against this repository's workflows,
with a tag, a `# v7`, a `setup-graalvm` at a commit and a Dependabot without `/.github/actions/*` each
put in: every one refused.

**Dependabot watches the local actions too, and waits three days.** `dependabot.yml` lists
`/.github/actions/*` beside `/`, because the pinned-JDK action pins its cache, and a Dependabot that
watches only the workflows never moves that pin. A release is taken after three days, as every other
pin here, and the week's moves come as one grouped pull request. `check-actions` fails when the local
actions are not watched.

**`mvnw` checks the Maven it downloads**: `distributionSha256Sum` in `.mvn/wrapper/maven-wrapper.properties`,
for 3.9.15 the digest Apache's own SHA-512 confirms. A wrong one stops the wrapper before Maven runs.

**Nothing else in these workflows is fetched by a name**: `curl` reads and writes this product's own
Artifactory through `artifactory.sh`, and reads plainly the Debian index a release is checked against
before it is published - and, in the update job, the Claude Code binary the pin names, checked against the pinned
SHA-256 before it is read. The setup actions download their tools themselves:

- **Publishing downloads no client.** `.github/scripts/artifactory.sh`, the agent adapters' copy of porelo's,
  speaks to Artifactory's REST interface with `curl`; the token reaches each call as its config on standard
  input, so neither `set -x` nor a process listing shows it and nothing is left on the runner's disk. The JFrog CLI
  and its setup action are gone. Each attempt is bounded by `--connect-timeout` and `--max-time`; no answer, an
  answer cut off midway, a 5xx, a 408 or a 429 is tried again by the pinned rule's pauses, or after the
  `Retry-After` Artifactory names, and any other refusal ends the step at once. A 404 is a refusal too, except
  where a read of an index takes it as "not there yet". A refusal prints Artifactory's status, the message of its error
  body and its `Retry-After` beside the step's own words, never the token. An upload cut off midway is finished
  by running it again, since each is a PUT to a fixed path.
- **GraalVM is the one Porelo pins, checked against its digest.** `setup-graalvm` with `'25'` resolves
  the newest 25.x at run time and checks nothing for community builds - and that JDK compiles the
  native binary this repository publishes. So every job uses `./.github/actions/pinned-jdk`: the
  runner's own Java 25 runs `porelo-machines jdk --github` once, which installs the GraalVM
  `porelo-machines` pins (`machines.graalvm.*`, moved by Porelo's Machines workflow under the same
  three-day rule), checks its digest before unpacking, and sets `JAVA_HOME`. The build and the
  acceptance machines use the same pin, by construction. `check-actions` refuses `setup-graalvm` and
  `setup-java` even at a pinned commit, because the commit fixes the action, not the JDK it fetches.
  Measured on a VM as a stand-in runner - an empty home, Temurin 25 in place of
  the runner's Java, Porelo's artifacts at `0bce03a`: GraalVM 25.0.2 installed and checked, and this
  repository's native build and packages made with it.

## What an update takes, and when

Porelo's release tool applies these rules, and its `upstream-version` refuses to run without a minimum age, which this pom sets to three days;
`UpdateRulesTest` fails when it sets another age or none.

**A release is taken once it is three days old, and still the newest**: `porelo.release.min-age` is
`3d`. A release withdrawn or patched within days never becomes a pull request, and the people who
install on the first day get the days to report what breaks. A younger release is not skipped for the
one before it: the job waits and says until when. A release whose date cannot be read is never old
enough.

**A pin move bumps the package's patch version**, `0.4.1-SNAPSHOT` to `0.4.2-SNAPSHOT`, so a package
version names what it installs and `apt` sees an upgrade.

**The verifying tier makes a real model call**, with its key in the workflow's secrets - intended, not
temporary. Published metadata proves the download is intact; only a real request proves the new
version still starts without a question, reads its credential variable, routes through the broker and
gets an answer.

**The CI machines are not kept current here.** GraalVM and the pre-pulled base images are Porelo's
machine tooling, under the same rule, once for every repository.

**What would change the answer:** a release that cannot wait three days. Dispatching the job with the
version named takes it at once - that is the way round the rule, not a change to it.

## An acceptance leg rides out Central's rate limit

**A leg failed on HTTP 429 from Maven Central** while its Cucumber half, run by Maven on the runner,
fetched the suite's dependencies. Three things answer it:

- **The build job resolves the suite** (`-Pacceptance`, Failsafe loaded, no test run) before it saves
  the Maven cache that both legs restore, so each artifact is fetched once per run, not once per leg.
- **A leg runs Maven without `-U`.** The build job of the same run asked for everything anew; a leg
  asking again would send the metadata of every version range the suite's dependencies declare, such
  as the range in a BouncyCastle pom, to Central once more.
- **A 429 is retried eight times**, `aether.connector.http.retryHandler.count=8` in `.mvn/jvm.config`.
  Measured on Maven 3.9.15 (resolver 1.9.27) against a stand-in repository answering 429: by default the
  resolver retries a 429 three times, waiting 5, 10 and 15 seconds, and fails on the fourth; a
  `Retry-After` of one second was waited instead; with the count at 8, read from `.mvn/jvm.config`,
  five 429s in a row passed after waits of 5 to 25 seconds. Computed from that 5-second step, eight
  retries wait up to 180 seconds for one request, and an artifact and its checksum are two requests.

**What it costs:** the count holds for every Maven call of the repository, local and CI, not only a
leg's. A request Central refuses for longer than three minutes still fails the build, now after a wait
instead of at once. How a long `Retry-After` is bounded was not measured.

## NullAway comes from `porelo-parent`

The compiler configuration that runs NullAway - Error Prone with only NullAway, `OnlyNullMarked`, the
two processor paths - is `porelo-parent`'s, managed for every Porelo repository, so this pom declares no
compiler plugin. Only the `default-compile` execution runs it: tests pass `null` on purpose, and Error
Prone never sees them.

What stays here is `.mvn/jvm.config`: Error Prone runs inside javac in Maven's own JVM, and from JDK 16
on that JVM refuses it the compiler's internals - measured on JDK 25, an `IllegalAccessError` on
`com.sun.tools.javac.api` before a single file is checked.

## No check requires a changelog entry

The changelog is written by hand in the same commit as the change; nothing enforces it. Porelo is
moving to logchange - one YAML file per change, and a generated `CHANGELOG.md` - and a check for a
hand-kept file would have to be rebuilt the moment that reaches this repository. Requiring an entry
is Porelo's changelog check, proposed to logchange upstream first, and keeps three rules: a waiver answers for its
own commit only, documentation is not exempt, and a range that cannot be compared fails.

**What would change it:** Porelo's changelog check landing, or logchange being adopted here.

## A finished run's last message

An unattended run of 2.1.311 ends in a `result` record whose `result` is the run's last reply
alone, read in a run recorded in a Porelo task on 2026-11-12: before it stood a reasoning, an
earlier reply, a tool call and its output, and none of them is in it. The definition declares that
record by `type: result`, `subtype: success` and `terminal_reason: completed`, and its field
`result`.

A run the API refuses ends in a `result` of subtype `success` too, its `result` the error ("Invalid
API key · Fix external API key"), marked `is_error: true` and `terminal_reason: api_error`
(measured with 2.1.322 on 2026-11-12; the pinned 2.1.311's refusal was not recorded). Porelo matches
a record's fields on text values only, so the boolean `is_error` cannot be declared; the text
`terminal_reason` tells the two apart, and a refused run answers nothing. A finished run ending
for another reason answers nothing too, which errs on the side of no answer.

Each recorded run held one result record. Should a stream ever hold several, the last one that
matches answers.

**What would change it:** a release whose finished run ends with another `terminal_reason`, or
Porelo matching a record's non-text values, after which `is_error: false` says it more directly.

## Accepted risk: a task's subagent bound is the agent's own

A task's number of subagents is held by Claude Code's own settings, which `ClaudeSettings` writes: `Agent`,
`Workflow` and `Skill` denied at 0, `Workflow` and `Skill` denied above it, with
`CLAUDE_CODE_MAX_CONCURRENT_SUBAGENTS` as the count and `CLAUDE_CODE_MAX_SUBAGENT_SPAWN_DEPTH` at 1.

**The exposure:** the agent has a shell and can start another copy of the CLI. The count and the depth rest on two
undocumented variables, named only in the binary's own error texts. `CLAUDE_CODE_MAX_SUBAGENTS_PER_SESSION` did not
hold when measured, so no count per session is declared. The acceptance suite sees a denial stop holding on a pin bump.
Nothing in it covers the count and the depth.

**Why it stays:** the container, not the CLI, is the boundary of a task, and a bound the agent cannot leave is Porelo's own to set, outside this repository.

**What would change it:** a documented setting that counts subagents, which a scenario then holds, or a bound Porelo
enforces from outside the agent.
