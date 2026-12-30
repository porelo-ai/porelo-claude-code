package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.fuin.porelo.agent.api.ContainerFile;
import org.fuin.porelo.agent.api.SetupContext;
import org.fuin.porelo.contracts.base.Json;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Whether a Claude Code binary still keeps its diff panel closed with the files the adapter writes.
 *
 * <p>The key that closes it is not documented, so a release may drop its effect and keep its name.
 * The binary named by {@code claude.cli} is therefore started at a terminal wide enough for the
 * panel, against a stand-in for the API on this machine that has it write one file: without a key
 * and without a model. Run by the update job, never by the build.
 */
class DiffPanelCheck {

    private static final String KEY = "diffSidebarOpen";

    /** No credential: the stand-in reads none. */
    private static final String TOKEN = "stand-in-key-stand-in-key";

    private static final String ANSWER = "The stand-in is done.";

    /**
     * What the panel alone shows, with the spaces a terminal draws by moving its cursor left out.
     */
    private static final String PANEL = "/difftoclose";

    private static final Duration START = Duration.ofSeconds(60);

    private static final Duration SCREEN = Duration.ofSeconds(30);

    /**
     * How long a panel that opens by itself is given. The control is held to the same time, so a
     * slower panel turns it red instead of passing here unseen.
     */
    private static final Duration SETTLED = Duration.ofSeconds(10);

    @Test
    void withoutTheAdaptersKeyThePanelOpensByItself(@TempDir final Path dir) throws Exception {
        try (Session session = new Session(dir, false)) {
            session.editOneFile();
            assertThat(session.within(SETTLED, () -> session.shows(PANEL)))
                    .as(
                            "the control: the panel opens after an edit without %s; where it does"
                                    + " not, this check proves nothing about the key. Screen:%n%s",
                            KEY, session.screen())
                    .isTrue();
        }
    }

    @Test
    void withTheAdaptersFilesThePanelWaitsForThePerson(@TempDir final Path dir) throws Exception {
        try (Session session = new Session(dir, true)) {
            session.editOneFile();
            assertThat(session.within(SETTLED, () -> session.shows(PANEL)))
                    .as(
                            "the panel opens by itself although the adapter writes %s. Screen:%n%s",
                            KEY, session.screen())
                    .isFalse();
            session.enter("/diff");
            assertThat(session.within(SCREEN, () -> session.shows(PANEL)))
                    .as("/diff opens the panel at the first call. Screen:%n%s", session.screen())
                    .isTrue();
        }
    }

    /** One Claude Code at a terminal of its own, in a home that holds the adapter's files. */
    private static final class Session implements AutoCloseable {

        private final HttpServer api;
        private final Process terminal;
        private final Path workspace;
        private final StringBuffer drawn = new StringBuffer();

