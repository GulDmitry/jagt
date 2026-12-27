package dev.jagt.orchestrator.command.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.git.Orphan;
import dev.jagt.orchestrator.service.git.OrphanScan;
import dev.jagt.orchestrator.service.git.WorktreeOrphans;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorktreesCommandTest {

  private final OrphanScan scan = mock(OrphanScan.class);
  private final WorktreeOrphans worktreeOrphans = mock(WorktreeOrphans.class);
  private final WorktreesCommand command = new WorktreesCommand(scan, worktreeOrphans);

  @Test
  void deletesTheOrphanTheHumanNamed() {
    when(worktreeOrphans.delete("ABC-40-demo")).thenReturn("deleted /w/ABC-40-demo");

    assertThat(command.run("delete  ABC-40-demo ")).isEqualTo("deleted /w/ABC-40-demo");
  }

  @Test
  void listsTheOrphansWhereNothingIsTyped() {
    when(scan.scan())
        .thenReturn(List.of(new Orphan("ABC-40-demo", Path.of("/w/ABC-40-demo"), "demo", 2)));

    String answer = command.run("");

    assertThat(answer).contains("orphaned worktrees", "worktrees delete ABC-40-demo");
    verifyNoInteractions(worktreeOrphans);
  }

  @Test
  void deletesNothingWhereNoNameIsGiven() {
    assertThatThrownBy(() -> command.run("delete ")).isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(worktreeOrphans);
  }

  @Test
  void isInTheMastersReach() {
    assertThat(command.whyNotTheArbiter()).isEmpty();
  }

  @Test
  void listsEachOrphanWithItsSecretsAndTheVerbThatDeletesIt() {
    String report =
        WorktreesCommand.render(
            List.of(
                new Orphan("ABC-40-demo", Path.of("/w/ABC-40-demo"), "demo", 2),
                new Orphan("ABC-41-demo", Path.of("/w/ABC-41-demo"), "demo", 0)));

    assertThat(report)
        .contains(
            "ABC-40-demo  ",
            " 2 copied secret file(s)   worktrees delete ABC-40-demo",
            " 0 copied secret file(s)   worktrees delete ABC-41-demo");
  }

  @Test
  void saysNoWorktreeIsOrphanedWhereThereIsNone() {
    assertThat(WorktreesCommand.render(List.of()))
        .isEqualTo("no orphaned worktree: every directory jagt cut belongs to a task.");
  }
}
