package dev.jagt.orchestrator.startup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.source.ConfigSource;
import dev.jagt.orchestrator.config.source.SpringReadKeys;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.KeptNumbers;
import dev.jagt.orchestrator.service.master.ActStops;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeConfigInputs;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeReach;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class ConfigCheckTest {

  @TempDir private Path root;

  TaskWindows sessions = mock(TaskWindows.class);
  ConfigCheck check;

  @BeforeEach
  void checkOverTheTempRoot() {
    OrchestratorProperties properties =
        OrchestratorProperties.defaults()
            .withRoot(root.toString())
            .withConfigFile(root.resolve("jagt.yml").toString())
            .withStateFile(root.resolve("state.json").toString());
    check =
        new ConfigCheck(
            new ConfigService(
                new ConfigSource(
                    new OrchestratorPaths(properties, FakeHost.machine()), new FakeConfigInputs()),
                mock(AgentTranscript.class),
                mock(ActStops.class),
                new Checkers(new TaskChart(Composition.builtIn())),
                new KeptNumbers(new ReachLedger())),
            new OrchestratorPaths(properties, FakeHost.machine()),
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

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          codeHostName: gitlab                  | orchestrator.codeHostName
          viewer: { tmuxSessoin: jagt }         | orchestrator.viewer.tmuxSessoin
          projects: { demo: { basebranch: x } } | orchestrator.projects.demo.basebranch
          """)
  void notesEveryKeyNoSettingReadsWithItsFullPath(String written, String path) throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  " + written + "\n");

    assertThat(check.notes()).extracting(Problem::key).containsExactly(path);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          sessionHost: herdr            | orchestrator.sessionHost         | orchestrator.multiplexer
          tmuxCommand: /opt/tmux        | orchestrator.tmuxCommand         | orchestrator.tmux.command
          tmuxSocket: jagt              | orchestrator.tmuxSocket          | orchestrator.tmux.socket
          viewer: { tmuxSession: jagt } | orchestrator.viewer.tmuxSession  | orchestrator.viewer.session
          kittyCommand: /opt/kitty      | orchestrator.kittyCommand        | orchestrator.kitty.command
          kittyFontSize: 13             | orchestrator.kittyFontSize       | orchestrator.kitty.fontSize
          """)
  void notesOnceTheNewKeyOfEachRenamedKeyStillRead(String written, String oldKey, String newKey)
      throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  " + written + "\n");

    assertThat(check.notes())
        .singleElement()
        .satisfies(note -> {
          assertThat(note.key()).isEqualTo(oldKey);
          assertThat(note.text()).contains(newKey, "0.32.0");
        });
  }

  @Test
  void notesNoKeyOfTheShippedExample() throws Exception {
    Files.copy(
        Path.of("../../jagt.desktop.yml.dist").toAbsolutePath().normalize(),
        root.resolve("jagt.yml"));

    assertThat(check.notes()).isEmpty();
  }

  @ParameterizedTest
  @MethodSource
  void namesKeyNothingReadsAnyMoreSoAnOldConfigDoesNotGoOnPromisingIt(String key, String expected)
      throws Exception {
    Files.createDirectories(root.resolve("repo").resolve(".git"));
    Files.writeString(
        root.resolve("jagt.yml"),
        """
        orchestrator:
          %s
          projects:
            demo: { path: "%s", baseBranch: origin/main, deployBranch: dev }
        """
            .formatted(key, root.resolve("repo")));
    assertThat(check.problems()).extracting(Problem::key).containsExactly(expected);
  }

  static Stream<Arguments> namesKeyNothingReadsAnyMoreSoAnOldConfigDoesNotGoOnPromisingIt() {
    return Stream.of(
        Arguments.of("ui: tui", "orchestrator.ui"),
        Arguments.of("openWarpWindow: false", "orchestrator.openWarpWindow"),
        Arguments.of("openTerminalWindow: false", "orchestrator.openTerminalWindow"),
        Arguments.of("webTerminal: { enabled: true }", "orchestrator.webTerminal"),
        Arguments.of("dashboard: { refreshSeconds: 10 }", "orchestrator.dashboard"));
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

  @ParameterizedTest
  @ValueSource(ints = {-1, 0, 20, 999})
  void refusesRoundsOutsideOneToNineteenNamingKeyValueAndRange(int rounds) throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  loopBreaker: { rounds: %d }\n".formatted(rounds));

    assertThat(check.problems())
        .containsExactly(
            new Problem(
                "orchestrator.loopBreaker.rounds",
                "orchestrator.loopBreaker.rounds is " + rounds + ": it must be 1 to 19."));
  }

  @Test
  void refusesKeyWithNoCeilingBelowOneSayingAtLeastOne() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  maxTasks: 0\n");

    assertThat(check.problems())
        .containsExactly(
            new Problem(
                "orchestrator.maxTasks", "orchestrator.maxTasks is 0: it must be at least 1."));
  }

  @ParameterizedTest
  @ValueSource(ints = {1, 19})
  void acceptsRoundsAtEitherEndOfTheirRange(int rounds) throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  loopBreaker: { rounds: %d }\n".formatted(rounds));

    assertThat(check.problems()).isEmpty();
  }

  @Test
  void refusesWaitingMaxIntervalBelowTheMaxIntervalSayingAtLeastTheMax() throws Exception {
    Files.writeString(
        root.resolve("jagt.yml"),
        "orchestrator:\n  autoReview: { maxIntervalMinutes: 90, waitingMaxIntervalMinutes: 80 }\n");

    assertThat(check.problems())
        .containsExactly(
            new Problem(
                "orchestrator.autoReview.waitingMaxIntervalMinutes",
                "orchestrator.autoReview.waitingMaxIntervalMinutes is 80: it must be at least"
                    + " 90."));
  }

  @Test
  void startsOnTheDefaultsWhereNoNumberIsSet() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator: {}\n");

    assertThat(check.problems()).isEmpty();
  }
}
