package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.adapter.agent.trust.ClaudeConfigDir;
import dev.jagt.orchestrator.port.host.HostMachine;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;

/**
 * The login Claude Code stored: the macOS Keychain first, else its credentials file. Never
 * refreshed here.
 */
@Slf4j
public class ClaudeCredentials {

  private final Optional<ClaudeKeychain> keychain;
  private final Path file;

  public ClaudeCredentials(Optional<ClaudeKeychain> keychain, HostMachine host) {
    this.keychain = keychain;
    this.file =
        ClaudeConfigDir.of(host.env(ClaudeConfigDir.VARIABLE), host.home().resolve(".claude"))
            .resolve(".credentials.json");
  }

  OauthCredential read(Instant now) {
    Optional<OauthCredential> stored = keychain.flatMap(k -> k.read(now));
    if (stored.isPresent()) {
      return stored.get();
    }
    if (!Files.exists(file)) {
      return new OauthCredential.None();
    }
    try {
      return StoredLogin.parse(Files.readString(file), now);
    } catch (IOException e) {
      log.atWarn()
          .setMessage("claude credentials file unreadable")
          .addKeyValue("cause", e.getClass().getSimpleName())
          .addKeyValue("effect", "the login reads as failed")
          .log();
      return new OauthCredential.Failed(
          "credentials file unreadable " + e.getClass().getSimpleName());
    }
  }
}
