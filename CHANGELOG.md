# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

Headings name this package's version; Claude Code's version is what the package installs and
appears as an entry rather than a heading. One sentence per change - `git log` has the detail.

## [Unreleased]

### Added

- `porelo-agent-claude` is published for arm64 too, as a .deb and an .rpm beside the x86-64 ones, and a task there runs the arm64 build of Claude Code at the pinned version and digest.
- A task's Claude Code knows the MCP servers the project grants it: the adapter writes each into its settings with the address of Porelo's gateway and the task's own token, never the server's key.
- The adapter tells Porelo when Claude Code's subscription has reached its usage limit and when it resets, from Anthropic's limit headers; a short rate limit, an overload or any other error tells it nothing.
- The adapter reads its task's usage from the provider's answers Porelo's broker saw, with porelo-agent-wire, and declares which requests generate, so Porelo itself reads no provider's format.
- On a WSL host a task's Claude Code keeps the rm waiver, as on a Linux host: a root-owned stand-in for `reg.exe` answers its two managed-settings queries as holding no policy and refuses everything else, and the update job stops a release that asks the registry otherwise.
- The definition says how Claude Code takes a reasoning effort - `--effort` with low, medium, high, xhigh or max - for a Porelo that offers it at a start; an older Porelo skips it.
- The definition lists the models Claude Code takes - Sonnet, Fable, Opus and Haiku by their aliases, named as Claude Code's `/model` names them - for a Porelo to offer at Start work where the provider lists none for a sign-in; an older Porelo skips it.
- A task's commits end with `Assisted-by: Claude Code, <model>`, the model that served the session, printed by a command Porelo's commit hook runs, while Claude Code's own `Co-Authored-By:` and pull request note are off; a commit whose model cannot be told is refused.
- A task's agent starts no subagent unless the task allows it, and then no more at once than it says, with none of their own. No task has skills or workflows, which start agents past that limit.
- The adapter says what it finds of Claude Code on the host: how it is signed in and to which provider, each finding with its path where it has one (a sign-in in the macOS keychain has none) and never a value.
- Each sign-in the adapter finds in Claude Code's own files says, for a person choosing one to carry to a host, the account its account file names, when its access token expires and when its file last changed, never a value; a sign-in in the settings or the keychain, or a Console key behind a subscription, is not offered, and the findings say such a key cannot be imported, since the adapter reads the subscription, as Claude Code does.
- The definition names how its sign-in is answered, `login.flow: paste-code`, so a person signing in on a host over SSH can be told to paste the code; the Porelo it builds against reads the key, and its agent listing names the flow.
- The package carries the full license texts of what its executable compiles in from outside Porelo - SnakeYAML, JSpecify and the GraalVM runtime - in `THIRD-PARTY-NOTICES`, in its doc directory and as an RPM license file, and its Debian copyright names them.
- The adapter reads each tool call out of an unattended run's stream for Porelo: its tool, kind and times, a shell call's command line, a background job's end, and a sub-agent's name and the calls made under it.
- The definition says how an attended session takes an opening text, `session.opening_flag: ""`, so Porelo can open a discussion on Claude Code with the person's text as its first turn, after which it waits for them.
- A finished unattended run answers its last reply, `session.waiting.last_message` over the result record's `result`, where its `terminal_reason` is `completed`; a run the API refused or cut off before its result answers nothing.

### Security

- `porelo-agent-claude` is built by GraalVM CE 25.6, whose Base64 decoder no longer lets a malformed string from outside run code (CVE-2026-114938), and its build refuses a JDK below 25.0.5.1; a task's image on this repository installs the same GraalVM by its digest.

### Changed

- A task's Claude Code keeps its diff panel closed until the person opens it with `/diff`, and the update job stops a release that opens it anyway.
- Claude Code reaches its provider at the URL of the task's own broker instead of a unix socket mounted into the task, with an API key and a subscription alike.
- The adapter answers Porelo over HTTP in the contract Agent 8.1 from porelo-contracts, no longer over varlink, and both packages require a Porelo that speaks it, `porelo-agent-protocol` 8.
- The adapter builds against `porelo-wire-adapter`, since Porelo moved the adapter protocol into an artifact of its own; the package's copyright names it and `porelo-wire`, under Apache-2.0.
- Both packages depend on Porelo 0.5.2~snapshot.779 or later, the first that speaks Agent 8.2 and so wakes the agent by its command, so the package manager refuses an older Porelo.
- A task whose provider refuses its key ends its start within seconds instead of some three minutes, as Claude Code retries a request three times at most.
- The adapter installs as `/usr/libexec/porelo/adapters/claude/adapter`, in a directory named as its describe names it, where Porelo finds it.
- The agent describes itself as every Porelo adapter does: one service `agent` on the contract Agent 8.1, the functions it serves and the credential kinds it takes, `oauth` and `api-key`; Porelo calls no function the describe does not name.
- Both packages depend, beside `porelo`, on a Porelo that speaks the major 8 of the agent contract, `porelo-agent-protocol` 8, since Porelo refuses an agent describing another major, so the package manager refuses that pairing before the first task.
- An unattended task's log says each tool call with what it was called on - a command's first line, a file's path, a search's pattern, a todo list's size - and each result by its first line and length, or, when it failed, by `[failed]` and its first three lines so the cause shows, never its whole output; thinking shows nothing.
- An unattended task's log shows what Claude Code says and does and no event as raw JSON: a command in the background is said when it starts and ends, a commit and a notice in words, its other events left out, and an event that reports an error or a warning always shown as such.
- Central's snapshots (`central.sonatype.snapshots`) are asked only for `org.fuin.porelo`, the group listed in `.mvn/rrf/`, through the switch in the now committed `.mvn/maven.config`, on a forge too, where they are read beside its registry and the newest wins; the forge's own repository stays unfiltered. The daily shared rules check refuses a filter that would let another name out.
- The acceptance legs run on every forge, the host's lending each a machine of its kind from its pool through `PORELO_POOL_SSH`, and a leg takes the packages its run built from the Actions cache, keyed by the run; GitHub's artifact stays for the release job.
- An acceptance leg may take 45 minutes and its job 65, since Fedora's took more than 30.
- A task's agent no longer stops on Claude Code's question about an `rm` on a variable that may be empty, which bypass mode did not skip; the task image waives that check.
- Claude Code is installed by root, outside the agent's home, and `claude` on the task's path is root's link to it, so the agent in a task cannot replace the binary the next start runs; the agent's own links in the home stay only for Claude Code's status screen.
- A task's log no longer shows Claude Code's notice that the waiver of that check is set, neither its stream line, known by its key, nor its line on standard error; a notice that the waiver has no effect still shows, and the weekly update stops on a release that no longer names the notice as the log drops it.
- The package says that the `porelo-wire` classes in its executable are under Apache-2.0, in its
  Debian copyright and its RPM license, with the license's text beside the GPL's in the RPM.
