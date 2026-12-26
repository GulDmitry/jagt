package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterReaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Heard;
import dev.jagt.orchestrator.service.master.MasterReaction.Holder;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Stage;
import dev.jagt.orchestrator.service.master.MasterReaction.Standing;
import dev.jagt.orchestrator.service.master.MasterReaction.Withheld;
import dev.jagt.orchestrator.service.turn.TaskTurns;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Duration;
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
  private final MasterAsker asker;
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
  public JobOutcome run() {
    ConfigFile.ArbiterConfig config = configService.load().arbiter();
    if (!MasterReaction.answers(config)) {
      return JobOutcome.skipped("the Master does not answer");
    }
    return stateService.tasks().entrySet().stream()
        .filter(entry -> !(reaction(entry.getValue(), config, 0) instanceof Reaction.Wait))
        .findFirst()
        .map(entry -> answer(entry.getKey(), entry.getValue(), config))
        .orElseGet(JobOutcome::ran);
  }

  private Reaction reaction(TaskState task, ConfigFile.ArbiterConfig config, int answersGiven) {
    boolean waitsOnTheMaster =
        Move.asking(task.standing().status(), task.standing().report())
            && turns.next(task, config.profile()) == Turn.Holder.Fixed.ARBITER;
    return MasterReaction.react(
        Heard.ASKED,
        Stage.of(task),
        Holder.of(task, config),
        new Standing(
            task.work().arbiterOrNone().unanswered().equals(TurnMarks.asked(task)),
            waitsOnTheMaster,
            false,
            Withheld.of(task, config),
            answersGiven));
  }

  private JobOutcome answer(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    int given = answers.answersOverThisTree(task);
    return switch (reaction(task, config, given)) {
      case Reaction.LeaveToHuman left -> {
        withheld(taskId, left, given);
        asker.unanswered(taskId);
        yield JobOutcome.ran();
      }
      case Reaction.Ask ask -> {
        log.atInfo()
            .setMessage("master answers")
            .addKeyValue("task", taskId)
            .addKeyValue("alias", task.ticket().alias())
            .log();
        String question = Objects.requireNonNull(task.standing().message());
        Optional<String> read = answers.standing(task);
        yield asker.ask(new MasterAsker.Ask(taskId, task, question, config, ask.stuck(), read));
      }
      case Reaction.Wait _, Reaction.Press _, Reaction.Return _ -> JobOutcome.ran();
      case null -> throw new IllegalStateException("no reaction to the question");
    };
  }

  private void withheld(String taskId, Reaction.LeaveToHuman left, int given) {
    switch (left.cause()) {
      case RUNAWAY ->
          log.atWarn()
              .setMessage("master answer runaway")
              .addKeyValue("task", taskId)
              .addKeyValue("answers", given)
              .addKeyValue("cause", left.reason())
              .addKeyValue("effect", "the question waits for the human")
              .log();
      case WITHHELD, UNREAD_ROUND, SHIP_KEPT, PLAN_KEPT ->
          log.atInfo()
              .setMessage("master answer withheld")
              .addKeyValue("task", taskId)
              .addKeyValue("cause", left.reason())
              .addKeyValue("effect", "no answer is written here")
              .log();
    }
  }
}
