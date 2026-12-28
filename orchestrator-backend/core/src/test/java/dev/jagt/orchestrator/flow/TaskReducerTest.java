package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.task.usage.ModelTier;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TaskReducerTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});
  private static final DeployMoves DEPLOYS = REDUCER.deploys();
  private static final GateMoves GATES = REDUCER.gates();
  private static final StandingMoves STOPS = REDUCER.standing();
  private static final TurnMoves TURNS = REDUCER.turns();

  private final TaskState conflicted =
      DEPLOYS.deployStepped(
          DEPLOYS.deployStepped(
              TaskStateBuilder.of("api", "/wt", TaskStatus.DEPLOY_CONFLICT).build(),
              new DeployStep.Opened(List.of(Deployment.Target.of("api", "dev"))),
              1_000),
          new DeployStep.Conflicted("api", Deployment.Cause.MERGE),
          1_000);

  @Nested
  class ConflictsAndPress {

    @Test
    void keepsTheSilenceToldWhereTheAutoReviewPingsAreForgotten() {
      TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();
      TaskState told =
          GATES.told(
              GATES.told(task, ToldOnce.Kind.REVIEW_WINDOW, "5"), ToldOnce.Kind.EXHAUSTED, "9");

      TaskState forgot =
          GATES.untold(told, ToldOnce.Kind.REVIEW_WINDOW, ToldOnce.Kind.REVIEW_UNREAD);

      assertThat(forgot.round().toldOrNone().entries()).containsOnlyKeys(ToldOnce.Kind.EXHAUSTED);
    }

    @Test
    void tellsPointOncePerKeyAndLeavesTheKindsAlone() {
      TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS).build();

      TaskState told =
          GATES.told(GATES.told(task, ToldOnce.Kind.EXHAUSTED, "9"), Point.DEPLOYED, "abc");

      assertThat(told.round().toldOrNone().saidPoint("deployed", "abc")).isTrue();
      assertThat(told.round().toldOrNone().saidPoint("deployed", "def")).isFalse();
      assertThat(told.round().toldOrNone().said(ToldOnce.Kind.EXHAUSTED, "9")).isTrue();
    }

    @Test
    void forgetsTheDeployConflictOnceTheDeployLands() {
      TaskState deployed =
          REDUCER.reduce(
              conflicted,
              new TaskMove.Ran(TaskAction.DEPLOY, Outcome.Kind.OK),
              "deployed",
              true,
              2_000);

      assertThat(
              Objects.requireNonNull(deployed.work().deployment())
                  .targets()
                  .getFirst()
                  .progress()
                  .conflict())
          .isNull();
    }

    @Test
    void turnsStalledConflictIntoTheSessionsQuestionAndRestartsItsClock() {
      TaskState referred = DEPLOYS.conflictReferred(conflicted, "stalled for 20 min", 2_000);

      assertThat(referred.standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
      assertThat(referred.standing().report()).isEqualTo(AgentReport.QUESTION);
      assertThat(referred.standing().message()).isEqualTo("stalled for 20 min");
      assertThat(
              referred.work().currentConflict(referred.standing()).orElseThrow().askedTheArbiter())
          .isTrue();
      assertThat(referred.work().currentConflict(referred.standing()).orElseThrow().movedAt())
          .isEqualTo(2_000);
      assertThat(Move.asking(referred.standing().status(), referred.standing().report())).isTrue();
    }

    @Test
    void asksTheMasterOfStalledConflictOnlyOnce() {
      TaskState referred = DEPLOYS.conflictReferred(conflicted, "first", 2_000);

      TaskState again = DEPLOYS.conflictReferred(referred, "second", 3_000);

      assertThat(again.standing().message()).isEqualTo("first");
      assertThat(again.work().currentConflict(again.standing()).orElseThrow().movedAt())
          .isEqualTo(2_000);
    }

    @Test
    void asksNothingWhereNoConflictStands() {
      TaskState task = TaskStateBuilder.of("api", "/wt", TaskStatus.DEPLOYED).build();

      TaskState referred = DEPLOYS.conflictReferred(task, "stalled", 2_000);

      assertThat(referred.standing().report()).isEqualTo(AgentReport.PLAIN);
    }

    @Test
    void recordsThatTheDeployPipelineOfLandedCommitWasReRun() {
      TaskState task = TaskStateBuilder.of("a", "/wt", TaskStatus.DEPLOYED).build();
      TaskState landed =
          DEPLOYS.deployStepped(
              DEPLOYS.deployStepped(
                  task, new DeployStep.Opened(List.of(Deployment.Target.of("a", "dev"))), 1_000),
              new DeployStep.Merged("a", "cafe"),
              1_100);

      TaskState retried = DEPLOYS.deployStepped(landed, new DeployStep.Retried("a", "cafe"), 1_200);

      assertThat(
              Objects.requireNonNull(retried.work().deployment()).targets().getFirst().retriedTip())
          .isTrue();
    }

    @Test
    void recordsWhereDeployOverTwoReposStoodWhenTheSecondConflicts() {
      TaskState task = TaskStateBuilder.of("a", "/wt", TaskStatus.REVIEWED).build();
      TaskState opened =
          DEPLOYS.deployStepped(
              task,
              new DeployStep.Opened(
                  List.of(Deployment.Target.of("a", "dev"), Deployment.Target.of("b", "dev"))),
              1_000);
      TaskState merged = DEPLOYS.deployStepped(opened, new DeployStep.Merged("a", "cafe"), 1_100);
      TaskState pushed = DEPLOYS.deployStepped(merged, new DeployStep.Pushed("a", 1_200), 1_200);

      TaskState conflicted =
          DEPLOYS.deployStepped(
              pushed, new DeployStep.Conflicted("b", Deployment.Cause.MERGE), 1_300);

      assertThat(Objects.requireNonNull(conflicted.work().deployment()).at()).isEqualTo(1);
      assertThat(conflicted.work().deployment().targets().get(0).landing().merge())
          .isEqualTo("cafe");
      assertThat(conflicted.work().deployment().targets().get(1).conflicted()).isTrue();
    }

    @Test
    void keepsWhatAnEarlierPressLeftLiveWhenTheNextPressOpens() {
      TaskState task = TaskStateBuilder.of("a", "/wt", TaskStatus.REVIEWED).build();
      TaskState first =
          DEPLOYS.deployStepped(
              DEPLOYS.deployStepped(
                  task,
                  new DeployStep.Opened(
                      List.of(Deployment.Target.of("a", "dev"), Deployment.Target.of("b", "dev"))),
                  1_000),
              new DeployStep.Merged("a", "cafe"),
              1_100);

      TaskState second =
          DEPLOYS.deployStepped(
              first,
              new DeployStep.Opened(
                  List.of(Deployment.Target.of("a", "dev"), Deployment.Target.of("b", "dev"))),
              2_000);

      assertThat(Objects.requireNonNull(second.work().deployment()).targets())
          .extracting(target -> target.landing().merge())
          .containsExactly("cafe", null);
    }

    @Test
    void keepsThePushAndPipelineReadOfLiveDeployWhenTheNextPressOpens() {
      TaskState task = TaskStateBuilder.of("a", "/wt", TaskStatus.REVIEWED).build();
      TaskState landed =
          DEPLOYS.deployStepped(
              DEPLOYS.deployStepped(
                  DEPLOYS.deployStepped(
                      task,
                      new DeployStep.Opened(List.of(Deployment.Target.of("a", "dev"))),
                      1_000),
                  new DeployStep.Merged("a", "cafe"),
                  1_100),
              new DeployStep.Pushed("a", 1_200),
              1_200);

      TaskState pressedAgain =
          DEPLOYS.deployStepped(
              landed, new DeployStep.Opened(List.of(Deployment.Target.of("a", "dev"))), 2_000);

      assertThat(
              Objects.requireNonNull(pressedAgain.work().deployment())
                  .targets()
                  .getFirst()
                  .landing()
                  .pushedAt())
          .isEqualTo(1_200);
    }
  }

  @Nested
  class DeployAndStopLifts {

    @Test
    void decidesDeployOnlyOnceThePipelineOnItsTipReadGreen() {
      TaskState task = TaskStateBuilder.of("a", "/wt", TaskStatus.DEPLOYED).build();
      TaskState landed =
          DEPLOYS.deployStepped(
              DEPLOYS.deployStepped(
                  task, new DeployStep.Opened(List.of(Deployment.Target.of("a", "dev"))), 1_000),
              new DeployStep.Merged("a", "cafe"),
              1_100);

      TaskState green = DEPLOYS.deployStepped(landed, new DeployStep.Green(), 1_200);
      TaskState fixed = DEPLOYS.deployStepped(green, new DeployStep.Fixed("a", "beef"), 1_300);

      assertThat(Objects.requireNonNull(landed.work().deployment()).undecided()).isTrue();
      assertThat(Objects.requireNonNull(green.work().deployment()).undecided()).isFalse();
      assertThat(Objects.requireNonNull(fixed.work().deployment()).undecided()).isTrue();
    }

    @Test
    void forgetsTheMergeOfRepositoryOnceItsRevertCommitIsRecorded() {
      TaskState task = TaskStateBuilder.of("a", "/wt", TaskStatus.DEPLOYED).build();
      TaskState deployed =
          DEPLOYS.deployStepped(
              DEPLOYS.deployStepped(
                  task, new DeployStep.Opened(List.of(Deployment.Target.of("a", "dev"))), 1_000),
              new DeployStep.Merged("a", "cafe"),
              1_100);

      TaskState reverted =
          DEPLOYS.deployStepped(deployed, new DeployStep.Reverted("a", "beef"), 1_200);

      assertThat(Objects.requireNonNull(reverted.work().deployment()).live()).isFalse();
      assertThat(reverted.work().deployment().targets().getFirst().revertCommit())
          .isEqualTo("beef");
    }

    @Test
    void marksTheRepositoryWhoseDeployWorktreePathAnotherHeldAsBlocked() {
      TaskState task = TaskStateBuilder.of("a", "/wt", TaskStatus.REVIEWED).build();
      TaskState opened =
          DEPLOYS.deployStepped(
              task,
              new DeployStep.Opened(
                  List.of(Deployment.Target.of("a", "dev"), Deployment.Target.of("b", "dev"))),
              1_000);

      TaskState blocked = DEPLOYS.deployStepped(opened, new DeployStep.Blocked("b"), 1_100);

      assertThat(Objects.requireNonNull(blocked.work().deployment()).targets())
          .extracting(Deployment.Target::isBlocked)
          .containsExactly(false, true);
    }

    @Test
    void endsHostReadStopOnReadThatDisprovesIt() {
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
              .work(wb -> wb.stop(new TaskStop(TaskStop.Trigger.INFRA, 1_000, "runner died")))
              .build();

      TaskState ended = STOPS.ended(stopped, TaskStop.Trigger.Ends.HOST_READ, "", 2_000);

      assertThat(ended.work().stop()).isNull();
    }

    @Test
    void escalatingLiftsTheStopAndRaisesTheTierOneRung() {
      TaskStop stop = new TaskStop(TaskStop.Trigger.STALLED, 1_000, "rounds bring nothing new");
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.stop(stop))
              .build()
              .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 0)));

      TaskState escalated = STOPS.escalated(stopped, 3_000);

      assertThat(escalated.work().stop()).isNull();
      assertThat(Objects.requireNonNull(escalated.work().tier()).current()).isEqualTo("opus");
      assertThat(escalated.round().trailOrNone()).isEqualTo(RoundTrail.liftedAt(3_000));
    }

    @Test
    void plainLiftReturnsTheTierToTheModelTheSessionStartedOn() {
      TaskStop stop = new TaskStop(TaskStop.Trigger.STALLED, 1_000, "rounds bring nothing new");
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.stop(stop))
              .build()
              .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 1)));

      TaskState lifted = STOPS.lift(stopped, 3_000);

      assertThat(Objects.requireNonNull(lifted.work().tier()).current()).isEqualTo("sonnet");
    }

    @Test
    void stopEndedByReadLeavesTheTierRaised() {
      TaskStop stop = new TaskStop(TaskStop.Trigger.CHECKS, 1_000, "unreadable");
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.stop(stop))
              .build()
              .withWork(w -> w.withTier(new ModelTier(List.of("sonnet", "opus"), 1)));

      TaskState ended = STOPS.ended(stopped, TaskStop.Trigger.Ends.HOST_READ, "", 2_000);

      assertThat(Objects.requireNonNull(ended.work().tier()).current()).isEqualTo("opus");
    }

    @Test
    void keepsPauseWhateverEndIsReportedUntilTheLift() {
      TaskStop pause = new TaskStop(TaskStop.Trigger.PAUSE, 1_000, "you paused it");
      TaskState paused =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .work(wb -> wb.stop(pause))
              .build();

      TaskState kept = STOPS.ended(paused, TaskStop.Trigger.Ends.PAUSE, "", 2_000);
      TaskState lifted = STOPS.lift(kept, 3_000);

      assertThat(kept.work().stop()).isEqualTo(pause);
      assertThat(lifted.work().stop()).isNull();
    }

    @Test
    void keepsLiftStopOnReadThatDisprovesHostReadStop() {
      TaskStop stop = new TaskStop(TaskStop.Trigger.STALLED, 1_000, "rounds bring nothing new");
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
              .work(wb -> wb.stop(stop))
              .build();

      TaskState kept = STOPS.ended(stopped, TaskStop.Trigger.Ends.HOST_READ, "", 2_000);

      assertThat(kept.work().stop()).isEqualTo(stop);
    }

    @Test
    void keepsTheStopThatStandsWhenAnotherOneIsSet() {
      TaskStop standing = new TaskStop(TaskStop.Trigger.INFRA, 1_000, "runner died");
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.DEPLOYED)
              .work(wb -> wb.stop(standing))
              .build();

      TaskState kept =
          STOPS.stop(stopped, new TaskStop(TaskStop.Trigger.PACE, 2_000, "too fast"), 2_000);

      assertThat(kept.work().stop()).isEqualTo(standing);
    }
  }

  @Nested
  class PlanGateStates {

    @Test
    void requiresThePlanWhenTaskOpensInPlanModeBeforeTheCode() {
      TaskState planned =
          GATES.planAsked(TaskStateBuilder.of("api", "/wt", TaskStatus.PLAN_PENDING).build(), true);

      assertThat(planned.gate().planGate()).isEqualTo(PlanGate.REQUIRED);
    }

    @Test
    void opensTheGateWhenTheHumanApprovesRequiredPlan() {
      TaskState required =
          TaskStateBuilder.of("api", "/wt", TaskStatus.PLAN_PENDING)
              .gate(gb -> gb.planGate(PlanGate.REQUIRED))
              .build();

      assertThat(GATES.planApproved(required).gate().planGate()).isEqualTo(PlanGate.OPEN);
    }

    @Test
    void marksThePlanApprovedSoTheNextOneIsLater() {
      TaskState planned = TaskStateBuilder.of("api", "/wt", TaskStatus.PLAN_PENDING).build();

      assertThat(planned.gate().planApproved()).isFalse();
      assertThat(GATES.planApproved(planned).gate().planApproved()).isTrue();
    }

    @Test
    void keepsThePlanGateWhenTaskOpensInPlanModePastTheCode() {
      TaskState past =
          TaskStateBuilder.of("api", "/wt", TaskStatus.CI_POLLING)
              .gate(gb -> gb.planGate(PlanGate.CLOSED))
              .build();

      assertThat(GATES.planAsked(past, true).gate().planGate()).isEqualTo(PlanGate.CLOSED);
    }

    @ParameterizedTest
    @EnumSource(
        value = TaskStatus.class,
        names = {"REVIEW_PENDING", "CI_POLLING", "REVIEWED"})
    void opensTheGateWhenReviewRoundIsRelayedToTaskPastItsPlan(TaskStatus past) {
      TaskState closed =
          TaskStateBuilder.of("api", "/wt", past).gate(gb -> gb.planGate(PlanGate.CLOSED)).build();

      assertThat(TURNS.relayed(closed, "round", "d1", "", 1).gate().planGate())
          .isEqualTo(PlanGate.OPEN);
    }

    @Test
    void keepsTheGateClosedWhenTheTurnOfTaskPastItsPlanCloses() {
      TaskState closed =
          TaskStateBuilder.of("api", "/wt", TaskStatus.REVIEW_PENDING)
              .gate(gb -> gb.planGate(PlanGate.CLOSED))
              .build();

      assertThat(TURNS.turnClosed(closed, 1).gate().planGate()).isEqualTo(PlanGate.CLOSED);
    }

    @Test
    void keepsTheGateClosedWhenRelayReachesTaskStillInItsPlan() {
      TaskState planning =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .gate(gb -> gb.planGate(PlanGate.CLOSED))
              .build();

      assertThat(TURNS.relayed(planning, "answer", "d1", "", 1).gate().planGate())
          .isEqualTo(PlanGate.CLOSED);
    }

    @Test
    void keepsRequiredPlanGateWhenTheSessionDeclaresNoPlan() {
      TaskState required =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .gate(gb -> gb.planGate(PlanGate.REQUIRED))
              .build();

      assertThat(GATES.noPlanDeclared(required).gate().planGate()).isEqualTo(PlanGate.REQUIRED);
    }
  }

  @Nested
  class StopCounts {

    @Test
    void keepsTheDeployConflictWhereHeldReportLeavesTheTaskInIt() {
      TaskState held =
          REDUCER.reduce(
              conflicted,
              new TaskMove.Reported(TaskStatus.IN_PROGRESS, false),
              "working",
              false,
              2_000);

      assertThat(held.standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
      assertThat(Objects.requireNonNull(held.work().deployment()).conflictedTarget())
          .isEqualTo(Objects.requireNonNull(conflicted.work().deployment()).conflictedTarget());
    }

    @Test
    void liftsStopCountedOnRequestWhenAnotherRequestReplacesIt() {
      TaskState shipped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withRequests(r -> r.withMrUrl("https://host/mr/571", 1_000))
              .withWork(w ->
                  w.withStop(
                      new TaskStop(
                          TaskStop.Trigger.SHIPS, 2, "4 ships", "https://host/mr/571", null, null)))
              .withRound(r ->
                  r.withTrail(
                      RoundTrail.none()
                          .withRound(new RoundTrail.Round(1, 4, "a", RoundKey.stored("")))));

      TaskState reopened =
          STOPS.relinked(
              shipped.withRequests(r -> r.withMrUrl("https://host/mr/573", 3_000)), 3_000);

      assertThat(reopened.work().stopped()).isFalse();
      assertThat(reopened.round().trailOrNone()).isEqualTo(RoundTrail.liftedAt(3_000));
    }

    @Test
    void keepsStopWhenTheSameRequestIsWrittenAgain() {
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withRequests(r -> r.withMrUrl("https://host/mr/571", 1_000))
              .withWork(w ->
                  w.withStop(
                      new TaskStop(
                          TaskStop.Trigger.SHIPS,
                          2,
                          "4 ships",
                          "https://host/mr/571",
                          null,
                          null)));

      TaskState again =
          STOPS.relinked(
              stopped.withRequests(r -> r.withMrUrl("https://host/mr/571", 3_000)), 3_000);

      assertThat(again.work().stop()).isEqualTo(stopped.work().stop());
    }

    @Test
    void keepsStopCountedOnNoRequestWhenRequestReplacesTheOneOpen() {
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withRequests(r -> r.withMrUrl("https://host/mr/571", 1_000))
              .withWork(w ->
                  w.withStop(
                      new TaskStop(TaskStop.Trigger.ROUNDS, 2, "verify sent 3 rounds running")));

      TaskState reopened =
          STOPS.relinked(
              stopped.withRequests(r -> r.withMrUrl("https://host/mr/573", 3_000)), 3_000);

      assertThat(reopened.work().stop()).isEqualTo(stopped.work().stop());
    }

    @ParameterizedTest
    @EnumSource(
        value = TaskStop.Trigger.class,
        names = {"CHECKS", "UNCHANGED_FAILURE"})
    void liftsPipelineStopWhenRequestReplacesTheOneItWasCountedOn(TaskStop.Trigger trigger) {
      TaskState stopped =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withRequests(r -> r.withMrUrl("https://host/mr/571", 1_000))
              .withWork(w ->
                  w.withStop(
                      new TaskStop(trigger, 2, "evidence")
                          .countedOn(List.of("https://host/mr/571"))));

      TaskState reopened =
          STOPS.relinked(
              stopped.withRequests(r -> r.withMrUrl("https://host/mr/573", 3_000)), 3_000);

      assertThat(reopened.work().stopped()).isFalse();
    }

    @Test
    void keepsTheFirstReadWhenLaterReadOfTheSameStopArrives() {
      StopTriage first =
          new StopTriage(
              StopTriage.Who.JAGT,
              "ships counted past a merge",
              "H",
              StopTriage.Lift.SAFE,
              "merged",
              "");
      TaskState triaged =
          TaskStateBuilder.of("api", "/wt", TaskStatus.IN_PROGRESS)
              .build()
              .withWork(w ->
                  w.withStop(new TaskStop(TaskStop.Trigger.SHIPS, 2, "4 ships").withRead(first)));

      TaskState later = STOPS.triaged(triaged, "SHIPS@2", StopTriage.failed("the read timed out"));

      assertThat(later.work().stop()).isEqualTo(triaged.work().stop());
    }
  }
}
