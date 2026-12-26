package dev.jagt.orchestrator.job.master;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.role.MasterStopKinds;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.master.MasterStopAnswer;
import dev.jagt.orchestrator.service.master.MasterStopPanel;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * In act, a stop jagt set for a loop it suspects is asked of the Master once; what it does not lift
 * stays the human's.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterStopJob implements TaskJob {

  private final ConfigService configService;
  private final MasterStopPanel panel;
  private final MasterStopMoves moves;
  private final TurnMarks marks;
  private final Rounds rounds;

  @Override
  public String id() {
    return "master-stop";
  }

  @Override
  public Serves serves() {
    return Serves.ARBITER;
  }

  @Override
  public String describe() {
    return "ask the Master once about a stop for a suspected loop, and lift it where it says so";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(5);
  }

  @Override
  public Watch watch() {
    return Watch.defaults().withStops(MasterStopKinds.askedKinds());
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    if (!MasterStopKinds.asked(StopKind.of(task.work().stop()))) {
      return JobOutcome.ran();
    }
    ConfigFile file = configService.load();
    ConfigFile.ArbiterConfig config = file.arbiter();
    if (StopHold.of(task, rounds.of(task, file).arbiter()) != StopHold.ARBITER) {
      return JobOutcome.ran();
    }
    TaskStop stop = Objects.requireNonNull(task.work().stop());
    marks.askedStop(taskId, stop.key());
    Optional<MasterStopAnswer> answer =
        panel.ask(taskId, task, config).filter(said -> decides(task, said));
    if (answer.isEmpty()) {
      log.atInfo()
          .setMessage("master leaves the stop")
          .addKeyValue("task", taskId)
          .addKeyValue("trigger", stop.trigger())
          .addKeyValue("effect", "the stop is the human's to lift")
          .log();
      return JobOutcome.ran();
    }
    log.atInfo()
        .setMessage("master lifts the stop")
        .addKeyValue("task", taskId)
        .addKeyValue("trigger", stop.trigger())
        .addKeyValue("verdict", answer.get().kind())
        .addKeyValue("reason", answer.get().text())
        .log();
    lift(taskId, answer.get());
    return JobOutcome.ran();
  }

  /** A plan waiting is answered by its review, so a task there is not sent back to work. */
  private static boolean decides(TaskState task, MasterStopAnswer answer) {
    return switch (answer.kind()) {
      case LIFT -> true;
      case RETURN -> !StageStatuses.holdsPlan(task.standing().status());
      case HUMAN -> false;
    };
  }

  private void lift(String taskId, MasterStopAnswer answer) {
    if (moves.lift(taskId)
        && answer.kind() == MasterStopAnswer.Kind.RETURN
        && !moves.returned(taskId, answer.text())) {
      log.atWarn()
          .setMessage("master return not told")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", "the telling was refused or the task moved on")
          .addKeyValue("effect", "the stop is lifted, the session was not told")
          .log();
    }
  }
}
