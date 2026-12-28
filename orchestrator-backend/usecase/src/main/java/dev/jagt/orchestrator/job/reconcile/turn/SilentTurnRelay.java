package dev.jagt.orchestrator.job.reconcile.turn;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.service.turn.StepStanding;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.file.Path;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * What a session silent past its turn's deadline is told: a nudge while it runs, then its notes'
 * next step, or the standing instruction on a fresh session where the notes name none.
 */
@Service
@RequiredArgsConstructor
class SilentTurnRelay {

  static final String NUDGE = "your turn ended with no report.";
  static final String RELAY = "a fresh session took over: your turn ended with no report.";
  static final String CONTINUE = "your turn ended with no report. Your notes' next step: ";

  private static final String NEXT = "next:";

  private final StepRelay relay;
  private final StepStanding stepStanding;
  private final StateService state;

  void nudge(String taskId) {
    relay.say(taskId, Step.SILENT, NUDGE, stepStanding.standing(taskId));
  }

  void restart(String taskId) {
    Optional<TaskState> task = state.task(state.canonicalTaskId(taskId));
    Optional<Untaken> untaken = task.map(current -> current.round().untaken());
    Optional<String> next =
        untaken.isPresent() ? Optional.empty() : task.flatMap(SilentTurnRelay::nextStep);
    if (next.isPresent()) {
      relay.relay(
          taskId,
          Step.SILENT,
          CONTINUE + next.get(),
          StepRelay.Delivery.CONTEXT,
          stepStanding.standing(taskId));
      return;
    }
    String facts = untaken.map(round -> RELAY + " Take round " + round.tag() + ".").orElse(RELAY);
    relay.relay(
        taskId, Step.SILENT, facts, StepRelay.Delivery.UNDER_FRESH, stepStanding.standing(taskId));
  }

  private static Optional<String> nextStep(TaskState task) {
    return FileIo.read(Path.of(task.placement().worktreePath()).resolve(Artifact.NOTES.fileName()))
        .flatMap(notes ->
            notes
                .lines()
                .map(String::strip)
                .filter(line -> line.regionMatches(true, 0, NEXT, 0, NEXT.length()))
                .map(line -> line.substring(NEXT.length()).strip())
                .filter(step -> !step.isEmpty())
                .findFirst());
  }
}
