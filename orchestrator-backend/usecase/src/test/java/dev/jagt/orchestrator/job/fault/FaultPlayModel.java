package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.protocol.AgentStatusMessage;
import dev.jagt.orchestrator.protocol.Blocked;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.time.Duration;
import java.util.Map;
import org.jspecify.annotations.Nullable;

final class FaultPlayModel {

  private static final Duration PAST_CHECKS = Duration.ofHours(2);

  private final FaultSceneModel scene;
  private final FaultServicesModel services;
  private final FaultTicksModel ticks;
  private final FaultStandingModel standing;

  FaultPlayModel(
      FaultSceneModel scene,
      FaultServicesModel services,
      FaultTicksModel ticks,
      FaultStandingModel standing) {
    this.scene = scene;
    this.services = services;
    this.ticks = ticks;
    this.standing = standing;
  }

  void play(FaultEventModel event) {
    long now = scene.clock().millis();
    switch (event.group()) {
      case TICK -> ticks.ticked();
      case SESSION -> session(event, now);
      case CHECKS -> checks(event, now);
      case OUTSIDE -> outside(event);
      case RESTART -> services.restart();
    }
    FaultTraceModel trace = scene.trace();
    trace.add(trace.stamp(event.spelled()) + " -> " + standing.standing());
  }

  private void session(FaultEventModel event, long now) {
    switch (event) {
      case QUESTION -> {
        said("REVIEW_PENDING", "a job failed on a runner; retry it?", "question");
        scene.window().quiet(now);
      }
      case MASTER_RETRY -> {
        retried(now);
        scene.window().working();
      }
      case PUSH -> {
        scene.deploy().pushed();
        said("CI_POLLING", "pushed; waiting on the pipeline", null);
        scene.window().working();
      }
      case WRONG_STATUS -> said("CI_FAILED", "the pipeline is red", null);
      case STALE_TOKEN -> scene.window().markStaleToken();
      case SILENT -> scene.window().quiet(now);
      case DIES -> scene.window().died(now);
      default -> scene.window().markUnreadable();
    }
  }

  private void checks(FaultEventModel event, long now) {
    switch (event) {
      case GREEN -> scene.checks().run("success");
      case RED -> scene.checks().run("failed");
      case SLOW -> scene.checks().run("running");
      case SLOW_PAST_CHECKS -> {
        scene.checks().run("running");
        scene.clock().advance(PAST_CHECKS);
      }
      case FLAKY -> scene.checks().run("failed", "success");
      case UNREAD -> scene.checks().unreadable();
      case LATE -> ticks.late();
      default ->
          scene.checks().breakerOpenUntil(now + AssistantProperties.DEFAULT_COOLDOWN.toMillis());
    }
  }

  private void outside(FaultEventModel event) {
    switch (event) {
      case PARTIAL -> scene.deploy().markPartial();
      case TRACKER_OFFLINE -> scene.outside().trackerOffline();
      default -> scene.outside().markPostFails();
    }
  }

  private void retried(long now) {
    TaskState read = standing.task();
    services
        .current()
        .claims()
        .reportWhileStanding(
            scene.task().id(),
            read,
            ReportLandings.relayed(),
            AgentReport.PLAIN,
            "retry the failed job",
            opened ->
                services
                    .current()
                    .state()
                    .reducer()
                    .turns()
                    .relayed(opened, "answer", "retry", "", now));
  }

  private void said(String status, String message, @Nullable String outcome) {
    FaultTraceModel trace = scene.trace();
    if (scene.window().takeStaleToken()) {
      trace.add(trace.stamp("session") + " refused at the door: its token is stale");
      return;
    }
    try {
      services
          .current()
          .reports()
          .report(
              new AgentStatusMessage(
                  status,
                  message,
                  outcome,
                  new AgentStatusMessage.Request(scene.task().request(), Map.of()),
                  null,
                  Blocked.none(),
                  null,
                  Map.of()),
              scene.task().id());
    } catch (Refusal refused) {
      trace.add(trace.stamp("session") + " told: " + refused.getMessage());
    }
  }
}
