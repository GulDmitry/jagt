package dev.jagt.orchestrator.capability.ship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShipServiceUnrecordedBaseTest {

  @TempDir private Path root;
  private ShipWorldModel world;

  @BeforeEach
  void oneProjectAndTasksAddressedByTheirId() {
    world = ShipWorldModel.of(root);
  }

  @Test
  void refusesNamingTheBranchAndRetargetTaskWhenHeadHoldsAnUnrecordedBranchsCommits() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());
    when(world.changes().unrecordedBase(eq("demo"), eq("/wt"), eq("main"), eq("ABC-42"), any()))
        .thenReturn(Optional.of("ABC-41"));

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.NOTHING);
    assertThat(outcome.message()).contains("ABC-41", "retarget_task");
    verify(world.relay(), never())
        .write(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void relaysMergingIntoTheRecordedBaseWhenRetargetTaskRecordedIt() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t").baseBranch("ABC-41"))
                .build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
    assertThat(world.tasks().instructionShipped()).contains("merges into ABC-41");
    verify(world.changes())
        .unrecordedBase(eq("demo"), eq("/wt"), eq("ABC-41"), eq("ABC-42"), any());
  }

  @Test
  void relaysWhenHeadHoldsOnlyTheTargetsCommitsAndItsOwn() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
    assertThat(world.tasks().instructionShipped()).contains("merges into main");
  }
}
