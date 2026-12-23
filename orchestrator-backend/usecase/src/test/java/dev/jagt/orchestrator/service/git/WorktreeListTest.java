package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorktreeListTest {

  private static final String LISTING =
      """
      worktree /repo
      HEAD abc
      branch refs/heads/dev

      worktree /repo-detached
      HEAD def
      detached

      worktree /repo-task
      HEAD 123
      branch refs/heads/ABC-1
      """;

  @Test
  void listsEveryWorktreePathInOrder() {
    assertThat(WorktreeList.parse(LISTING).paths())
        .containsExactly(Path.of("/repo"), Path.of("/repo-detached"), Path.of("/repo-task"));
  }

  @Test
  void namesTheWorktreeHoldingTheBranch() {
    assertThat(WorktreeList.parse(LISTING).checkoutOf("ABC-1")).contains(Path.of("/repo-task"));
  }

  @Test
  void hasNoCheckoutForBranchNoWorktreeHolds() {
    assertThat(WorktreeList.parse(LISTING).checkoutOf("ABC-2")).isEmpty();
  }

  @Test
  void isEmptyForNoOutput() {
    assertThat(WorktreeList.parse("").paths()).isEqualTo(List.of());
  }
}
