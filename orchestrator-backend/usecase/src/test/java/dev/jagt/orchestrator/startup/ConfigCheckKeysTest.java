package dev.jagt.orchestrator.startup;

import static dev.jagt.orchestrator.startup.TestStartupConfigBuilder.startupConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.config.source.SpringReadKeys;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class ConfigCheckKeysTest {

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
}
