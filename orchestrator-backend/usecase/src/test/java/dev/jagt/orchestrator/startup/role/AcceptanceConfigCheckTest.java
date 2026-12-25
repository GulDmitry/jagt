package dev.jagt.orchestrator.startup.role;

import static dev.jagt.orchestrator.startup.StartupConfigWorldModel.startupConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.declared.LaunchProperties;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.startup.Misconfigured;
import dev.jagt.orchestrator.startup.StartupConfigWorldModel;
import dev.jagt.orchestrator.startup.StartupValidation;
import dev.jagt.orchestrator.testing.FakeReach;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class AcceptanceConfigCheckTest {

  @TempDir private Path root;

  private AcceptanceConfigCheck check;

  @BeforeEach
  void checkOverTheTempRoot() {
    StartupConfigWorldModel config = startupConfig().withRoot(root);
    check = new AcceptanceConfigCheck(config.build(mock(AgentTranscript.class)), config.paths());
  }

  @ParameterizedTest
  @MethodSource
  void namesKeyNothingReadsAnyMoreSoAnOldConfigDoesNotGoOnPromisingIt(String key, String expected)
      throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  " + key + "\n");

    assertThat(check.problems()).extracting(Problem::key).containsExactly(expected);
  }

  static Stream<Arguments> namesKeyNothingReadsAnyMoreSoAnOldConfigDoesNotGoOnPromisingIt() {
    return Stream.of(
        Arguments.of("qa: { enabled: true }", "orchestrator.qa"),
        Arguments.of("roles: { qa: { enabled: true } }", "orchestrator.roles.qa"),
        Arguments.of(
            "roles: { acceptance: { enabled: true, model: opus } }",
            "orchestrator.roles.acceptance.model"),
        Arguments.of(
            "roles: { acceptance: { environments: [] } }",
            "orchestrator.roles.acceptance.environments"),
        Arguments.of(
            "roles: { acceptance: { flows: { driver: none } } }",
            "orchestrator.roles.acceptance.flows"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"qa: { enabled: true }", "roles: { qa: { enabled: true } }"})
  void refusesTheStartNamingRolesAcceptanceWhereTheRoleIsStillWrittenAsQa(String key)
      throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  " + key + "\n");

    assertThatThrownBy(
            new StartupValidation(
                    List.of(check), new FakeReach(), new LaunchProperties(null, null, true, null))
                ::refuseToRunWithoutWhatItNeeds)
        .isInstanceOf(Misconfigured.class)
        .hasMessageContaining("roles.acceptance");
  }
}
