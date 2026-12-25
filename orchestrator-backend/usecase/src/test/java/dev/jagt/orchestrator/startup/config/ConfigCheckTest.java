package dev.jagt.orchestrator.startup.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import dev.jagt.orchestrator.config.declared.LaunchProperties;
import dev.jagt.orchestrator.startup.StartupValidation;
import dev.jagt.orchestrator.testing.FakeReach;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigCheckTest {

  @TempDir private Path root;
  private ConfigCheckWorldModel world;

  @BeforeEach
  void checkOverTheTempRoot() {
    world = new ConfigCheckWorldModel(root);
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
    assertThat(world.check().problems()).isEmpty();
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
    assertThat(world.check().problems()).isEmpty();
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
    assertThat(world.check().problems()).isEmpty();
  }

  @Test
  void freshInstallStartsWithNoProject() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");
    StartupValidation validation =
        new StartupValidation(
            List.of(world.check()), new FakeReach(), new LaunchProperties(null, null, true, null));

    assertThatCode(validation::refuseToRunWithoutWhatItNeeds).doesNotThrowAnyException();
  }

  @Test
  void freshInstallWithNoConfigFileStartsOnTheDefaults() {
    assertThat(world.check().problems()).isEmpty();
  }
}
