package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ClaudeCredentialsTest {

  private static final Instant NOW = Instant.parse("2026-10-10T12:00:00Z");

  @Nested
  class StoredLoginToken {
    @Test
    void takesTheAccessTokenOfStoredSubscriptionLogin() {
      var credential =
          ClaudeCredentials.parse(
              """
              {"claudeAiOauth": {"accessToken": "tok-abc", "expiresAt": 1791900000000}}
              """,
              NOW);

      assertThat(credential).isEqualTo(new OauthCredential.Token("tok-abc", ""));
    }

    @Test
    void fallsBackToTheFileWhenTheKeychainHoldsNoItem(@TempDir Path home) throws Exception {
      Processes processes = mock(Processes.class);
      when(processes.run(any(), any(), anyList()))
          .thenReturn(new Processes.Result(44, "", "item could not be found"));
      Files.createDirectories(home.resolve(".claude"));
      Files.writeString(
          home.resolve(".claude/.credentials.json"),
          "{\"claudeAiOauth\": {\"accessToken\": \"tok-file\"}}");
      HostMachine host = mock(HostMachine.class);
      when(host.home()).thenReturn(home);

      var credential =
          new ClaudeCredentials(Optional.of(new ClaudeKeychain(processes)), host).read(NOW);

      assertThat(credential).isEqualTo(new OauthCredential.Token("tok-file", ""));
    }

    @Test
    void takesTheKeychainLoginInsteadOfLookingForTheFile(@TempDir Path home) {
      Processes processes = mock(Processes.class);
      when(processes.run(any(), any(), anyList()))
          .thenReturn(
              new Processes.Result(
                  0, "{\"claudeAiOauth\": {\"accessToken\": \"tok-keychain\"}}", ""));
      HostMachine host = mock(HostMachine.class);
      when(host.home()).thenReturn(home);

      var credential =
          new ClaudeCredentials(Optional.of(new ClaudeKeychain(processes)), host).read(NOW);

      assertThat(credential).isEqualTo(new OauthCredential.Token("tok-keychain", ""));
    }

    @Test
    void readsTheCredentialsFileWhenNoKeychainIsWired(@TempDir Path home) throws Exception {
      Files.createDirectories(home.resolve(".claude"));
      Files.writeString(
          home.resolve(".claude/.credentials.json"),
          "{\"claudeAiOauth\": {\"accessToken\": \"tok-file\"}}");
      HostMachine host = mock(HostMachine.class);
      when(host.home()).thenReturn(home);

      var credential = new ClaudeCredentials(Optional.empty(), host).read(NOW);

      assertThat(credential).isEqualTo(new OauthCredential.Token("tok-file", ""));
    }

    @Test
    void readsTheCredentialsFileUnderTheConfiguredDirectoryWhenOneIsSet(
        @TempDir Path home, @TempDir Path configDir) throws Exception {
      Files.writeString(
          configDir.resolve(".credentials.json"),
          "{\"claudeAiOauth\": {\"accessToken\": \"tok-configured\"}}");
      HostMachine host = mock(HostMachine.class);
      when(host.home()).thenReturn(home);
      when(host.env("CLAUDE_CONFIG_DIR")).thenReturn(Optional.of(configDir.toString()));

      var credential = new ClaudeCredentials(Optional.empty(), host).read(NOW);

      assertThat(credential).isEqualTo(new OauthCredential.Token("tok-configured", ""));
    }
  }

  @Nested
  class LoginFailureAnswers {
    @Test
    void answersFailedNamingTheRefreshWhenTheTokenExpired() {
      var credential =
          ClaudeCredentials.parse(
              """
              {"claudeAiOauth": {"accessToken": "tok-abc", "expiresAt": 1700000000000}}
              """,
              NOW);

      assertThat(credential)
          .isEqualTo(
              new OauthCredential.Failed(
                  "token expired at 2023-11-14T22:13:20Z, running claude refreshes it"));
    }

    @Test
    void answersNoSubscriptionWhereTheLoginHoldsNoOauthToken() {
      var credential = ClaudeCredentials.parse("{\"primaryApiKey\": \"key-abc\"}", NOW);

      assertThat(credential).isEqualTo(new OauthCredential.None());
    }

    @Test
    void neverQuotesTheStoredLoginWhenItIsNotJson() {
      var credential = ClaudeCredentials.parse("tok-abc-not-json", NOW);

      assertThat(credential).isEqualTo(new OauthCredential.Failed("stored login is not JSON"));
    }

    @Test
    void answersNoSubscriptionWhenThereIsNoCredentialsFile(@TempDir Path home) {
      HostMachine host = mock(HostMachine.class);
      when(host.home()).thenReturn(home);

      var credential = new ClaudeCredentials(Optional.empty(), host).read(NOW);

      assertThat(credential).isEqualTo(new OauthCredential.None());
    }

    @Test
    void answersFailedNamingTheErrorWhenTheCredentialsFileCannotBeRead(@TempDir Path home)
        throws Exception {
      Files.createDirectories(home.resolve(".claude/.credentials.json"));
      HostMachine host = mock(HostMachine.class);
      when(host.home()).thenReturn(home);

      var credential = new ClaudeCredentials(Optional.empty(), host).read(NOW);

      assertThat(credential)
          .isEqualTo(new OauthCredential.Failed("credentials file unreadable IOException"));
    }

    @Test
    void answersFailedWhenTheLoginCarriesNoAccessToken() {
      var credential =
          ClaudeCredentials.parse("{\"claudeAiOauth\": {\"expiresAt\": 1791900000000}}", NOW);

      assertThat(credential)
          .isEqualTo(new OauthCredential.Failed("stored login carries no access token"));
    }
  }
}
