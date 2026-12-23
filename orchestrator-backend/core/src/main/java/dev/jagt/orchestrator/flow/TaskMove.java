package dev.jagt.orchestrator.flow;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** What can happen to a task's status, named by the door it came through. */
@JsonTypeInfo(use = JsonTypeInfo.Id.SIMPLE_NAME, property = "type")
public sealed interface TaskMove
    permits TaskMove.Observed,
        TaskMove.Asked,
        TaskMove.Checked,
        TaskMove.Ticked,
        TaskMove.Verified,
        TaskMove.StopSet,
        TaskMove.Escalated,
        TaskMove.StopEnded,
        TaskMove.RequestReplaced,
        TaskMove.PlanAsked,
        TaskMove.Autoplanned,
        TaskMove.Stamped,
        TaskMove.Relayed,
        TaskMove.TurnClosed,
        TaskMove.TurnRestored,
        TaskMove.DeployStepped,
        TaskMove.SessionStartedOver,
        TaskMove.GitTrusted,
        TaskMove.GitChanged,
        TaskMove.GitRepoJoined,
        TaskMove.RepoAsked,
        TaskMove.RepoUnasked,
        TaskMove.RepoAttached,
        TaskMove.Placed,
        TaskMove.StopTriaged,
        TaskMove.Told,
        TaskMove.ToldPoint,
        TaskMove.Untold,
        TaskMove.ThreadsRead,
        TaskMove.HolderFirst,
        TaskMove.TrustNarrowed,
        TaskMove.Resolvable,
        TaskMove.Bookkeeping,
        HostMove {

  /** A move carrying flags only the record can say, filled in by {@code Resolving}. */
  sealed interface Resolvable extends TaskMove
      permits HostMove.HeadSeen,
          HostMove.RequestLinked,
          HostMove.MergedByGit,
          HostMove.MergedByHost,
          HostMove.InfraCleared,
          HostMove.ChecksRead,
          TaskMove.RepoLeft,
          TaskMove.MasterNoted,
          TaskMove.Checked.Passed,
          TaskMove.Checked.RoundSent {}

  /** A fact read from outside the task, landing only on the generation it was taken at. */
  sealed interface Observed extends TaskMove
      permits Signed,
          HostMove.MergedByGit,
          HostMove.MergedByHost,
          HostMove.HeadSeen,
          HostMove.ChecksRead,
          HostMove.ChecksUnread,
          HostMove.ApprovalRead {

    Generation readAt();
  }

  /**
   * A claim a session makes or a press a human or the Master makes: one without a class is refused.
   */
  sealed interface Asked extends TaskMove {}

  record Ran(TaskAction action, Outcome.Kind outcome) implements Asked {}

  /**
   * Whether a human may run {@code action} now; no edge on it changes a state or emits an effect.
   */
  record Offers(TaskAction action) implements Asked {}

  record Reported(TaskStatus status, boolean verificationOwed) implements Asked {}

  /** A note on what the Master left; {@code after} is where the master region then stands. */
  record MasterNoted(MasterNote note, MasterPhase after) implements Resolvable {}

  /** What a checker did to the deploy; only the region of the role it names takes it. */
  sealed interface Checked extends TaskMove {

    String role();

    /** A session's no_changes answering the role's round: the deployed change stays as it was. */
    record RoundDeclined(String role, AgentReport means, TaskStatus reported) implements Checked {}

    /** The role's read of a step ended; {@code holds} where the turn it opened still stands. */
    record ReadEnded(String role, boolean holds) implements Checked {}

    /**
     * The role passed the deploy standing at {@code sha}; {@code standing} where its region then
     * reads a pass.
     */
    record Passed(String role, String sha, boolean standing) implements Checked, Resolvable {}

    /**
     * The role sent a round on the deploy asked on {@code digest}, carrying {@code rows}; {@code
     * opens} where that is the deploy's.
     */
    record RoundSent(String role, String digest, String rows, boolean opens)
        implements Checked, Resolvable {}
  }

  /**
   * The stored facts read whole; {@code greenOnHead} or {@code redOnHead} where the checks read so
   * on the newest commit seen pushed, {@code resolved} where the last listed read counted no
   * unresolved thread, {@code redOnDeploy} where the deploy is held by red pipelines alone, {@code
   * liveDeploy} where a merge it recorded is not reverted.
   */
  record Ticked(
      boolean greenOnHead,
      boolean redOnHead,
      boolean resolved,
      boolean redOnDeploy,
      boolean unshipped,
      boolean liveDeploy)
      implements TaskMove {}

  record Verified(boolean passed) implements TaskMove {}

  record StopSet(TaskStop stop) implements TaskMove {}

  record Lifted() implements Asked {}

  record Escalated() implements TaskMove {}

  record StopEnded(TaskStop.Trigger.Ends ends) implements TaskMove {}

  /** A request written that leaves out one the stop was counted on. */
  record RequestReplaced() implements TaskMove {}

  record PlanAsked(boolean planMode) implements TaskMove {}

  record PlanApproved() implements Asked {}

  /** {@code outside}: an outside system opened the task, so the gate is jagt's. */
  record NoPlanDeclared(boolean outside) implements Asked {}

  /** Whether a press may approve the plan; no edge on it changes a state or emits an effect. */
  record ApprovalAsked(boolean outside, boolean human, boolean sound) implements Asked {}

  record Autoplanned() implements TaskMove {}

  /**
   * A session's report meaning {@code means}; a status that holds its line keeps a report that is
   * not a question.
   */
  record Said(AgentReport means) implements Asked {}

  /** A verb's stamp meaning {@code means}, set whatever the status. */
  record Stamped(AgentReport means) implements TaskMove {}

  /**
   * A relay handing the turn over; {@code answered} fingerprints what the session had last
   * reported.
   */
  record Relayed(String step, String digest, String answered) implements TaskMove {}

  /** A report, or a refusal, closing the turn it answers. */
  record TurnClosed() implements TaskMove {}

  /** A relay that failed to send, put back to the turn it found. */
  record TurnRestored(Turn before) implements TaskMove {}

  record DeployStepped(DeployStep step) implements TaskMove {}

  record Signed(Generation readAt, SessionSign sign) implements Observed {}

  /** A session started over: nothing the old one signed speaks for the new one. */
  record SessionStartedOver() implements TaskMove {}

  /** The git state a human adopted, or a first check found and took as it stands. */
  record GitTrusted(GitTrust trust) implements TaskMove {}

  /** A check found git obeying something other than what was trusted. */
  record GitChanged(String changed) implements TaskMove {}

  /** An added repository's entries joining what was trusted. */
  record GitRepoJoined(GitTrust added) implements TaskMove {}

  /** A report naming the repository the session needs. */
  record RepoAsked(String project) implements TaskMove {}

  /** A report that needs no repository. */
  record RepoUnasked() implements TaskMove {}

  /** The read a stop got, written on the stop keyed {@code key}. */
  record StopTriaged(String key, StopTriage read) implements TaskMove {}

  /** {@code kind} told once for {@code key}. */
  record Told(ToldOnce.Kind kind, String key) implements TaskMove {}

  /** The point {@code pointId} told once for {@code key}. */
  record ToldPoint(String pointId, String key) implements TaskMove {}

  /** Each of {@code kinds} told no more. */
  record Untold(List<ToldOnce.Kind> kinds) implements TaskMove {}

  /** The unresolved threads a listed read counted. */
  record ThreadsRead(int unresolved) implements TaskMove {}

  /** The first repository holding a request made the primary. */
  record HolderFirst() implements TaskMove {}

  /** The trusted git entries only a repository that left held, taken out. */
  record TrustNarrowed(Set<String> entries) implements TaskMove {}

  /** What jagt keeps on a task about its own work: no region stands on it, no edge takes it. */
  sealed interface Bookkeeping extends TaskMove {}

  /** {@code value} kept under the step {@code step}. */
  record Marked(String step, String value) implements Bookkeeping {}

  /** The mark of {@code step} taken out. */
  record Unmarked(String step) implements Bookkeeping {}

  /** The digest of the tree the last ship pressed on. */
  record ShipTreeKept(String digest) implements Bookkeeping {}

  /** A tool call refused {@code times} times, for {@code kind}. */
  record Refused(RefusalKind kind, int times) implements Bookkeeping {}

  /** Tokens an assistant call spent for the task. */
  record UsageCharged(TokenUsage usage) implements Bookkeeping {}

  /** What the session log {@code log} spent past {@code from}, counted once. */
  record SpendCounted(String log, long from, TokenUsage usage, long mark) implements Bookkeeping {}

  /** The human waits brought in line with {@code holder}, read at {@code now}. */
  record WaitsNoted(Turn.Holder holder, boolean judged, long now) implements Bookkeeping {}

  /** A review round read unread for {@code cause}, added to the trail. */
  record UnreadNoted(Observation.Cause cause) implements Bookkeeping {}

  /** The unread reads of the round, once a read has come whole. */
  record UnreadCleared() implements Bookkeeping {}

  /** The count of fresh starts, and when the last one was taken. */
  record FreshStartsSet(int count, long at) implements Bookkeeping {}

  /** A stop the task owes, written once the stop itself can be. */
  record StopOwed(TaskStop stop) implements Bookkeeping {}

  /** The branch the task's ship targets. */
  record BaseBranchSet(String branch) implements Bookkeeping {}

  /** What the probes of the gate found. */
  record ProbesRecorded(List<Probe> probes) implements Bookkeeping {}

  /** Names the checks could not verify, added to those already kept. */
  record UnverifiedAdded(List<String> names) implements Bookkeeping {}

  /** When the round was last polled. */
  record PolledAt(long at) implements Bookkeeping {}

  /** A repository added to the task, which ends any request. */
  record RepoAttached(TaskRepo repo) implements TaskMove {}

  /**
   * The repositories an approved plan named, which a task with none now holds, its base branch
   * override kept.
   */
  record Placed(List<TaskRepo> repos, @Nullable String baseBranch) implements TaskMove {}

  /**
   * A repository whose request the host closed unmerged, taken out of the task; {@code after} is
   * where the request region then stands, {@code drop} what it was to the deploy standing in
   * conflict.
   */
  record RepoLeft(String project, RequestPhase after, HostMove.ConflictDrop drop)
      implements Resolvable {

    boolean leavesTheRecord() {
      return drop != HostMove.ConflictDrop.NONE;
    }

    boolean landsTheTask() {
      return drop == HostMove.ConflictDrop.LANDS;
    }

    boolean returnsTheTask() {
      return drop == HostMove.ConflictDrop.RETURNS;
    }
  }
}
