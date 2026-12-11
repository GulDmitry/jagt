package dev.jagt.orchestrator.startup;

import static dev.jagt.orchestrator.startup.TestStartupConfigBuilder.startupConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.source.SpringReadKeys;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ConfigCheckProjectsTest {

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

  @ParameterizedTest
  @MethodSource
  void namesWhatConfiguredProjectWouldFailOn(String config, String expected) throws Exception {
    Files.createDirectories(root.resolve("repo").resolve(".git"));
    Files.createDirectories(root.resolve("plain-dir"));
    Files.writeString(root.resolve("jagt.yml"), config.replace("$ROOT", root.toString()));
    assertThat(check.problems()).extracting(Problem::key).containsExactly(expected);
  }

  static Stream<Arguments> namesWhatConfiguredProjectWouldFailOn() {
    return Stream.of(
        Arguments.of(
            """
            orchestrator:
              projects: { demo: { path: "", baseBranch: origin/main } }
            """,
            "orchestrator.projects.demo.path"),
        Arguments.of(
            """
            orchestrator:
              projects: { demo: { path: $ROOT/gone, baseBranch: origin/main } }
            """,
            "orchestrator.projects.demo.path"),
        Arguments.of(
            """
            orchestrator:
              projects: { demo: { path: $ROOT/plain-dir, baseBranch: origin/main } }
            """,
            "orchestrator.projects.demo.path"),
        Arguments.of(
            """
            orchestrator:
              projects: { demo: { path: $ROOT/repo } }
            """,
            "orchestrator.projects.demo.baseBranch"),
        Arguments.of(
            """
            orchestrator:
              projects:
                demo: { path: $ROOT/repo, baseBranch: origin/main, deployBranch: main }
            """,
            "orchestrator.projects.demo.deployBranch"),
        Arguments.of(
            """
            orchestrator:
              projects:
                demo: { path: $ROOT/repo, baseBranch: origin/main, companions: [specs] }
            """,
            "orchestrator.projects.demo.companions"),
        Arguments.of(
            """
            orchestrator:
              viewer: { viewMode: one-per-task }
              projects: { demo: { path: $ROOT/repo, baseBranch: origin/main } }
            """,
            "orchestrator.viewer.viewMode"));
  }

  @Test
  void saysTheOldConfigFileIsNoLongerReadWhereNoJagtYmlTookItsPlace() throws Exception {
    Files.writeString(root.resolve("config.json"), "{}");
    assertThat(check.problems())
        .singleElement()
        .satisfies(problem -> {
          assertThat(problem.key()).isEqualTo("orchestrator.config-file");
          assertThat(problem.text()).contains("config.json is no longer read");
        });
  }

  @Test
  void ignoresTheOldConfigFileOnceJagtYmlHoldsTheProjects() throws Exception {
    Files.createDirectories(root.resolve("repo").resolve(".git"));
    Files.writeString(root.resolve("config.json"), "{}");
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          projects:
            demo: { path: "%s", baseBranch: origin/main, deployBranch: dev }
        """
            .formatted(root.resolve("repo")));
    assertThat(check.problems()).isEmpty();
  }

  @Test
  void refusesViewerSessionNameTheHostCannotAddress() throws Exception {
    Files.createDirectories(root.resolve("repo").resolve(".git"));
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          viewer: { session: "my.session" }
          projects:
            demo: { path: "%s", baseBranch: origin/main, deployBranch: dev }
        """
            .formatted(root.resolve("repo")));
    when(sessions.unaddressable("my.session")).thenReturn(Optional.of("holds a dot"));

    assertThat(check.problems())
        .extracting(Problem::key)
        .containsExactly("orchestrator.viewer.session");
  }

  @Test
  void refusesConfigDirectoryThatOutranksJagtYmlForEveryKeyItNames() throws Exception {
    Path shadowing =
        Files.writeString(
            Files.createDirectories(root.resolve("config")).resolve("application.yml"),
            "orchestrator: {}\n");
    assertThat(check.problems())
        .containsExactly(
            new Problem(
                "config/application.yml",
                shadowing
                    + " outranks jagt.yml for every key it"
                    + " names. Move what it holds into jagt.yml and delete it."));
  }
}