- `vault import` takes the API key a Console sign-in keeps in `.claude.json` in the home.
- Claude Code pinned to 2.1.352 (was 2.1.267).
- A task's agent keeps no memory of its own: Claude Code's auto memory is off, so what holds across tasks is only what the repository's `AGENTS.md` says.
- A task's agent no longer refuses `raw.githubusercontent.com`; it resolves where the project grants it, so `check-citations` runs in a Claude Code task.
- The code is in the shared style, google-java-format in its AOSP variant, with YAML and Gherkin at four spaces, and `validate` refuses code that is not; `.git-blame-ignore-revs` lets `git blame` skip the commit that reformatted it.
- No checkout leaves the job's token in `.git/config`; the weekly update's push alone gets it, from its own environment in that one step.
- The CI takes the runner's distribution packages and the Claude Code binary the update job checks from the Actions cache, keyed by the package list's hash and the binary's digest, each file checked against its hash before use, so an outage of a package mirror or the download host fails only a run on a new pin.
- The weekly update neither calls its pull request green nor merges it unless every step before succeeded, so a step ended by its time limit or a cancel stops it.
- A release is not uploaded when the release index cannot be read, and the weekly update fails when deleting its rented machines fails.
- The Build passes the event and the ref into its shell through the environment, so a branch's name is never run as a command.
- An acceptance scenario holds a subscription's refresh token out of its task: kept through `vault login --credentials-from` against a stand-in token endpoint, renewed once by the host, and found in neither the task's environment, its files nor its logs.
- The acceptance suite allows the agent 120 seconds to reach work and an unattended run 120 seconds to end, about four times what the adapters' rented test machine measured, so a run stuck at a question fails in minutes, not half an hour.
- Built on the snapshot of `porelo-parent` (0.2.2-SNAPSHOT, with the release tooling 0.5.2-SNAPSHOT), against Porelo 0.5.2-SNAPSHOT.

### Fixed

- A message that wakes Claude Code no longer joins and sends what a person has half written in its input: the definition's `session.wake_command` hands the line over instead of having it typed.
- Porelo never takes Claude Code 2.1.345 for at rest while its question box is open, so no wake line is typed into the question: the definition reads the box by its hint as 2.1.345 writes it, "esc to cancel".
- A task's agent no longer stops at the question Claude Code 2.1.292 asks at its first start, whether to make auto mode the default; the adapter answers it as seen and the task keeps bypass mode.
- The log and the error a run ends with carry no terminal control characters but the line break and the tab, so nothing the model writes can clear or rewrite the screen that shows it.
- A failed run whose result line gives no reason ends with an error saying so, never with "success" or "null", and the log line cuts what it said at 300 characters without splitting one.

## [0.5.0] - 2026-10-17

### Changed

- The adapter is renamed with the product it serves: it is `org.fuin.porelo:porelo-agent-claude`, its packages `porelo-agent-claude` depend on `porelo`, provide `porelo-agent` and install into `/usr/libexec/porelo/agents`, and its repository is `porelo-ai/porelo-claude-code`.
- Every workflow's token reads only at its top; only the update job may push the pin's branch and open its pull request, and only the job that deletes old runs may delete them.
- The unattended broker scenario asks again when the model ends its turn with no text and the CLI exits 0, twice at most and said each time; a failing run is never asked again.
- A tag's build takes nothing from Central's snapshots and asks for nothing again, and a tag on a Porelo snapshot is seen refused by the channel step itself, run in a test.
- A model Claude Code's catalog does not describe, such as another vendor's over OpenRouter, keeps the window its provider gives it: no 200k-token cap and no notice at every start.
- The wake scenarios read the model's answer rather than the typed line, and wait for the agent at rest, or for its tool at work, instead of fixed pauses.
- Built against Porelo 0.5.0 and on `porelo-parent` 0.2.0, which brings the release tooling 0.5.0.
- Every workflow run is titled by its workflow, the branch or tag and the commit; the shared rules run as `Shared rules check`, the weekly pin move as `Agent version update`.

## [0.4.1] - 2026-10-08

### Added

- The build reads the version from the `.deb` and `.rpm` it made and fails unless it is the project's, as the packages map it.

### Changed

- A push that changes only documents - Markdown, `mkdocs.yml`, `doc/` or `issues/` - no longer starts the build.

## [0.4.0] - 2026-10-05

- Initial public version.
