package dev.jagt.orchestrator.capability.ship;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShipServiceRequiredChecksTest {

  @TempDir private Path root;
  private ShipWorldModel world;

  @BeforeEach
  void oneProjectRequiringE2e() {
    world = ShipWorldModel.of(root);
    when(world.config().project("demo"))
        .thenReturn(projectConfig().withRequiredChecks(List.of("e2e")).build());
  }

  @Test
  void refusesNamingTheCheckWhenTheTaskStillListsARequiredOneUnverified() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build()
                .withChecks(c -> c.toBuilder().unverified(List.of("e2e", "lint")).build()));

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.NOTHING);
    assertThat(outcome.message()).contains("`e2e`", "demo").doesNotContain("lint");
    verify(world.relay(), never())
        .write(anyString(), any(Step.class), anyString(), any(SessionStanding.class));
  }

  @Test
  void relaysWhenTheUnverifiedChecksAreNoneTheProjectRequires() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build()
                .withChecks(c -> c.toBuilder().unverified(List.of("lint")).build()));

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
  }

  @Test
  void relaysWhenNoCheckIsUnverified() {
    world
        .state()
        .putTask(
            "ABC-42",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING)
                .ticket(tb -> tb.title("t"))
                .build());

    Outcome outcome = world.ships().ship("ABC-42");

    assertThat(outcome.kind()).isEqualTo(Outcome.Kind.RELAYED);
  }
}
