package dev.jagt.orchestrator.startup;

import static dev.jagt.orchestrator.startup.TestStartupConfigBuilder.startupConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.source.SpringReadKeys;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.testing.FakeReach;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigCheckTest {

  @TempDir private Path root;
  private final TaskWindows sessions = mock(TaskWindows.class);
  private ConfigCheck check;

  @BeforeEach
  void checkOverTheTempRoot() {
    TestStartupConfigBuilder config = startupConfig().withRoot(root);
    check =
        new ConfigCheck(
            config.build(mock(AgentTranscript.class)),
            config.paths(),
            sessions,
            new WorkingDirHost(root),
            new SpringReadKeys());
  }

  @Test
  void acceptsProjectThatPointsAtRealRepository() throws Exception {
    Files.createDirectories(root.resolve("repo").resolve(".git"));
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          viewer: { session: jagt, viewMode: tab-per-task }
          projects:
            demo: { path: "%s", baseBranch: origin/main, deployBranch: dev }
        """
            .formatted(root.resolve("repo")));
    assertThat(check.problems()).isEmpty();
  }

  @Test
  void acceptsCompanionThatIsConfiguredProject() throws Exception {
    Files.createDirectories(root.resolve("repo").resolve(".git"));
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          projects:
            demo: { path: "%1$s", baseBranch: origin/main, companions: [specs] }
            specs: { path: "%1$s", baseBranch: origin/main }
        """
            .formatted(root.resolve("repo")));
    assertThat(check.problems()).isEmpty();
  }

  @Test
  void acceptsProjectNamedByUrlWhoseCloneIsNotCutYet() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          viewer: { session: jagt, viewMode: tab-per-task }
          projects:
            demo: { url: "https://example.invalid/demo.git", baseBranch: origin/main }
        """);
    assertThat(check.problems()).isEmpty();
  }

  @Test
  void freshInstallStartsWithNoProject() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");
    StartupValidation validation = new StartupValidation(List.of(check), new FakeReach(), true);

    assertThatCode(validation::refuseToRunWithoutWhatItNeeds).doesNotThrowAnyException();
  }

  @Test
  void freshInstallWithNoConfigFileStartsOnTheDefaults() {
    assertThat(check.problems()).isEmpty();
  }
}
