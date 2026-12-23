package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.APPROVAL;

import dev.jagt.orchestrator.flow.deploy.ApprovalPhase;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

final class ReconcilerLandingModel {

  private static final String TASK = "ABC-42";
  private static final Deployment RED_DEPLOY =
      Deployment.defaults()
          .withTargets(
              List.of(
                  Deployment.Target.of("api", "dev")
                      .withConflict(Conflict.of(Deployment.Cause.RED_PIPELINE, 0))));

  private final Reconciler reconciler;
  private final ReconcilerStepsModel steps;
  private final FakeReducingStore store;
  private final Reconciliations reconciliations;

  ReconcilerLandingModel(TaskChart chart, Reconciler reconciler, ReconcilerStepsModel steps) {
    this.reconciler = reconciler;
    this.steps = steps;
    store = new FakeReducingStore(chart, TaskStateBuilder.of(null, null, TaskStatus.NEW).build());
    reconciliations = new Reconciliations(store, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
  }

  ReconcilerWorldModel landed(ReconcilerRunModel run, ReconcilerWorldModel at, TaskMove move) {
    if (move instanceof TaskMove.Verified) {
      return steps.stepped(run, at, move, ActionOrigin.JAGT);
    }
    store.hold(TaskStateBuilder.of(null, null, at.status()).build());
    switch (move) {
      case TaskMove.Ticked ticked -> {
        store.hold(
            TaskStateBuilder.of("proj", "/wt", at.status())
                .repos(List.of(TaskRepo.of("proj", "/wt").withMrUrl("http://mr/1")))
                .round(rb -> rb.approved(at.chart().get(APPROVAL) == ApprovalPhase.APPROVED))
                .work(wb -> wb.deployment(ticked.redOnDeploy() ? RED_DEPLOY : null))
                .build()
                .withChecks(c ->
                    c.toBuilder()
                        .pipelineStatus(
                            ReconcilerEnvironmentMoveModel.ChecksRound.word(at.checks()))
                        .checksTip("tip")
                        .headTip("tip")
                        .unresolvedThreads(0)
                        .build()));
        reconciliations.reconcile(TASK, reconciler.budgets(), reconciler.profile(), () -> false);
      }
      case null, default -> throw new IllegalStateException("the tick lands no " + move);
    }
    TaskStatus door = store.held().standing().status();
    ReconcilerWorldModel stepped = steps.stepped(run, at, move, ActionOrigin.JAGT);
    if (door == at.status() || door != stepped.status()) {
      run.violation(
          at,
          "LAND " + move + " lands " + door + " through door two, " + stepped.status() + " here",
          "tick");
    }
    return door == at.status() ? at : stepped;
  }
}
