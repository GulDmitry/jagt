package dev.jagt.orchestrator.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.relay.InstructedStarts;
import dev.jagt.orchestrator.task.instruction.Instruction;
import dev.jagt.orchestrator.task.instruction.Instruction.Placement;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskProvisioningInstructionsTest {

  @TempDir private Path root;

  private StateService state;
  private TaskProvisioning provisioning;

  @BeforeEach
  void opensTasksOverOneProject() {
    ConfigService config = mock(ConfigService.class);
    NewTaskWorktrees worktrees = mock(NewTaskWorktrees.class);
    state = TestStateServiceBuilder.stateService().withRoot(root).build();
    provisioning =
        new TaskProvisioning(
            config, state, worktrees, mock(InstructedStarts.class), new FakeClock());
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(worktrees.cut(any(), any(), any())).thenReturn(List.of(TestNewRepoBuilder.proj().build()));
  }

  @Test
  @Tag("scenario:instruction-ledger/an-addition-stands-under-the-brief")
  void opensTheTaskHoldingItsInstructionsAsTheStandingBrief() {
    provisioning.initializeTask(
        NewTask.builder("ABC-2", "proj").instructions("Build the export.").build());

    assertThat(state.task("ABC-2").orElseThrow().instructions().entries())
        .extracting(Instruction::text, Instruction::placement)
        .containsExactly(tuple("Build the export.", Placement.STANDING));
  }

  @Test
  void opensTheTaskHoldingNoInstructionWhenItWasGivenNone() {
    provisioning.initializeTask(NewTask.builder("ABC-2", "proj").instructions(" ").build());

    assertThat(state.task("ABC-2").orElseThrow().instructions().entries()).isEmpty();
  }
}
