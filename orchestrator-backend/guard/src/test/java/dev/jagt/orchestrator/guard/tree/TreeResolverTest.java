package dev.jagt.orchestrator.guard.tree;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.guard.tree.TreeResolver.Located;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TreeResolverTest {

  @Test
  void placesLinkedWorktreeFileInItsOwnTreeWithItsCheckoutAndBranch(@TempDir Path tmp)
      throws IOException {
    Path gitDir = Files.createDirectories(tmp.resolve("main/.git/worktrees/agent"));
    Files.writeString(gitDir.resolve("commondir"), "../..\n");
    Files.writeString(gitDir.resolve("HEAD"), "ref: refs/heads/ABC-42\n");
    Path tree = Files.createDirectories(tmp.resolve("main/.claude/worktrees/agent/src"));
    Files.writeString(tmp.resolve("main/.claude/worktrees/agent/.git"), "gitdir: " + gitDir + "\n");

    Located located = new TreeResolver().locate(tree.resolve("a/New.java")).orElseThrow();

    assertThat(located.relative()).isEqualTo("src/a/New.java");
    assertThat(located.tree().root())
        .isEqualTo(tmp.toRealPath().resolve("main/.claude/worktrees/agent"));
    assertThat(located.tree().checkout()).isEqualTo(tmp.toRealPath().resolve("main"));
    assertThat(located.tree().linked()).isTrue();
    assertThat(located.tree().ref()).isEqualTo("ABC-42");
  }

  @Test
  void placesCheckoutFileOnItsOwnWithNoBranchWhenHeadIsDetached(@TempDir Path tmp)
      throws IOException {
    Path git = Files.createDirectories(tmp.resolve(".git"));
    Files.writeString(git.resolve("HEAD"), "0123456789abcdef\n");

    Located located = new TreeResolver().locate(tmp.resolve("README.md")).orElseThrow();

    assertThat(located.tree().linked()).isFalse();
    assertThat(located.tree().ref()).isNull();
    assertThat(located.tree().checkout()).isEqualTo(located.tree().root());
  }

  @Test
  void placesNoFileOutsideAnyRepository(@TempDir Path tmp) {
    assertThat(new TreeResolver().locate(tmp.resolve("loose.txt"))).isEmpty();
  }
}
