package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * The Master's decision on a stop jagt set for a loop it suspects: lift it, return the task to its
 * session, or leave it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterStopPanel {

  private static final String ASK_AGAIN =
      "\nYour last answer's first line was none of `lift: <why>`, `return: <instruction>` or"
          + " `human: <why>`. Answer again with exactly one of them.";

  private final ChargedReviews reviews;
  private final MasterBriefs briefs;

  /** Empty where nothing usable came back, which leaves the stop to the human. */
  public Optional<MasterStopAnswer> ask(
      String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    TaskStop stop = task.work().stop();
    Optional<String> brief = briefs.master(taskId, config);
    if (stop == null || brief.isEmpty()) {
      return Optional.empty();
    }
    List<Path> worktrees = task.repos().stream().map(TaskRepo::worktreePath).map(Path::of).toList();
    String prompt = prompt(taskId, task, stop, brief.get());
    Optional<String> first = issue(taskId, worktrees, config, prompt);
    Optional<MasterStopAnswer> answer = first.flatMap(issue -> verb(taskId, issue, "asked again"));
    if (first.isPresent() && answer.isEmpty()) {
      return issue(taskId, worktrees, config, prompt + ASK_AGAIN)
          .flatMap(issue -> verb(taskId, issue, "the stop is the human's"));
    }
    return answer;
  }

  private Optional<String> issue(
      String taskId, List<Path> worktrees, ConfigFile.ArbiterConfig config, String prompt) {
    Judgement judged =
        reviews.review(
            taskId,
            new RoundReviewer.Round(
                "",
                prompt,
                worktrees,
                config.modelOrInherited(),
                RoundReviewer.Round.Reader.DECIDER,
                AssistantCallKind.MASTER_STOP));
    return Optional.of(judged)
        .filter(said -> said.failure().isBlank() && !said.findings().isEmpty())
        .map(said -> said.findings().getFirst().issue());
  }

  private static Optional<MasterStopAnswer> verb(String taskId, String issue, String effect) {
    try {
      return Optional.of(MasterStopAnswer.of(issue));
    } catch (UnclearStopAnswer unclear) {
      log.atWarn()
          .setMessage("master stop answer unclear")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(unclear))
          .addKeyValue("effect", effect)
          .log();
      return Optional.empty();
    }
  }

  static String prompt(String taskId, TaskState task, TaskStop stop, String brief) {
    return MasterPrompts.GOAL
        + "<role>You stand in for the human on task "
        + taskId
        + ", which jagt stopped because it"
        + " suspects a loop.</role>\n"
        + "<stop>\ntrigger: "
        + stop.trigger().reason()
        + "\nevidence: "
        + stop.evidence()
        + "\nadvice to the human: "
        + stop.trigger().next()
        + "\n</stop>\n"
        + "The brief you judge by:\n<brief>\n"
        + brief
        + "\n</brief>\n"
        + "The task: "
        + taskId
        + ", worktrees "
        + QuoteCaps.worktrees(task)
        + ", base "
        + task.ticket().baseBranchOr("the base branch")
        + ". Run no build and no test.\n"
        + "<rules>\n"
        + "1. Read what the stop's evidence points at in the worktrees, with read-only git in plain"
        + " words.\n"
        + "2. Decide what the human would, only on what you can prove from what you read.\n"
        + "3. Lift where the loop is not one: the work moved, or the stop was set by a count the"
        + " work outgrew.\n"
        + "4. Return where the session must change its approach: say what it does differently.\n"
        + "5. Leave it to the human where only they can settle it: a right, a choice of theirs, a"
        + " fact you cannot read.\n"
        + "</rules>\n"
        + "<output_format>\n"
        + "- verdict: ready.\n"
        + "- findings: exactly one, its issue one line that starts with `lift: <the reason>`,"
        + " `return: <the instruction to the session>` or"
        + " `human: <why>`.\n"
        + "- premises: what it rests on, each with provenBy.\n"
        + MasterPrompts.FAILURE
        + "</output_format>\n"
        + "Respond directly, no preamble.";
  }
}
