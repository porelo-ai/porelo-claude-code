package org.fuin.porelo.agent.impl.claude;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes each sign-in Claude Code leaves on a machine, so every test reads the same ones. */
enum ClaudeSignIns {

    /** A subscription, in the credentials file. */
    SUBSCRIPTION {
        @Override
        Path write(final Path home, final String secret) throws IOException {
            return credentials(
                    home,
                    "{\"claudeAiOauth\":{\"accessToken\":\""
                            + secret
                            + "\",\"refreshToken\":\"r\",\"expiresAt\":1,"
                            + "\"scopes\":[\"user:inference\"]}}");
        }
    },

    /** An API key, in the credentials file. */
    API_KEY {
        @Override
        Path write(final Path home, final String secret) throws IOException {
            return credentials(home, "{\"apiKey\":\"" + secret + "\"}");
        }
    },

    /** A Console key, in the account file beside the config directory. */
    CONSOLE_KEY {
        @Override
        Path write(final Path home, final String secret) throws IOException {
            Files.writeString(
                    home.resolve(".claude.json"), "{\"primaryApiKey\":\"" + secret + "\"}");
            return Files.createDirectories(home.resolve(".claude"));
        }
    };

    /**
     * Writes the sign-in.
     *
     * @param home The home directory it is left in.
     * @param secret The token or key it holds.
     * @return The config directory an import reads.
     * @throws IOException If it cannot be written.
     */
    abstract Path write(Path home, String secret) throws IOException;

    private static Path credentials(final Path home, final String content) throws IOException {
        final Path config = Files.createDirectories(home.resolve(".claude"));
        Files.writeString(config.resolve(ClaudeCredentialExtractor.CREDENTIALS_FILE), content);
        return config;
    }
}