        Session(final Path dir, final boolean withKey) throws Exception {
            final String cli = System.getProperty("claude.cli", "");
            assertThat(cli).as("-Dclaude.cli names the binary to check").isNotBlank();
            final Path home = Files.createDirectory(dir.resolve("home"));
            workspace = Files.createDirectory(dir.resolve("workspace"));
            writeAdapterFiles(home, withKey);
            // The panel belongs to the fullscreen screen, which Claude Code otherwise chooses by an
            // answer from its vendor.
            Files.createDirectory(workspace.resolve(".claude"));
            Files.writeString(
                    workspace.resolve(".claude/settings.json"), "{\"tui\": \"fullscreen\"}");
            // It follows edits in a git repository only.
            final ScriptRuns.Run git =
                    ScriptRuns.run(
                            """
                            git init -q .
                            git -c user.name=x -c user.email=x@example.invalid \
                                commit -q --allow-empty -m start
                            """,
                            workspace,
                            Map.of(),
                            ScriptRuns.LIMIT);
            assertThat(git.exit()).as("the repository:%n%s", git.output()).isZero();

            api = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            api.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            api.createContext("/", exchange -> answer(exchange, workspace.resolve("new.txt")));
            api.start();

            final ProcessBuilder builder =
                    new ProcessBuilder(
                                    "script",
                                    "-qfec",
                                    "stty cols 160 rows 40; exec \"$CLAUDE_CLI\"",
                                    "/dev/null")
                            .directory(workspace.toFile())
                            .redirectErrorStream(true);
            // Nothing of the caller's environment reaches a program that was only just downloaded.
            final Map<String, String> env = builder.environment();
            final String path = env.getOrDefault("PATH", "/usr/bin:/bin");
            env.clear();
            env.putAll(
                    Map.of(
                            "PATH",
                            path,
                            "HOME",
                            home.toString(),
                            "TERM",
                            "xterm-256color",
                            "LANG",
                            "C.UTF-8",
                            "SHELL",
                            "/bin/bash",
                            "CLAUDE_CLI",
                            Path.of(cli).toAbsolutePath().toString(),
                            "ANTHROPIC_API_KEY",
                            TOKEN,
                            "ANTHROPIC_BASE_URL",
                            "http://127.0.0.1:" + api.getAddress().getPort()));
            try {
                terminal = builder.start();
            } catch (final IOException ex) {
                api.stop(0);
                throw ex;
            }
            Thread.ofVirtual().start(this::follow);
        }

        /** Asks for the edit and waits until the file is there and the answer is on the screen. */
        void editOneFile() throws Exception {
            assertThat(within(START, () -> shows("bypasspermissionson")))
                    .as("Claude Code reaches its prompt. Screen:%n%s", screen())
                    .isTrue();
            enter("write the file");
            assertThat(within(SCREEN, () -> shows(ANSWER.replace(" ", ""))))
                    .as("Claude Code shows the stand-in's answer. Screen:%n%s", screen())
                    .isTrue();
            assertThat(workspace.resolve("new.txt")).as("the file it was told to write").exists();
        }

        /** Types a line, then Enter by itself, since both at once are taken as a paste. */
        void enter(final String line) throws Exception {
            type(line);
            Thread.sleep(1000);
            type("\r");
        }

        /** Whether a text was ever drawn, also where the screen has changed since. */
        boolean shows(final String text) {
            return plain().replaceAll("\\s", "").contains(text);
        }

        /** The last of what was drawn, without the terminal's control sequences. */
        String screen() {
            final String plain = plain();
            return plain.substring(Math.max(0, plain.length() - 4000));
        }

        boolean within(final Duration limit, final BooleanSupplier seen) throws Exception {
            final long end = System.nanoTime() + limit.toNanos();
            while (!seen.getAsBoolean()) {
                if (System.nanoTime() > end) {
                    return false;
                }
                Thread.sleep(200);
            }
            return true;
        }

        @Override
        public void close() throws Exception {
            final List<ProcessHandle> all = terminal.descendants().toList();
            terminal.destroyForcibly();
            all.forEach(ProcessHandle::destroyForcibly);
            try {
                for (final ProcessHandle handle : all) {
                    handle.onExit().get(10, TimeUnit.SECONDS);
                }
            } finally {
                api.stop(0);
            }
        }

        private String plain() {
            return drawn.toString()
                    .replaceAll("\u001b\\][^\u0007\u001b]*(\u0007|\u001b\\\\)", "")
                    .replaceAll("\u001b\\[[0-9;?<>=]*[ -/]*[@-~]", " ")
                    .replaceAll("\u001b.", "");
        }

        private void type(final String text) throws IOException {
            final OutputStream keyboard = terminal.getOutputStream();
            keyboard.write(text.getBytes(StandardCharsets.UTF_8));
            keyboard.flush();
        }

        private void follow() {
            try (var reader = terminal.inputReader(StandardCharsets.UTF_8)) {
                final char[] some = new char[8192];
                for (int n = reader.read(some); n >= 0; n = reader.read(some)) {
                    drawn.append(some, 0, n);
                }
            } catch (final IOException closed) {
                drawn.append("\n[terminal closed: ").append(closed.getMessage()).append("]\n");
            }
        }

