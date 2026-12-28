package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.task.observe.ProjectName;
import java.util.List;
import java.util.Map;

/** What a read of the host said of a task's requests, checks and approval. */
public final class HostMoves {

  private final Reduction engine;

  HostMoves(Reduction engine) {
    this.engine = engine;
  }

  /**
   * {@code task} with the requests a report linked, a new round where it is one; the links are
   * stamped {@code now}.
   */
  public TaskState requestLinked(
      TaskState task, Map<String, String> byProject, String url, boolean newRound, long now) {
    return engine.step(
        task,
        Resolving.resolved(
            task, new HostMove.RequestLinked(byProject, url, newRound, false, false)),
        now);
  }

  /**
   * {@code task} with what git found of {@code project}'s request: merged into its target or not.
   */
  public TaskState mergedByGit(TaskState task, String project, boolean merged) {
    return engine.step(
        task,
        Resolving.resolved(
            task,
            new HostMove.MergedByGit(
                Resolving.round(task), new ProjectName(project), merged, false)));
  }

  /**
   * {@code task} whose host said {@code project}'s request is merged, a word git's later reads do
   * not take back.
   */
  public TaskState mergedByHost(TaskState task, String project) {
    return engine.step(
        task,
        Resolving.resolved(
            task,
            new HostMove.MergedByHost(Resolving.round(task), new ProjectName(project), false)));
  }

  /** {@code task} that has seen {@code tip} pushed, where it is not the head it already had. */
  public TaskState headSeen(TaskState task, PushedTips tip) {
    return engine.step(
        task,
        Resolving.resolved(
            task, new HostMove.HeadSeen(Resolving.head(task), tip, false, false, InfraPhase.NONE)));
  }

  /**
   * {@code task} with the checks a read listed on {@code tip}, which ends any older round's failure
   * to read them; {@code failing} names the checks that failed, none where none was read.
   */
  public TaskState checksRead(
      TaskState task, Pipeline hostStatus, PushedTips tip, List<JobName> failing) {
    return HostReadBeat.listed(
        engine.step(
            task,
            Resolving.resolved(
                task,
                new HostMove.ChecksRead(Resolving.head(task), hostStatus, tip, false, failing))));
  }

  /**
   * {@code task} with a round that could not read the checks: the last verdict stands, marked as
   * not this round's.
   */
  public TaskState checksUnread(TaskState task, ChecksUnread read) {
    return HostReadBeat.unread(
        engine.step(task, new HostMove.ChecksUnread(Resolving.head(task), read)), read.at());
  }

  /** {@code task} with the unresolved threads a listed read counted. */
  public TaskState threadsRead(TaskState task, int unresolved) {
    return engine.step(task, new TaskMove.ThreadsRead(unresolved));
  }

  /** {@code task} with the approval the host last said. */
  public TaskState approvalRead(TaskState task, boolean approved) {
    return engine.step(task, new HostMove.ApprovalRead(Resolving.head(task), approved));
  }
}
