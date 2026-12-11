package dev.jagt.orchestrator.adapter.agent.opencode;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.service.role.InstalledRoles;
import dev.jagt.orchestrator.testing.FakeHost;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OpenCodeCheckTest {

  private final InstalledRoles roles =
      new InstalledRoles(
          new OrchestratorPaths(
              OrchestratorProperties.defaults().withRoot("../.."), FakeHost.machine()));

  @ParameterizedTest
  @CsvSource({
    "ftp://127.0.0.1:8080,qwen-4b,orchestrator.opencode.endpoint",
    "not a url,qwen-4b,orchestrator.opencode.endpoint",
    "http://127.0.0.1:8080/v1,'',orchestrator.opencode.model"
  })
  void refusesToStartWhereTheSessionsEndpointCannotBeUsed(
      String endpoint, String model, String key) {
    var check =
        new OpenCodeCheck(
            new OpenCodeProperties("sh", endpoint, model, Map.of(), ""), roles, "opencode");

    assertThat(check.problems()).extracting(Problem::key).containsExactly(key);
  }

  @Test
  void refusesToStartWithoutTheCliOnPathWhereSessionsRunOnIt() {
    var check =
        new OpenCodeCheck(
            new OpenCodeProperties("no-such-agent-cli", "", "", Map.of(), ""), roles, "opencode");

    assertThat(check.problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.opencode.command");
  }

  @Test
  void refusesToStartWithoutTheCliOnPathWhereRoleReadsOnIt() {
    var check =
        new OpenCodeCheck(
            new OpenCodeProperties(
                "no-such-agent-cli",
                "http://127.0.0.1:8080/v1",
                "qwen-4b",
                Map.of("acceptance", ""),
                ""),
            roles,
            "claude");

    assertThat(check.problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.opencode.command");
  }

  @Test
  void asksNothingWhereNoSessionAndNoReadRunsOnOpenCode() {
    var check =
        new OpenCodeCheck(
            new OpenCodeProperties("no-such-agent-cli", "ftp://x", "", Map.of(), ""),
            roles,
            "claude");

    assertThat(check.problems()).isEmpty();
  }

  @Test
  void acceptsLocalEndpointWithItsModelForTheSessions() {
    var check =
        new OpenCodeCheck(
            new OpenCodeProperties("sh", "http://127.0.0.1:8080/v1", "qwen-4b", Map.of(), ""),
            roles,
            "opencode");

    assertThat(check.problems()).isEmpty();
  }

  @Test
  void refusesReadKeyThatIsNeitherMasterNorAnInstalledRole() {
    var check =
        new OpenCodeCheck(
            new OpenCodeProperties(
                "sh", "http://127.0.0.1:8080/v1", "qwen-4b", Map.of("qaa", ""), ""),
            roles,
            "claude");

    assertThat(check.problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.opencode.reads");
  }

  @Test
  void refusesReadsWithoutAnEndpointSoNoReadFallsToTheUsersOwnProvider() {
    var check =
        new OpenCodeCheck(
            new OpenCodeProperties("sh", "", "qwen-4b", Map.of("acceptance", ""), ""),
            roles,
            "claude");

    assertThat(check.problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.opencode.endpoint");
  }

  @Test
  void refusesRoleWhoseReadResolvesToNoModel() {
    var check =
        new OpenCodeCheck(
            new OpenCodeProperties("sh", "http://127.0.0.1:8080/v1", "", Map.of("master", ""), ""),
            roles,
            "claude");

    assertThat(check.problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.opencode.reads");
  }

  @Test
  void acceptsAnInstalledRoleAndMasterReadingOnTheirOwnAndTheDefaultModel() {
    var check =
        new OpenCodeCheck(
            new OpenCodeProperties(
                "sh",
                "http://127.0.0.1:8080/v1",
                "qwen-4b",
                Map.of("acceptance", "qwen-9b", "master", ""),
                ""),
            roles,
            "claude");

    assertThat(check.problems()).isEmpty();
  }

  @Test
  void answersTheModelRoleReadsOnAndNoneForRoleNotNamed() {
    var opencode =
        new OpenCodeProperties(
            "sh",
            "http://127.0.0.1:8080/v1",
            "qwen-4b",
            Map.of("acceptance", "qwen-9b", "master", ""),
            "");

    assertThat(opencode.readModel("acceptance")).contains("qwen-9b");
    assertThat(opencode.readModel("master")).contains("qwen-4b");
    assertThat(opencode.readModel("review")).isEmpty();
  }
}
