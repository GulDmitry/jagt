package dev.jagt.orchestrator.job.question;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.verdict.MasterAnswers;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Carries out the Master's reaction to one question: withholds the answer, stops the task unowned,
 * or asks the Master.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterQuestionReplies {

  private final MasterQuestionReaction reaction;
  private final MasterAsker asker;
  private final MasterAnswers answers;

  public JobOutcome reply(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    return switch (reaction.of(task, config, answers.answersOverThisTree(task))) {
      case Reaction.LeaveToHuman left -> {
        log.atInfo()
            .setMessage("master answer withheld")
            .addKeyValue("task", taskId)
            .addKeyValue("cause", left.reason())
            .addKeyValue("effect", "no answer is written here")
            .log();
        asker.unanswered(taskId);
        yield JobOutcome.ran();
      }
      case Reaction.StopUnowned unowned -> {
        log.atWarn()
            .setMessage("master answer unowned")
            .addKeyValue("task", taskId)
            .addKeyValue("cause", unowned.reason())
            .addKeyValue("effect", "the task stops unowned")
            .log();
        asker.unowned(taskId, unowned.right(), unowned.reason());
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
}
