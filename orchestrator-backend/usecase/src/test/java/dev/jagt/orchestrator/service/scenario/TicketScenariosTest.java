package dev.jagt.orchestrator.service.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.config.role.RoleDefinitions;
import dev.jagt.orchestrator.config.session.RoleConfig;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.role.RoleSettings;
import dev.jagt.orchestrator.testing.FakeHost;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TicketScenariosTest {

  private static final ConfigFile ON =
      ConfigFile.defaults().withRoles(Map.of("acceptance", new RoleConfig(true, null)));

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class);
  private ConfigFile loaded = ON;
  private TicketScenarios scenarios;

  @BeforeEach
  void readsTheAcceptanceRoleUnderTheTempRoot() {
    when(config.load()).thenAnswer(_ -> loaded);
    scenarios =
        new TicketScenarios(
            new RoleSettings(
                RoleDefinitions.fromFile(Path.of("../../roles/acceptance/role.yml.dist")),
                config,
                new OrchestratorPaths(
                    OrchestratorProperties.defaults().withRoot(root.toString()),
                    FakeHost.machine())));
  }

  @Test
  void namesTheTicketsScenariosFileWhenAcceptanceWroteOne() throws Exception {
    Path file = root.resolve("roles/acceptance/workspace/scenarios/ABC-42.md");
    Files.createDirectories(file.getParent());
    Files.writeString(file, "- WHEN a THEN b `from-ticket`\n");
    Files.writeString(root.resolve("roles/acceptance/role.yml"), "workspace: workspace\n");

    String line = scenarios.briefingLine("ABC-42");

    assertThat(line).contains(file.toString(), "`## Acceptance criteria`");
  }

  @Test
  void namesTheTicketsScenariosFileInTheFolderTheRoleFolderMaps() throws Exception {
    Path file = root.resolve("roles/acceptance/workspace/drafts/ABC-42.md");
    Files.createDirectories(file.getParent());
    Files.writeString(file, "- WHEN a THEN b `from-ticket`\n");
    Files.writeString(
        root.resolve("roles/acceptance/role.yml"),
        "workspace:\n  path: workspace\n  scenarios: drafts\n");

    String line = scenarios.briefingLine("ABC-42");

    assertThat(line).contains(file.toString());
  }

  @Test
  void namesNothingWhereTheTicketHasNoScenariosFile() throws Exception {
    Files.createDirectories(root.resolve("roles/acceptance/workspace/scenarios"));
    Files.writeString(root.resolve("roles/acceptance/role.yml"), "workspace: workspace\n");

    String line = scenarios.briefingLine("ABC-42");

    assertThat(line).isEmpty();
  }

  @Test
  @Tag("scenario:acceptance/a-bug-whose-reproduction-names-a-flow")
  void namesAcceptancesEnvironmentsAsTheBugReproductionEnvironment() throws Exception {
    Files.createDirectories(root.resolve("roles/acceptance"));
    Files.writeString(
        root.resolve("roles/acceptance/role.yml"),
        "environments: [{url: \"https://stage.example.com\"}, {url: \"https://int.example.com\"}]\n");

    String line = scenarios.briefingLine("ABC-42");

    assertThat(line)
        .contains("`## Reproduction`", "https://stage.example.com", "https://int.example.com");
  }

  @Test
  void namesNothingWhereAcceptanceIsOff() throws Exception {
    Path file = root.resolve("roles/acceptance/workspace/scenarios/ABC-42.md");
    Files.createDirectories(file.getParent());
    Files.writeString(file, "- WHEN a THEN b `from-ticket`\n");
    Files.writeString(root.resolve("roles/acceptance/role.yml"), "workspace: workspace\n");
    loaded = ConfigFile.defaults();

    String line = scenarios.briefingLine("ABC-42");

    assertThat(line).isEmpty();
  }
}
