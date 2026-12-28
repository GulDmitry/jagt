package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.config.role.RoleOptions;
import dev.jagt.orchestrator.flow.CheckerPhase;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.role.RoleSettings;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceDecline;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * Reads the session's no-change reply to an acceptance round back to acceptance: it accepts, or
 * disputes. Once a round and a first dispute are behind, a reply is read once more; a second
 * dispute goes to the human where they keep {@code accept}, and nothing is read after it.
 */
@RequiredArgsConstructor
public class CheckerDeclineJob implements TaskJob {

  private final RoleSettings settings;
  private final CheckerPrompts prompts;
  private final CheckerReads reads;
  private final CheckerRecords records;
  private final CheckerOutcomes outcomes;

  @Override
  public String id() {
    return settings.role().id() + "-decline";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "read the session's answer to an acceptance round that changed nothing back to"
        + " acceptance";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public Watch watch() {
    return Watch.defaults()
        .withStatuses(StageStatuses::checkedWhereItLanded)
        .withStops(StopKind.NONE)
        .withReports(report -> report == AgentReport.NO_CHANGES);
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    RoleOptions acceptance = settings.load();
    String role = settings.role().id();
    CheckerPhase reading = CheckerPhase.of(task, role);
    Optional<CheckerRecords.Entry> asked =
        records.latest(taskId).filter(record -> answered(task, role, record));
    if (asked.isEmpty()
        || !acceptance.enabled()
        || task.placement().worktreePath() == null
        || turnBusy(task, reading)) {
      return JobOutcome.ran();
    }
    String sha = asked.get().sha();
    String rows = task.work().roleOrNone(role).roundRows();
    RoleDefinition.Checking steps = settings.role().checking();
    String step = reading == CheckerPhase.READING ? steps.againStep() : steps.declineStep();
    Answer<AcceptanceDecline> answer =
        reads.decline(
            taskId,
            step,
            asked.get().digest(),
            prompts.decline(
                taskId,
                task.placement().worktreePath(),
                sha,
                acceptance,
                rows,
                String.valueOf(task.standing().message())));
    AcceptanceDecline decline =
        answer.facts().orElse(AcceptanceDecline.failed(sha, answer.failure()));
    AcceptanceEnding ending =
        outcomes.declined(
            taskId,
            decline,
            asked.get().ending() == AcceptanceEnding.DISPUTED,
            settings.config().load().arbiter().kept().contains(MasterRight.ACCEPT.id()));
    records.put(taskId, asked.get().digest(), sha, ending, asked.get().url());
    return JobOutcome.of(answer);
  }

  /** A round or a first dispute of this deploy stands, and the session replied after it was put. */
  private static boolean answered(TaskState task, String role, CheckerRecords.Entry record) {
    return askedInThisDeploy(task, record)
        && task.work().roundOpen(role)
        && unmet(record)
        && task.work().session().reportedAt() > record.at();
  }

  private static boolean askedInThisDeploy(TaskState task, CheckerRecords.Entry record) {
    Deployment deployment = task.work().deployment();
    return deployment != null && record.digest().equals(deployment.askedDigest());
  }

  private static boolean unmet(CheckerRecords.Entry record) {
    return record.ending() == AcceptanceEnding.NOT_MET
        || record.ending() == AcceptanceEnding.DISPUTED;
  }

  private static boolean turnBusy(TaskState task, CheckerPhase reading) {
    return task.work().turnOrNone().open() && reading != CheckerPhase.READING;
  }
}
