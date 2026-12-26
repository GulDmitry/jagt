package dev.jagt.orchestrator.job.verdict;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.master.MasterPanel;
import dev.jagt.orchestrator.service.master.MasterReview;
import dev.jagt.orchestrator.service.master.MasterVerdict;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterRight;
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
    boolean questionsAnswered = config.may(MasterRight.ANSWER);
    // Asked LAST: a round holds this thread until every role answered, and verdicts already written
    // go first.
    acted.add(asked(read, config, questionsAnswered));
    return JobOutcome.settled(acted);
  }

  private JobOutcome asked(
      Map<String, Optional<MasterVerdict>> read,
      ConfigFile.ArbiterConfig config,
      boolean questionsAnswered) {
    return stateService.tasks().entrySet().stream()
        .filter(entry ->
            reviewable(
                entry.getValue(),
                read.getOrDefault(entry.getKey(), Optional.empty())
                    .filter(written -> written.answers(entry.getValue()))
                    .isPresent(),
                questionsAnswered))
        .filter(entry -> config.profile().reads(entry.getValue().standing().status()))
        .filter(entry -> !panel.preShipPending(entry.getKey()))
        .filter(entry -> !panel.planAsked(entry.getKey(), entry.getValue()))
        .findFirst()
        .map(entry -> JobOutcome.of(ask(entry.getKey(), entry.getValue(), config)))
        .orElseGet(JobOutcome::ran);
  }

  private JobOutcome settleAndAct(
      String taskId,
      TaskState task,
      Map<String, Optional<MasterVerdict>> read,
      ConfigFile.ArbiterConfig config) {
    if (!StandInStatuses.readByTheArbiter(task.standing().status()) || task.work().stopped()) {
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

  /**
   * A question on a round the Master answers is the answer job's; a plan's question is read with
   * the plan.
   */
  static boolean reviewable(TaskState task, boolean judged, boolean questionsAnswered) {
    return StandInStatuses.readByTheArbiter(task.standing().status())
        && !judged
        && !task.work().stopped()
        && notWaitingOnQuestion(task, questionsAnswered);
  }

  private static boolean notWaitingOnQuestion(TaskState task, boolean questionsAnswered) {
    return StageStatuses.holdsPlan(task.standing().status())
        || !(questionsAnswered && task.standing().report().asks());
  }

  private Writing ask(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    return StageStatuses.holdsPlan(task.standing().status())
        ? panel.plan(taskId, task, config)
        : panel.review(taskId, task, config);
  }
}