        private static void writeAdapterFiles(final Path home, final boolean withKey)
                throws IOException {
            final String workspace = home.resolveSibling("workspace").toString();
            for (final ContainerFile file :
                    new ClaudeContainerSetup()
                            .files(
                                    new SetupContext(
                                            TOKEN, "api-key", workspace, "", "anthropic"))) {
                if (!file.path().startsWith("/home/agent/")) {
                    continue;
                }
                final Path target = home.resolve(file.path().substring("/home/agent/".length()));
                Files.createDirectories(target.getParent());
                // The hooks name the adapter's scripts by path; one that is missing blocks each
                // stop.
                Files.writeString(
                        target,
                        (withKey ? file.content() : withoutTheKey(file))
                                .replace("/home/agent", home.toString()));
            }
        }

        private static String withoutTheKey(final ContainerFile file) {
            if (!file.path().equals(ClaudeFirstRun.FILE)) {
                return file.content();
            }
            final Map<Object, Object> root =
                    new LinkedHashMap<>((Map<?, ?>) Json.parse(file.content()));
            root.remove(KEY);
            return Json.write(root);
        }
    }

    /** Answers a request that offers the tool with one write, and what follows it with a text. */
    private static void answer(final HttpExchange exchange, final Path file) throws IOException {
        try (exchange;
                InputStream body = exchange.getRequestBody()) {
            final String asked = new String(body.readAllBytes(), StandardCharsets.UTF_8);
            final String path = exchange.getRequestURI().getPath();
            if (path.endsWith("/count_tokens")) {
                send(exchange, 200, "application/json", "{\"input_tokens\": 10}");
            } else if (path.endsWith("/messages")) {
                final boolean write =
                        asked.contains("\"name\":\"Write\"") && !asked.contains("\"tool_result\"");
                send(exchange, 200, "text/event-stream", write ? write(file) : text());
            } else {
                send(exchange, 404, "application/json", "{}");
            }
        }
    }

    private static void send(
            final HttpExchange exchange, final int status, final String type, final String content)
            throws IOException {
        final byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private static String write(final Path file) {
        final String input = Json.write(Map.of("file_path", file.toString(), "content", "one\n"));
        return message(
                Map.of("type", "tool_use", "id", "toolu_01A", "name", "Write", "input", Map.of()),
                Map.of("type", "input_json_delta", "partial_json", input),
                "tool_use");
    }

    private static String text() {
        return message(
                Map.of("type", "text", "text", ""),
                Map.of("type", "text_delta", "text", ANSWER),
                "end_turn");
    }

    private static String message(
            final Map<String, ?> block, final Map<String, ?> delta, final String stop) {
        final Map<String, Object> message =
                Map.of(
                        "id",
                        "msg_1",
                        "type",
                        "message",
                        "role",
                        "assistant",
                        "model",
                        "claude",
                        "content",
                        List.of(),
                        "usage",
                        Map.of("input_tokens", 10, "output_tokens", 1));
        return event("message_start", Map.of("message", message))
                + event("content_block_start", Map.of("index", 0, "content_block", block))
                + event("content_block_delta", Map.of("index", 0, "delta", delta))
                + event("content_block_stop", Map.of("index", 0))
                + event(
                        "message_delta",
                        Map.of(
                                "delta",
                                Map.of("stop_reason", stop),
                                "usage",
                                Map.of("output_tokens", 5)))
                + event("message_stop", Map.of());
    }

    private static String event(final String name, final Map<String, ?> data) {
        final Map<String, Object> all = new LinkedHashMap<>(data);
        all.put("type", name);
        // One line, since a line break would end the event's data.
        return "event: " + name + "\ndata: " + Json.write(all).replace("\n", "") + "\n\n";
    }
}
