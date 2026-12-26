package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Heard;
import dev.jagt.orchestrator.service.master.MasterReaction.Holder;
import dev.jagt.orchestrator.service.master.MasterReaction.Reaction;
import dev.jagt.orchestrator.service.master.MasterReaction.Stage;
import dev.jagt.orchestrator.service.master.MasterReaction.Standing;
import dev.jagt.orchestrator.service.master.MasterReaction.Withheld;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Asks the Master's panel to read a round that has been handed back and not yet judged. The trigger
 * is deterministic — a status and a stamp, never a model's opinion that something looks ready — and
 * the judgement is the only part that is a model's.
 */
@Service
@RequiredArgsConstructor
public class MasterReviewJob implements BackgroundJob {

  private final StateService stateService;
  private final ConfigService configService;
  private final MasterPanel panel;
  private final MasterReview reviews;
  private final MasterRuling verdicts;

  @Override
  public String id() {
    return "master-review";
  }

  @Override
  public Serves serves() {
    return Serves.ARBITER;
  }

  @Override
  public String describe() {
    return "hand the Master session each plan and each round that came back, and act on what it"
        + " answered";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(2);
  }

  @Override
  public JobOutcome run() {
    ConfigFile.ArbiterConfig config = configService.load().arbiter();
    if (!config.running()) {
      return JobOutcome.skipped("the Master is not running");
    }
    Map<String, Optional<MasterVerdict>> read = new HashMap<>();
    List<JobOutcome> acted = new ArrayList<>();
    stateService
        .tasks()
        .forEach((taskId, task) -> acted.add(settleAndAct(taskId, task, read, config)));
    // Asked LAST: a round holds this thread until every role answered, and verdicts already written
    // go first.
    acted.add(asked(read, config));
    return JobOutcome.settled(acted);
  }

  private JobOutcome asked(
      Map<String, Optional<MasterVerdict>> read, ConfigFile.ArbiterConfig config) {
    return stateService.tasks().entrySet().stream()
        .filter(entry ->
            reaction(
                    entry.getValue(),
                    config,
                    read.getOrDefault(entry.getKey(), Optional.empty())
                        .filter(written -> written.answers(entry.getValue()))
                        .isPresent())
                instanceof Reaction.Ask)
        .filter(entry -> !panel.preShipPending(entry.getKey()))
        .filter(entry -> !panel.planAsked(entry.getKey(), entry.getValue()))
        .findFirst()
        .map(entry -> JobOutcome.of(ask(entry.getKey(), entry.getValue(), config)))
        .orElseGet(JobOutcome::ran);
  }

  private static Reaction reaction(
      TaskState task, ConfigFile.ArbiterConfig config, boolean judged) {
    boolean readable =
        MasterReaction.reads(task) && config.profile().reads(task.standing().status());
    return MasterReaction.react(
        Heard.NOTHING,
        Stage.of(task),
        Holder.of(task, config),
        new Standing(judged, readable, task.standing().report().asks(), Withheld.NONE, 0));
  }

  private JobOutcome settleAndAct(
      String taskId,
      TaskState task,
      Map<String, Optional<MasterVerdict>> read,
      ConfigFile.ArbiterConfig config) {
    if (!MasterReaction.reads(task)) {
      return JobOutcome.ran();
    }
    JobOutcome settled = JobOutcome.of(reviews.settle(taskId, task));
    Optional<MasterVerdict> verdict = reviews.of(task);
    read.put(taskId, verdict);
    return JobOutcome.settled(
        List.of(
            settled,
            verdict
                .filter(written -> written.answers(task))
                .map(written -> verdicts.act(taskId, task, written, config).outcome())
                .orElseGet(JobOutcome::ran)));
  }

  private Writing ask(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    return Stage.of(task) == Stage.PLAN
        ? panel.plan(taskId, task, config)
        : panel.review(taskId, task, config);
  }
}
