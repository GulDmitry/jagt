package dev.jagt.orchestrator.adapter.agent;

import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What Claude Code stored of its login, read as the credential it is, never refreshed. */
@Slf4j
final class StoredLogin {

  private static final JsonMapper JSON = new JsonMapper();

  private StoredLogin() {}

  static OauthCredential parse(String stored, Instant now) {
    JsonNode login;
    try {
      login = JSON.readTree(stored).path("claudeAiOauth");
    } catch (JacksonException unparsed) {
      log.atWarn()
          .setMessage("stored login is not JSON")
          .addKeyValue("cause", unparsed.getClass().getSimpleName())
          .addKeyValue("effect", "the login reads as failed")
          .log();
      return new OauthCredential.Failed("stored login is not JSON");
    }
    if (login.isMissingNode() || login.isNull()) {
      return new OauthCredential.None();
    }
    String token = login.path("accessToken").asString("");
    if (token.isBlank()) {
      return new OauthCredential.Failed("stored login carries no access token");
    }
    JsonNode expiresAt = login.path("expiresAt");
    if (expiresAt.isNumber() && !Instant.ofEpochMilli(expiresAt.longValue()).isAfter(now)) {
      return new OauthCredential.Failed(
          "token expired at "
              + Instant.ofEpochMilli(expiresAt.longValue())
              + ", running claude refreshes it");
    }
    return new OauthCredential.Token(token, "");
  }
}
