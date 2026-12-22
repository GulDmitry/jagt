package dev.jagt.orchestrator.startup.instance;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitCommonDirTest {

  @Test
  void isTheGitFolderOfAnOrdinaryCheckout(@TempDir Path checkout) throws IOException {
    Files.createDirectory(checkout.resolve(".git"));

    assertThat(GitCommonDir.of(checkout)).contains(checkout.resolve(".git"));
  }

  @Test
  void isTheMainRepositorysGitFolderForLinkedWorktree(@TempDir Path root) throws IOException {
    Path main = Files.createDirectories(root.resolve("main/.git"));
    Path linked = Files.createDirectories(main.resolve("worktrees/w1"));
    Files.writeString(linked.resolve("commondir"), "../..\n");
    Path worktree = Files.createDirectories(root.resolve("w1"));
    Files.writeString(worktree.resolve(".git"), "gitdir: " + linked + "\n");

    assertThat(GitCommonDir.of(worktree)).contains(main);
  }

  @Test
  void isTheLinkedGitFolderItselfWhenItNamesNoCommonFolder(@TempDir Path root) throws IOException {
    Path gitDir = Files.createDirectories(root.resolve("modules/sub"));
    Path checkout = Files.createDirectories(root.resolve("sub"));
    Files.writeString(checkout.resolve(".git"), "gitdir: ../modules/sub\n");

    assertThat(GitCommonDir.of(checkout)).contains(gitDir);
  }

  @Test
  void isNothingForFolderThatIsNoCheckout(@TempDir Path folder) throws IOException {
    assertThat(GitCommonDir.of(folder)).isEmpty();
  }

  @Test
  void isNothingForGitFileThatPointsNowhere(@TempDir Path checkout) throws IOException {
    Files.writeString(checkout.resolve(".git"), "not a pointer");

    assertThat(GitCommonDir.of(checkout)).isEmpty();
  }
}
