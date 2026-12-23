package dev.jagt.orchestrator.adapter.agent.hook;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.agent.Sandbox;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ClaudeSettingsJsonSandboxTest {

  @Test
  @Tag("scenario:guards/one-domain-allowed")
  @Tag("scenario:guards/locked-down")
  void letsTheShellReachOnlyTheAllowedDomainWithBothWeakerSwitchesOff() {
    String json =
        ClaudeSettingsJson.settingsJson(
            null,
            List.of(),
            List.of(),
            ClaudeSettingsJson.sandboxJson(
                Sandbox.on(List.of(Path.of("/w/ABC-42")), List.of())
                    .withNetwork(List.of("repo.maven.apache.org"), false, false)));

    JsonNode sandbox = new JsonMapper().readTree(json).path("sandbox");

    assertThat(sandbox.path("network").path("allowedDomains"))
        .isEqualTo(new JsonMapper().readTree("[\"repo.maven.apache.org\"]"));
    assertThat(sandbox.path("allowUnsandboxedCommands").asBoolean(true)).isFalse();
    assertThat(sandbox.path("enableWeakerNetworkIsolation").asBoolean(true)).isFalse();
  }

  @Test
  void writesAnEmptyDomainListWhereNoHostIsAllowed() {
    String json =
        ClaudeSettingsJson.settingsJson(
            null,
            List.of(),
            List.of(),
            ClaudeSettingsJson.sandboxJson(
                Sandbox.on(List.of(), List.of()).withNetwork(List.of(), true, true)));

    JsonNode domains =
        new JsonMapper().readTree(json).path("sandbox").path("network").path("allowedDomains");

    assertThat(domains.isArray()).isTrue();
    assertThat(domains.size()).isZero();
  }
}
