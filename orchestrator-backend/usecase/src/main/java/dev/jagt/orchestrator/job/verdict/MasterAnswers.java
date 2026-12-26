package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.config.MasterMove;
import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.master.MasterDecisions;
import dev.jagt.orchestrator.service.master.PanelDecision;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * What an answer does: the Master's press or words reach the session, and the answer is recorded.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterAnswers {

  private static final String NOT_OPENED = "Not opened: only the human opens a task.";

  private final StepRelay relay;
  private final MasterClaims claims;
  private final MasterDecisions decisions;
  private final MasterAnswerPress answerPress;

  /** The tree and the drafts as the Master reads them for an answer. */
  public Optional<String> standing(TaskState task) {
    return answerPress.standing(task);
  }

  /**
   * An answer that is a move the Master holds is pressed and no word is relayed; unmoved where the
   * press was refused or nothing could be told. {@code read} is {@link #standing} before the Master
   * read.
   */
  public Acted decided(
      String taskId,
      TaskState task,
      String question,
      PanelDecision decision,
      Optional<String> read,
      ConfigFile.ArbiterConfig config) {
    MasterAnswerPress.Result result =
        OriginContext.as(
            ActionOrigin.MASTER,
            () -> answerPress.press(taskId, task, decision.press(), read, config));
    return switch (result) {
      case WORDS -> answered(taskId, task, question, decision);
      case REFUSED -> Acted.unmoved();
      case PRESSED -> {
        Writing recorded =
            decisions
                .record(
                    task, "- asked: " + question + " — decided: pressed " + decision.press().id())
                .and(decisions.answered(task));
        log.atInfo()
            .setMessage("master answered by pressing")
            .addKeyValue("task", taskId)
            .addKeyValue("alias", task.ticket().alias())
            .addKeyValue("question", OneLine.clipped(question))
            .addKeyValue("cmd", decision.press().id())
            .log();
        yield Acted.moved().and(recorded);
      }
    };
  }

  /** The moves its cases allow, where the decision pressed one no case allows at the status. */
  public Optional<List<String>> notAllowed(
      TaskState task, PanelDecision decision, ConfigFile.ArbiterConfig config) {
    return answerPress.notAllowed(task, decision.press(), config);
  }

  /** The Master's answer to a question, and the task back at work on it. */
  public Acted answered(String taskId, TaskState task, String question, PanelDecision decision) {
    return OriginContext.as(
        ActionOrigin.MASTER,
        () -> answer(taskId, task, question, decision.text(), opened(decision)));
  }

  private static String opened(PanelDecision decision) {
    return decision.newTask().isBlank() ? "" : "\n" + decision.newTask() + "\n" + NOT_OPENED;
  }

  private Acted answer(
      String taskId, TaskState task, String question, String decision, String opened) {
    String answer =
        "The Master answered your question, standing in for the human:\n" + decision + opened;
    StepRelay.Claim claim =
        claims.reporting(taskId, task, AgentReport.PLAIN, "master answered the question");
    if (!tell(taskId, task, answer, claim)) {
      return Acted.unmoved();
    }
    Writing recorded =
        decisions
            .record(task, "- asked: " + question + " — decided: " + decision.replace('\n', ' '))
            .and(decisions.answered(task));
    log.atInfo()
        .setMessage("master answered")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("question", OneLine.clipped(question))
        .addKeyValue("decision", OneLine.clipped(decision))
        .log();
    return Acted.moved().and(recorded);
  }

  /**
   * A stop the Master lifted, the session told its instruction as an answer, and back at work on
   * it; not where a plan waits.
   */
  public boolean stopReturned(String taskId, TaskState task, String instruction) {
    return OriginContext.as(ActionOrigin.MASTER, () -> returnToSession(taskId, task, instruction));
  }

  private boolean returnToSession(String taskId, TaskState task, String instruction) {
    StepRelay.Claim claim =
        claims.reporting(
            taskId, task, AgentReport.PLAIN, "master: stop lifted, returned to the session");
    boolean told =
        tell(
            taskId,
            task,
            "The Master lifted jagt's stop and returns the task to you, standing in for"
                + " the human:\n"
                + instruction,
            claim);
    if (told) {
      log.atInfo()
          .setMessage("master returns the task")
          .addKeyValue("task", taskId)
          .addKeyValue("alias", task.ticket().alias())
          .addKeyValue("instruction", OneLine.clipped(instruction))
          .log();
    }
    return told;
  }

  private boolean tell(String taskId, TaskState task, String text, StepRelay.Claim claim) {
    if (HandOverStatuses.awaitsItsInstruction(task.standing().status())) {
      return relay.relay(
          taskId, MasterMove.ANSWERED_UNDER.step(), text, StepRelay.Delivery.UNDER, claim);
    }
    return relay.relay(taskId, MasterMove.ANSWERED.step(), text, StepRelay.Delivery.CONTEXT, claim);
  }

  public int answersOverThisTree(TaskState task) {
    return decisions.answersOverThisTree(task);
  }
}
