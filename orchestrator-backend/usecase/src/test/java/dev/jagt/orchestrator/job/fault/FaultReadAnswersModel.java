package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;

final class FaultReadAnswersModel {

  private final FaultSceneModel scene;

  FaultReadAnswersModel(FaultSceneModel scene) {
    this.scene = scene;
  }

  Billed<ReviewFacts> review() {
    if (scene.checks().isBroken(scene.clock().millis())) {
      throw new AssistantUnavailable("the provider failed three times running");
    }
    if (!scene.checks().isReadable()) {
      return new Billed<>(
          new Reading.Unreadable<>(Observation.Cause.FAILED),
          TokenUsage.NONE,
          "the host answered 502",
          0);
    }
    return Billed.read(
        new ReviewFacts(
            new ReviewFacts.Request(true, false, false, false, 0),
            new ReviewFacts.Pipeline(scene.checks().nextPipeline(), "", ""),
            new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0)),
        TokenUsage.NONE);
  }

  SessionSign.Read session(TaskState task, long staleMs) {
    FaultWindowModel window = scene.window();
    if (window.takeUnreadable()) {
      throw new WindowsUnreadable("tmux answered nothing");
    }
    long now = scene.clock().millis();
    long seen = window.quietSince() == 0 ? now : window.quietSince();
    return new SessionSign.Read(
        window.state(), seen, seen, task.standing().lastActiveAt(), staleMs, null, null);
  }

  Optional<FinishedTask> composed() {
    return Optional.empty();
  }

  Billed<TicketFacts> ticket() {
    if (!scene.outside().isTrackerReachable()) {
      return new Billed<>(
          new Reading.Unreadable<>(Observation.Cause.FAILED),
          TokenUsage.NONE,
          "the tracker answered 503",
          0);
    }
    return Billed.read(
        new TicketFacts(
            true,
            scene.task().id(),
            "a task",
            "ABC",
            List.of(),
            "http://tracker/ABC-1",
            new TicketFacts.Tracked("In Progress", "", "")),
        TokenUsage.NONE);
  }
}
