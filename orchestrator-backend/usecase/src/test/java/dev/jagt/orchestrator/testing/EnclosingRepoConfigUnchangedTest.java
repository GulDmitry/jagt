package dev.jagt.orchestrator.testing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.launcher.LauncherSession;

class EnclosingRepoConfigUnchangedTest {

  @Test
  @Tag("scenario:test-gates/a-suite-writes-the-config-around-it")
  void failsAndRestoresTheConfigWhenSuiteWritesItInTheEnclosingRepository(@TempDir Path top)
      throws Exception {
    Path config = Files.createDirectories(top.resolve(".git")).resolve("config");
    Files.writeString(config, "[core]\n\tbare = false\n");
    Path inside = Files.createDirectories(top.resolve("module/deeper"));
    EnclosingRepoConfigUnchanged guard = new EnclosingRepoConfigUnchanged(inside);
    guard.launcherSessionOpened(mock(LauncherSession.class));
    Files.writeString(config, "[core]\n\tbare = true\n[user]\n\temail = e2e@example.com\n");

    assertThatThrownBy(() -> guard.launcherSessionClosed(mock(LauncherSession.class)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("changed the git config of " + config);
    assertThat(config).hasContent("[core]\n\tbare = false\n");
  }

  @Test
  @Tag("scenario:test-gates/a-suite-writes-the-config-around-it")
  void failsWhenSuiteWritesTheSharedConfigOfWorktreeItRunsIn(@TempDir Path top) throws Exception {
    Path common = Files.createDirectories(top.resolve("main/.git"));
    Path gitDirectory = Files.createDirectories(common.resolve("worktrees/task"));
    Files.writeString(gitDirectory.resolve("commondir"), "../..\n");
    Path worktree = Files.createDirectories(top.resolve("task"));
    Files.writeString(worktree.resolve(".git"), "gitdir: " + gitDirectory + "\n");
    Path config = Files.writeString(common.resolve("config"), "[core]\n\tbare = false\n");
    EnclosingRepoConfigUnchanged guard = new EnclosingRepoConfigUnchanged(worktree);
    guard.launcherSessionOpened(mock(LauncherSession.class));
    Files.writeString(config, "[core]\n\tbare = true\n");

    assertThatThrownBy(() -> guard.launcherSessionClosed(mock(LauncherSession.class)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining(common.resolve("config").normalize().toString());
    assertThat(config).hasContent("[core]\n\tbare = false\n");
  }

  @Test
  void passesWhenTheConfigIsTheSameAtTheEndOfTheSuite(@TempDir Path top) throws Exception {
    Path config = Files.createDirectories(top.resolve(".git")).resolve("config");
    Files.writeString(config, "[core]\n\tbare = false\n");
    EnclosingRepoConfigUnchanged guard = new EnclosingRepoConfigUnchanged(top);
    guard.launcherSessionOpened(mock(LauncherSession.class));

    assertThatCode(() -> guard.launcherSessionClosed(mock(LauncherSession.class)))
        .doesNotThrowAnyException();
  }

  @Test
  void passesOutsideAnyRepository(@TempDir Path top) {
    EnclosingRepoConfigUnchanged guard = new EnclosingRepoConfigUnchanged(top);
    guard.launcherSessionOpened(mock(LauncherSession.class));

    assertThatCode(() -> guard.launcherSessionClosed(mock(LauncherSession.class)))
        .doesNotThrowAnyException();
  }
}
