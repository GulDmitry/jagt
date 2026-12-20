package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.master.PanelRefused;
import dev.jagt.orchestrator.service.master.PanelUndecided;
import dev.jagt.orchestrator.service.master.QuestionAnswer;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Where the Master stands in for the human, a session that stopped to ask is answered by it, not
 * left waiting.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterAnswerJob implements BackgroundJob {

  private final StateService stateService;
  private final ConfigService configService;
  private final PanelAnswer panel;
  private final MasterAnswers answers;
  private final TaskTurns turns;

  @Override
  public String id() {
    return "master-answer";
  }

  @Override
  public Serves serves() {
    return Serves.ARBITER;
  }

  @Override
  public String describe() {
    return "answer the question a session stopped on, where the Master stands in for the human";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(2);
  }

  @Override
  public void run() {
    ConfigFile.ArbiterConfig config = configService.load().arbiter();
    if (!config.may(MasterRight.ANSWER)) {
      return;
    }
    Arbiter.Profile profile = config.profile();
    Facts.Reach reach =
        Facts.Reach.defaults()
            .withRequireApproval(configService.load().deploy().requireApprovalOrDefault());
    stateService.tasks().entrySet().stream()
        .filter(entry -> answers(entry.getValue(), profile, reach, config))
        .findFirst()
        .ifPresent(entry -> answer(entry.getKey(), entry.getValue(), config));
  }

  /** A question no answer came back for is not asked again, nor after a restart; a new one is. */
  private boolean answers(
      TaskState task, Arbiter.Profile profile, Facts.Reach reach, ConfigFile.ArbiterConfig config) {
    return Move.asking(task.standing().status(), task.standing().report())
        && !planReviewAnswers(task, config)
        && turns.next(task, profile, reach) == Turn.Holder.Fixed.ARBITER
        && !task.work().arbiterOrNone().unanswered().equals(TurnMarks.asked(task));
  }

  private void unanswered(String taskId) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.standIn().arbiterUnanswered(task, TurnMarks.asked(task)));
  }

  /** The plan review reads the plan and its question; leaving it unanswered here hands it over. */
  private static boolean planReviewAnswers(TaskState task, ConfigFile.ArbiterConfig config) {
    return StageStatuses.holdsPlan(task.standing().status()) && humans(task, config).isEmpty();
  }

  /** What no prose answer settles: a right only the human grants, a repository jagt attaches. */
  private static Optional<String> humans(TaskState task, ConfigFile.ArbiterConfig config) {
    if (task.standing().report() == AgentReport.PERMISSION) {
      return Optional.of("a permission only the human grants");
    }
    if (task.standing().message() == null) {
      return Optional.of("a question with no text");
    }
    if (task.work().asksForRepository()) {
      return Optional.of("a repository jagt attaches");
    }
    if (task.gate().planGate().closed() && !config.mayApprovePlan(task)) {
      return Optional.of("a plan approval only the human grants");
    }
    return Optional.empty();
  }

  private void answer(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    Optional<String> humans = humans(task, config);
    if (humans.isPresent()) {
      log.atInfo()
          .setMessage("master answer withheld")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", humans.get())
          .addKeyValue("effect", "no answer is written here")
          .log();
      unanswered(taskId);
      return;
    }
    int given = answers.answersOverThisTree(task);
    if (given >= MasterDecisions.RUNAWAY) {
      log.atWarn()
          .setMessage("master answer runaway")
          .addKeyValue("task", taskId)
          .addKeyValue("answers", given)
          .addKeyValue("cause", "answers over a tree nothing changed in")
          .addKeyValue("effect", "the question waits for the human")
          .log();
      unanswered(taskId);
      return;
    }
    // Answers nothing acted on change the approach, in the same session.
    boolean stuck = given >= MasterDecisions.ANSWERS_PER_TREE;
    log.atInfo()
        .setMessage("master answers")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .log();
    String question = Objects.requireNonNull(task.standing().message());
    Optional<String> read = answers.standing(task);
    try {
      ask(new Ask(taskId, task, question, config, stuck, read), Optional.empty());
    } catch (TaskMovedOn _) {
      log.atDebug().setMessage("answer skipped").addKeyValue("task", taskId).log();
    }
  }

  /** {@code allowed} is set once a press no case allows sent the Master back to its cases. */
  private void ask(Ask ask, Optional<List<String>> allowed) {
    QuestionAnswer answer =
        allowed.isEmpty()
            ? panel.answer(ask.taskId(), ask.task(), ask.question(), ask.config(), ask.stuck())
            : panel.answerAgain(
                ask.taskId(),
                ask.task(),
                ask.question(),
                ask.config(),
                new PanelRefused(ask.stuck(), allowed.get()));
    switch (answer) {
      case null -> throw new IllegalArgumentException("panel.answer");
      case PanelUndecided undecided -> unusable(ask.taskId(), undecided.cause());
      case PanelDecision decision -> settle(ask, decision, allowed);
    }
  }

  private void settle(Ask ask, PanelDecision decision, Optional<List<String>> told) {
    if (answers.decided(
        ask.taskId(), ask.task(), ask.question(), decision, ask.read(), ask.config())) {
      return;
    }
    Optional<List<String>> notAllowed = answers.notAllowed(ask.task(), decision, ask.config());
    if (notAllowed.isEmpty()) {
      unusable(ask.taskId(), "the decision was refused or the session could not be told it");
    } else if (told.isEmpty()) {
      log.atInfo()
          .setMessage("master asked again")
          .addKeyValue("task", ask.taskId())
          .addKeyValue("cause", "its answer pressed a move no case allows")
          .addKeyValue("effect", "the Master is told the moves its cases allow")
          .log();
      ask(ask, notAllowed);
    } else {
      unusable(ask.taskId(), "its second answer pressed a move no case allows");
    }
  }

  private void unusable(String taskId, String cause) {
    log.atWarn()
        .setMessage("master answer unusable")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "the question waits for the human")
        .log();
    unanswered(taskId);
  }

  private record Ask(
      String taskId,
      TaskState task,
      String question,
      ConfigFile.ArbiterConfig config,
      boolean stuck,
      Optional<String> read) {}
}
