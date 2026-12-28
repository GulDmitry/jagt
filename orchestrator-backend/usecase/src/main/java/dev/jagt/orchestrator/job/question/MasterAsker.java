package dev.jagt.orchestrator.job.question;

import dev.jagt.orchestrator.flow.StepPolicy;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.verdict.Acted;
import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OwedStops;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.master.PanelRefused;
import dev.jagt.orchestrator.service.master.PanelUndecided;
import dev.jagt.orchestrator.service.master.QuestionAnswer;
import dev.jagt.orchestrator.service.stop.StopEndings;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Puts a session's question to the Master's panel and presses what it decides, or leaves it for the
 * human.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class MasterAsker {

  private final StateService stateService;
  private final PanelAnswer panel;
  private final MasterAnswers answers;
  private final OwedStops owed;
  private final StopEndings endings;

  JobOutcome ask(Ask ask) {
    return ask(ask, Optional.empty());
  }

  /** {@code allowed} is set once a press no case allows sent the Master back to its cases. */
  private JobOutcome ask(Ask ask, Optional<List<String>> allowed) {
    QuestionAnswer answer =
        allowed.isEmpty()
            ? panel.answer(ask.taskId(), ask.task(), ask.question(), ask.config(), ask.stuck())
            : panel.answerAgain(
                ask.taskId(),
                ask.task(),
                ask.question(),
                ask.config(),
                new PanelRefused(ask.stuck(), allowed.get()));
    return switch (answer) {
      case null -> throw new IllegalArgumentException("panel.answer");
      case PanelUndecided undecided -> unusable(ask.taskId(), undecided.cause());
      case PanelDecision decision -> settle(ask, decision, allowed);
    };
  }

  private JobOutcome settle(Ask ask, PanelDecision decision, Optional<List<String>> told) {
    Acted acted =
        answers.decided(
            ask.taskId(), ask.task(), ask.question(), decision, ask.read(), ask.config());
    if (acted.didMove()) {
      return acted.outcome();
    }
    Optional<List<String>> notAllowed = answers.notAllowed(ask.task(), decision, ask.config());
    if (notAllowed.isEmpty()) {
      return unusable(ask.taskId(), "the decision was refused or the session could not be told it");
    } else if (told.isEmpty()) {
      log.atInfo()
          .setMessage("master asked again")
          .addKeyValue("task", ask.taskId())
          .addKeyValue("cause", "its answer pressed a move no case allows")
          .addKeyValue("effect", "the Master is told the moves its cases allow")
          .log();
      return ask(ask, notAllowed);
    } else {
      return unusable(ask.taskId(), "its second answer pressed a move no case allows");
    }
  }

  void unanswered(String taskId) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.standIn().arbiterUnanswered(task, TurnMarks.asked(task)));
  }

  /** Ends {@code task}'s stop on a step no one held where {@code config}'s mine now keeps it. */
  void owned(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    TaskStop stop = task.work().stop();
    if (stop != null
        && stop.trigger() == TaskStop.Trigger.UNOWNED
        && MasterRight.namedIn(stop.evidence())
            .filter(right -> config.kept().contains(right.id()))
            .isPresent()) {
      endings.endOnOwned(taskId);
    }
  }

  /** The question no one holds: the Master leaves it and the task stops naming {@code right}. */
  void unowned(String taskId, MasterRight right, String reason) {
    unanswered(taskId);
    owed.owe(taskId, StepPolicy.StopRow.UNOWNED.due(right.keptByNoOne(reason)));
  }

  private JobOutcome unusable(String taskId, String cause) {
    log.atWarn()
        .setMessage("master answer unusable")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "the task stops unowned")
        .log();
    unowned(taskId, MasterRight.ANSWER, cause);
    return JobOutcome.ran();
  }

  record Ask(
      String taskId,
      TaskState task,
      String question,
      ConfigFile.ArbiterConfig config,
      boolean stuck,
      Optional<String> read) {}
}
