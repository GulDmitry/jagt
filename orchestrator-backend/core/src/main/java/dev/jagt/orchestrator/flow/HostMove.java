package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.task.observe.ProjectName;
import java.util.List;
import java.util.Map;

/** What a read of the host, git or the infrastructure says of a task's requests and checks. */
public sealed interface HostMove extends TaskMove {

  /**
   * What a repository leaving does to a deploy standing in conflict: nothing, the task lands on the
   * others, or the task stays handed back with later repositories still unpushed, or, with nothing
   * landed, the task goes back to where {@code deploy} is offered.
   */
  enum ConflictDrop {
    NONE,
    LANDS,
    HOLDS,
    RETURNS
  }

  /**
   * A report's request links: one per repository, or the one {@code url} on the primary where
   * {@code byProject} is empty. {@code relinks} where a repository's record then differs, {@code
   * opens} where the requests then stand open.
   */
  record RequestLinked(
      Map<String, String> byProject, String url, boolean newRound, boolean relinks, boolean opens)
      implements HostMove, TaskMove.Resolvable {}

  /**
   * What git found of whether a repository's request is merged into its target; {@code completes}
   * where every repository's request is then merged.
   */
  record MergedByGit(Generation readAt, ProjectName project, boolean merged, boolean completes)
      implements TaskMove.Observed, HostMove, TaskMove.Resolvable {}

  /**
   * The host's word that a repository's request is merged; {@code completes} as in {@link
   * MergedByGit}.
   */
  record MergedByHost(Generation readAt, ProjectName project, boolean completes)
      implements TaskMove.Observed, HostMove, TaskMove.Resolvable {}

  /**
   * The newest commit a read saw pushed; {@code moved} where it is not the head the task already
   * had, {@code staleReads} where the checks it read are then not of the head, {@code unarmed}
   * where the infra region stands once an armed re-run is gone.
   */
  record HeadSeen(
      Generation readAt, PushedTips tip, boolean moved, boolean staleReads, InfraPhase unarmed)
      implements TaskMove.Observed, HostMove, TaskMove.Resolvable {}

  /**
   * What a read listed of the checks on {@code tip}, {@code onHead} where that is the head the task
   * has seen; {@code failing} names the jobs that failed, none where none was read. No status reads
   * it: it is the record's.
   */
  record ChecksRead(
      Generation readAt, Pipeline hostStatus, PushedTips tip, boolean onHead, List<JobName> failing)
      implements TaskMove.Observed, HostMove, TaskMove.Resolvable {

    public ChecksRead {
      failing = failing == null ? List.of() : List.copyOf(failing);
    }
  }

  /** A round that could not list the checks. */
  record ChecksUnread(Generation readAt, dev.jagt.orchestrator.task.deploy.ChecksUnread read)
      implements TaskMove.Observed, HostMove {}

  /** What the host said of the approval. */
  record ApprovalRead(Generation readAt, boolean approved) implements TaskMove.Observed, HostMove {}

  /** A re-run armed for a pipeline that died on infrastructure. */
  record InfraArmed(InfraRetry retry) implements HostMove {}

  /**
   * The armed re-run forgotten, and the sent ones too where {@code all}; {@code unarmed} as in
   * {@link HeadSeen}.
   */
  record InfraCleared(boolean all, InfraPhase unarmed) implements HostMove, TaskMove.Resolvable {}

  /** The re-run sent. */
  record InfraSent(InfraRetry retry) implements HostMove {}
}
