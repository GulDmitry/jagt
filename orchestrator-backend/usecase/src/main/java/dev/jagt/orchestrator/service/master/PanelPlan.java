package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** The plan read once, whether it does what the ticket asks. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PanelPlan {

  private static final PanelRole PLANNER =
      new PanelRole("planner", "whether the plan does what the ticket asks", "", List.of(), "");

  private final ChargedReviews reviews;
  private final MasterBriefs briefs;
  private final RoundSources sources;
  private final MasterReview stored;

  /**
   * One read, not one per role: a plan answers a single question, whether it does what the ticket
   * asks.
   */
  public Writing plan(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    Optional<String> brief = briefs.master(taskId, config);
    if (brief.isEmpty()) {
      return new Writing.Unwritten("the Master brief could not be read");
    }
    String fingerprint =
        sources
            .fingerprints()
            .planFingerprint(
                task,
                sources.fingerprints().inputs(taskId, task).orElse(""),
                reviews.distrust(taskId).orElse(""));
    log.atInfo()
        .setMessage("master review asked")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("trigger", "plan")
        .addKeyValue("fingerprint", fingerprint)
        .log();
    Optional<QuotedRound> read = sources.quotes().plan(taskId, task);
    Judgement judged =
        read.isEmpty()
            ? Judgement.failed(PanelReview.HUMAN_UNREAD)
            : reviews.review(
                taskId,
                new RoundReviewer.Round(
                    "",
                    MasterPrompts.planPrompt(
                        taskId,
                        task,
                        brief.get(),
                        sources.quotes().planFile(task),
                        read.get(),
                        config.may(MasterRight.ANSWER),
                        sources.ticket().now()),
                    RoundSources.worktrees(task),
                    config.modelOrInherited(),
                    RoundReviewer.Round.Reader.DECIDER,
                    AssistantCallKind.MASTER_PLAN));
    List<RoleRead> reads = MasterVerdictFile.reads(List.of(PLANNER), List.of(judged));
    return stored.write(
        taskId,
        task,
        StoredReview.of(task, "", fingerprint, reads),
        MasterVerdictFile.of(taskId, reads, List.of()));
  }
}
