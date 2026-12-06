package dev.jagt.orchestrator.adapter.host;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ExecutablesTest {

  @Nested
  class BareNameLookup {
    @Test
    void answersForBareSpawnByLookingAtPathAndNowhereElse() {
      assertThat(
              Executables.onPath("git", "/usr/bin", path -> "/usr/bin/git".equals(path.toString())))
          .isTrue();
      assertThat(
              Executables.onPath(
                  "git", "/usr/sbin", path -> "/opt/homebrew/bin/git".equals(path.toString())))
          .isFalse();
    }

    @Test
    void prefersPathBecauseThatIsWhatMakesItPortable() {
      assertThat(
              Executables.resolve(
                  "tmux",
                  "/opt/custom/bin:/usr/bin",
                  path ->
                      Set.of("/opt/custom/bin/tmux", "/usr/bin/tmux").contains(path.toString())))
          .isEqualTo("/opt/custom/bin/tmux");
    }

    @Test
    void fallsBackToTheHomebrewPrefixWhenPathHasNothing() {
      assertThat(
              Executables.resolve(
                  "tmux", "/usr/sbin", path -> "/opt/homebrew/bin/tmux".equals(path.toString())))
          .isEqualTo("/opt/homebrew/bin/tmux");
    }

    @Test
    void fallsBackToTheSystemBinDirectoryWhenPathIsNotSetAtAll() {
      assertThat(Executables.resolve("tmux", "", path -> "/usr/bin/tmux".equals(path.toString())))
          .isEqualTo("/usr/bin/tmux");
    }

    @Test
    void returnsTheBareNameWhenNothingHasIt() {
      assertThat(Executables.resolve("tmux", "/usr/bin", _ -> false)).isEqualTo("tmux");
    }
  }

  @Nested
  class UnsetAndExplicitPaths {
    @Test
    void keepsAnExplicitPathExactlyAsConfiguredEvenIfItIsNotThereYet() {
      assertThat(
              Executables.resolve(
                  "/opt/nonstandard/tmux",
                  "/usr/bin",
                  path -> "/usr/bin/tmux".equals(path.toString())))
          .isEqualTo("/opt/nonstandard/tmux");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "  ")
    void leavesAnUnsetCommandUnset(String command) {
      assertThat(
              Executables.resolve(
                  command, "/usr/bin", path -> "/usr/bin/tmux".equals(path.toString())))
          .isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void countsAnUnsetCommandAsSomethingNobodyMaySpawn(String resolved) {
      assertThat(Executables.unresolved(resolved)).isTrue();
    }
  }

  @Nested
  class LauncherSearch {
    @Test
    void findsLauncherInPerUserScriptDirectory() {
      assertThat(
              Executables.resolve(
                  "idea",
                  "/usr/bin",
                  "/h/me",
                  path ->
                      path.toString()
                          .equals(
                              "/h/me/Library/Application Support/JetBrains/Toolbox/scripts/idea"),
                  List.of()))
          .isEqualTo("/h/me/Library/Application Support/JetBrains/Toolbox/scripts/idea");
    }

    @Test
    void findsLauncherThatSitsOnlyInsideItsApplicationBundle(@TempDir Path applications)
        throws IOException {
      Files.createDirectories(applications.resolve("Notes.app"));
      Path bundle = Files.createDirectories(applications.resolve("Viewer.app"));
      Path launcher = bundle.resolve("Contents").resolve("MacOS").resolve("viewer");

      assertThat(
              Executables.resolve(
                  "viewer", "/usr/bin", "/h/me", launcher::equals, List.of(applications)))
          .isEqualTo(launcher.toString());
    }

    @Test
    void looksForLauncherInApplicationBundlesAndInNoOtherDirectory(@TempDir Path applications)
        throws IOException {
      Files.createDirectories(applications.resolve("Stray"));

      assertThat(
              Executables.resolve(
                  "idea",
                  "/usr/bin",
                  "/h/me",
                  path -> path.endsWith(Path.of("Contents", "MacOS", "idea")),
                  List.of(applications)))
          .isEqualTo("idea");
    }

    @Test
    void searchesTheUsersOwnApplicationsBesideTheSystemOnes() {
      assertThat(Executables.applicationDirs("/h/me"))
          .containsExactly(Path.of("/Applications"), Path.of("/h/me/Applications"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void searchesNoUserDirectoryWhereTheHomeIsUnknown(String home) {
      assertThat(Executables.applicationDirs(home)).containsExactly(Path.of("/Applications"));
    }
  }
}
