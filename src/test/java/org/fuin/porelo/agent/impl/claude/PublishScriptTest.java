package org.fuin.porelo.agent.impl.claude;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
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
        left(
                "amd64/" + deb("amd64"),
                "amd64/" + PACKAGE + "-1.0.0-1.x86_64.rpm",
                "arm64/" + deb("arm64"),
                "arm64/" + PACKAGE + "-1.0.0-1.aarch64.rpm");
    }

    @AfterEach
    void stopTheStandIn() {
        server.stop(0);
    }

    @Test
    void theFirstReleaseWithArm64UploadsBothArchitectures() throws Exception {

        final ScriptRuns.Run run = script("upload");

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
    void aReleaseThatWasNeverAskedForIsNotUploaded() throws Exception {
        Files.delete(dir.resolve("publish/left"));

        assertRefusedBeforeAnyUpload("only after 'left' named");
    }

    @Test
    void aFileThatIsNoPackageOfThisReleaseIsNotUploaded() throws Exception {
        Files.writeString(dir.resolve("publish/left"), "publish/amd64/other.deb\n");

        assertRefusedBeforeAnyUpload("none of this release's packages");
    }

    @Test
    void aReleaseBrokenOffAfterOnePackageUploadsOnlyTheOthers() throws Exception {
        left("arm64/" + deb("arm64"), "arm64/" + PACKAGE + "-1.0.0-1.aarch64.rpm");

        final ScriptRuns.Run run = script("upload");

        assertThat(run.exit()).as("exit of the script:%n%s", run.output()).isZero();
        assertThat(uploads)
                .as("the packages uploaded, after the bills that keep one name")
                .filteredOn(name -> !name.endsWith(".cdx.json"))
                .containsExactly(deb("arm64"), PACKAGE + "-1.0.0-1.aarch64.rpm");
        assertThat(uploads.getLast()).as("the last upload").endsWith(".rpm");
    }

    @Test
    void theReleaseToolIsAskedForEachPackageWithItsPlace() throws Exception {
        ScriptRuns.stub(dir.resolve("bin"), "java", "printf '%s\\n' \"$@\"\n");

        final ScriptRuns.Run run = script("left");

        assertThat(run.exit()).as("exit of the script:%n%s", run.output()).isZero();
        final String pool = "porelo-dist-deb/pool/main/p/" + PACKAGE + "/";
        final String rpms = "porelo-dist-rpm/releases/";
        assertThat(Files.readAllLines(dir.resolve("publish/left")))
                .as("what the tool was given: every package with its target, and no bill")
                .containsExactly(
                        "-cp",
                        "tools",
                        "org.fuin.porelo.release.Main",
                        "artifactory",
                        "left",
                        "publish/amd64/" + deb("amd64"),
                        pool,
                        "publish/amd64/" + PACKAGE + "-1.0.0-1.x86_64.rpm",
                        rpms,
                        "publish/arm64/" + deb("arm64"),
                        pool,
                        "publish/arm64/" + PACKAGE + "-1.0.0-1.aarch64.rpm",
                        rpms);
    }

    @Test
    void aReleaseTheToolRefusesEndsTheStep() throws Exception {
        ScriptRuns.stub(dir.resolve("bin"), "java", "echo refused >&2\nexit 1\n");

        assertThat(script("left").exit()).as("exit of the script").isNotZero();
    }

    private void assertRefusedBeforeAnyUpload(final String reason) throws Exception {
        final ScriptRuns.Run run = script("upload");
        assertThat(run.exit()).as("exit of the script:%n%s", run.output()).isNotZero();
        assertThat(run.output()).as("why it stopped").contains(reason);
        assertThat(uploads).as("the files uploaded before it stopped").isEmpty();
    }

    private void left(final String... files) throws IOException {
        Files.writeString(
                dir.resolve("publish/left"), "publish/" + String.join("\npublish/", files) + "\n");
    }

    private ScriptRuns.Run script(final String command) throws Exception {
        return ScriptRuns.run(
                "bash \"$SCRIPT\" " + command + " " + PACKAGE + " releases publish\n",
                dir,
                Map.of(
                        "SCRIPT",
                        Path.of(".github/scripts/publish.sh").toAbsolutePath().toString(),
                        "PATH",
                        ScriptRuns.pathWith(dir.resolve("bin")),
                        "JF_URL",
                        "http://127.0.0.1:" + server.getAddress().getPort(),
                        "RELEASE_CLASSPATH",
                        "tools",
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
}
