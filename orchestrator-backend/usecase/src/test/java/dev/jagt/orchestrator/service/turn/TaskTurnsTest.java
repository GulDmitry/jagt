package dev.jagt.orchestrator.service.turn;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.event.KeyValuePair;

class TaskTurnsTest {

  @TempDir private Path root;

  private StateService state;
  private TaskTurns turns;

  @BeforeEach
  void opensTheTurnsOverTheTempState() {
    state = stateService().withRoot(root).build();
    turns =
        new TaskTurns(
            state,
            new FakeClock(),
            new Checkers(new TaskChart(Composition.builtIn())),
            _ -> Facts.Reach.defaults());
  }

  @Test
  void opensTheGateWhenTheRoundOpenedPastThePlanFindsItClosed() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build());

    turns.opened("ABC-42", "round", "a1b2", TaskStatus.REVIEW_PENDING);

    assertThat(state.task("ABC-42").orElseThrow().gate().planGate()).isEqualTo(PlanGate.OPEN);
  }

  @Test
  void keepsTheGateClosedWhenTheTurnOpenedStillBelongsToThePlan() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build());

    turns.opened("ABC-42", "answer", "a1b2", TaskStatus.IN_PROGRESS);

    assertThat(state.task("ABC-42").orElseThrow().gate().planGate()).isEqualTo(PlanGate.CLOSED);
  }

  @Test
  void keepsTheGateClosedWhenReportClosesTheTurnPastThePlan() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .gate(gb -> gb.planGate(PlanGate.CLOSED))
            .build());

    state.reduce(
        "ABC-42",
        (reducer, task) -> reducer.turns().turnClosed(task, task.standing().lastActiveAt()));

    assertThat(state.task("ABC-42").orElseThrow().gate().planGate()).isEqualTo(PlanGate.CLOSED);
  }

  @Test
  void theHostHoldsApprovedRequestWhileItsChecksRunWhereTheMasterDeploys() {
    TaskState approved =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
            .build()
            .withChecks(c -> c.toBuilder().pipelineStatus("running").build());

    Turn.Holder holder = turns.next(approved, new Arbiter.Profile(MasterMode.ACT, Set.of()));

    assertThat(holder).isEqualTo(Turn.Holder.Fixed.CI);
  }

  @Test
  void theHostHoldsReviewedRequestWhereApprovalIsRequiredNotTheMaster() {
    TaskState reviewed = TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEWED).build();

    TaskTurns approving =
        new TaskTurns(
            state,
            new FakeClock(),
            new Checkers(new TaskChart(Composition.builtIn())),
            _ -> Facts.Reach.defaults().withRequireApproval(true));

    Turn.Holder holder = approving.next(reviewed, new Arbiter.Profile(MasterMode.ACT, Set.of()));

    assertThat(holder).isEqualTo(Turn.Holder.Fixed.CI);
  }

  @Test
  void doesNotReadRootSessionsMoveAsTheTaskSessionsAnswer() {
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb ->
                sb.history(List.of(new StatusChange(TaskStatus.IN_PROGRESS, 1, ActionOrigin.ROOT))))
            .build());

    turns.opened("ABC-42", "deploy", "a1b2", TaskStatus.IN_PROGRESS);

    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().mark("deploy:answers"))
        .isEqualTo(Turn.digestOf(""));
  }

  @Nested
  class Logging {

    @BeforeEach
    void holdsTheDeployedTask() {
      state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.DEPLOYED).build());
    }

    @Test
    void logsTheStepAndTheTurnEachRelayOpens() {
      try (FakeLogCapture log = new FakeLogCapture(TaskTurns.class)) {
        turns.opened("ABC-42", "deploy", "a1b2", TaskStatus.DEPLOYED);

        assertThat(log.events())
            .filteredOn(event -> "turn opened".equals(event.getMessage()))
            .singleElement()
            .extracting(ILoggingEvent::getKeyValuePairs)
            .asInstanceOf(InstanceOfAssertFactories.LIST)
            .contains(
                new KeyValuePair("task", "ABC-42"),
                new KeyValuePair("step", "deploy"),
                new KeyValuePair("turn", 1L));
      }
    }

    @Test
    void logsTheStatusTheDoorAdmittedTheStepAtNotTheOneTheTaskHoldsByNow() {
      try (FakeLogCapture log = new FakeLogCapture(TaskTurns.class)) {
        turns.opened("ABC-42", "deploy", "a1b2", TaskStatus.REVIEWED);

        assertThat(log.events())
            .filteredOn(event -> "turn opened".equals(event.getMessage()))
            .singleElement()
            .extracting(ILoggingEvent::getKeyValuePairs)
            .asInstanceOf(InstanceOfAssertFactories.LIST)
            .contains(new KeyValuePair("status", TaskStatus.REVIEWED));
      }
    }
  }
}
