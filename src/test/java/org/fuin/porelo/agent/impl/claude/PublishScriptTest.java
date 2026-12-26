package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Runs {@code publish.sh} with the real {@code curl} against a stand-in Artifactory. Harm: one
 * architecture published without the other, or a release people installed replaced.
 */
class PublishScriptTest {

    private static final String PACKAGE = "porelo-agent-claude";

    private static final String INDEX = "/artifactory/porelo-dist-deb/dists/releases/main/binary-";

    private final Map<String, String> indexes = new ConcurrentHashMap<>();

    private final List<String> uploads = new CopyOnWriteArrayList<>();

    @TempDir private Path dir;

    private HttpServer server;

    @BeforeEach
    void startTheStandInAndBuildBoth() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext(
                "/",
                exchange -> {
                    exchange.getRequestBody().readAllBytes();
                    final String path = exchange.getRequestURI().getPath();
                    if (exchange.getRequestMethod().equals("PUT")) {
                        uploads.add(path.replaceAll(";.*", "").replaceAll(".*/", ""));
                        exchange.sendResponseHeaders(201, -1);
                    } else if (indexes.containsKey(path)) {
                        final byte[] body = indexes.get(path).getBytes(StandardCharsets.UTF_8);
                        exchange.sendResponseHeaders(200, body.length);
                        exchange.getResponseBody().write(body);
                    } else {
                        exchange.sendResponseHeaders(404, -1);
                    }
                    exchange.close();
                });
        server.start();
        // A .deb here is its control fields, which this stand-in reads.
        ScriptRuns.stub(dir.resolve("bin"), "dpkg-deb", "sed -n \"s/^$3: //p\" \"$2\"\n");
        build("amd64", "x86_64", PACKAGE);
        build("arm64", "aarch64", PACKAGE + "-arm64");
        indexes.put(INDEX + "amd64/Packages", entry("other_1_amd64.deb", "0"));
    }

    @AfterEach
    void stopTheStandIn() {
        server.stop(0);
    }

    @Test
    void theFirstReleaseWithArm64UploadsBothArchitectures() throws Exception {

        final ScriptRuns.Run run = upload();

        assertThat(run.exit()).as("exit of the script:%n%s", run.output()).isZero();
        assertThat(uploads)
                .as("the files uploaded")
                .contains(
                        deb("amd64"),
                        deb("arm64"),
                        PACKAGE + "-1.0.0-1.x86_64.rpm",
                        PACKAGE + "-1.0.0-1.aarch64.rpm",
                        PACKAGE + ".cdx.json",
                        PACKAGE + "-arm64.cdx.json");
    }

    @Test
    void nothingIsUploadedWhenArm64IsMissing() throws Exception {
        Files.delete(dir.resolve("publish/arm64").resolve(deb("arm64")));

        assertRefusedBeforeAnyUpload("holds 0 files *.deb");
    }

    @Test
    void nothingIsUploadedWhenOneArchitectureIsPassedOffAsTheOther() throws Exception {
        final Path arm64 = dir.resolve("publish/arm64").resolve(deb("arm64"));
        Files.writeString(arm64, Files.readString(arm64).replace("arm64", "amd64"));

        assertRefusedBeforeAnyUpload("not '" + PACKAGE + " arm64'");
    }

    @Test
    void aReleasePublishedWithOtherBytesIsNeverReplaced() throws Exception {
        indexes.put(INDEX + "arm64/Packages", entry(deb("arm64"), "0".repeat(64)));

        assertRefusedBeforeAnyUpload("published already, with other bytes");
    }

    @Test
    void aReleaseIndexThatCannotBeReadStopsTheRelease() throws Exception {
        indexes.clear();

        assertRefusedBeforeAnyUpload("the release index of amd64 could not be read");
    }

    @Test
    void aReleaseBrokenOffAfterOneArchitectureIsFinished() throws Exception {
        indexes.merge(
                INDEX + "amd64/Packages",
                entry(deb("amd64"), sha256(dir.resolve("publish/amd64").resolve(deb("amd64")))),
                String::concat);

        final ScriptRuns.Run run = upload();

        assertThat(run.exit()).as("exit of the script:%n%s", run.output()).isZero();
        assertThat(uploads)
                .as("the files uploaded beside the .deb that stands")
                .contains(deb("arm64"))
                .doesNotContain(deb("amd64"));
    }

    private void assertRefusedBeforeAnyUpload(final String reason) throws Exception {
        final ScriptRuns.Run run = upload();
        assertThat(run.exit()).as("exit of the script:%n%s", run.output()).isNotZero();
        assertThat(run.output()).as("why it stopped").contains(reason);
        assertThat(uploads).as("the files uploaded before it stopped").isEmpty();
    }

    private ScriptRuns.Run upload() throws Exception {
        return ScriptRuns.run(
                "bash \"$SCRIPT\" upload " + PACKAGE + " releases publish\n",
                dir,
                Map.of(
                        "SCRIPT",
                        Path.of(".github/scripts/publish.sh").toAbsolutePath().toString(),
                        "PATH",
                        ScriptRuns.pathWith(dir.resolve("bin")),
                        "JF_URL",
                        "http://127.0.0.1:" + server.getAddress().getPort(),
                        "JF_ACCESS_TOKEN",
                        "marker"));
    }

    private void build(final String deb, final String rpm, final String bill) throws IOException {
        final Path to = Files.createDirectories(dir.resolve("publish").resolve(deb));
        Files.writeString(
                to.resolve(deb(deb)),
                "Package: " + PACKAGE + "\nArchitecture: " + deb + "\nVersion: 1.0.0\n");
        Files.writeString(to.resolve(PACKAGE + "-1.0.0-1." + rpm + ".rpm"), rpm);
        Files.writeString(to.resolve(bill + ".cdx.json"), "{}");
    }

    private static String deb(final String architecture) {
        return PACKAGE + "_1.0.0_" + architecture + ".deb";
    }

    private static String entry(final String file, final String sha256) {
        return "Package: any\nFilename: pool/main/p/"
                + PACKAGE
                + "/"
                + file
                + "\nSHA256: "
                + sha256
                + "\n\n";
    }

    private static String sha256(final Path file) throws Exception {
        final byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
        return String.format("%064x", new BigInteger(1, digest));
    }
}
