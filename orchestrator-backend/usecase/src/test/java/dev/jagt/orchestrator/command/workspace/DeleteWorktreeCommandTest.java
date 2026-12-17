package dev.jagt.orchestrator.command.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.git.WorktreeOrphans;
import org.junit.jupiter.api.Test;

class DeleteWorktreeCommandTest {

  private final WorktreeOrphans worktreeOrphans = mock(WorktreeOrphans.class);

  @Test
  void deletesTheOrphanTheHumanNamed() {
    when(worktreeOrphans.delete("ABC-40-demo")).thenReturn("deleted /w/ABC-40-demo");

    String said = new DeleteWorktreeCommand(worktreeOrphans).run("  ABC-40-demo ");

    assertThat(said).isEqualTo("deleted /w/ABC-40-demo");
  }

  @Test
  void deletesNothingWhereNoNameIsGiven() {
    assertThatThrownBy(() -> new DeleteWorktreeCommand(worktreeOrphans).run(" "))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(worktreeOrphans);
  }

  @Test
  void isInTheMastersReach() {
    assertThat(new DeleteWorktreeCommand(worktreeOrphans).whyNotTheArbiter()).isEmpty();
  }
}
