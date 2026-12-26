package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.git.GitShas;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading.Gone;
import dev.jagt.orchestrator.task.observe.Reading.Read;
import dev.jagt.orchestrator.task.observe.Reading.Refused;
import dev.jagt.orchestrator.task.observe.Reading.Unreadable;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Whether a deploy stands: the host's pipeline on each commit it pushed, read by jagt. Anything but
 * green keeps the deploy open; red the code owns is the one verdict that hands it back.
 */
@Slf4j
@Component
public class DeployPipelines {

  /**
   * How long after the push a host listing no pipeline for a commit still counts as one about to
   * come.
   */
  public static final Duration NO_PIPELINE_AFTER = Duration.ofMinutes(10);

  private final DeployHoldings holdings;
  private final RedCauses causes;
  private final Clock clock;
  private final DeployRedHandling reds;

  public DeployPipelines(
      CodeHost codeHost,
      RedCauses causes,
      DeployFixWorktrees fixes,
      Clock clock,
      DeployReports reports) {
    this.holdings = new DeployHoldings(codeHost);
    this.causes = causes;
    this.clock = clock;
    this.reds = new DeployRedHandling(causes, fixes, reports);
  }

  /**
   * Whether a pipeline on each held repository's deploy branch, newer than the red one and
   * containing its commit, is green, or the task no longer holds it. Anything else, unread
   * included, leaves the conflict standing; nothing is re-run or opened.
   */
  public boolean redConflictDisproved(TaskState task) {
    Deployment deployment = task.work().deployment();
    return deployment != null
        && deployment.heldByRedPipeline()
        && deployment.targets().stream()
            .filter(Deployment.Target::conflicted)
            .allMatch(target -> holdings.disproved(task, target));
  }

  /** The first red the code owns, else the first repository still open, else green. */
  public Reading read(String taskId, TaskState task) {
    @Nullable Reading open = null;
    List<String> bare = new ArrayList<>();
    for (Deployment.Target landed : task.work().deploymentOrNone().landedTargets()) {
      Reading one = read(taskId, task, landed);
      if (one.kind() == Kind.RED) {
        return one;
      }
      open = stillOpen(open, one);
      bare.addAll(one.bare());
    }
    if (open != null) {
      return open;
    }
    causes.deployStands(taskId);
    return new Reading(Kind.GREEN, "", "", "", List.copyOf(bare));
  }

  private Reading read(String taskId, TaskState task, Deployment.Target landed) {
    String commit = Objects.requireNonNull(landed.tip());
    String project = landed.project();
    String remoteUrl = task.placement().repo(project).map(TaskRepo::remoteUrl).orElse("");
    String label = project + " " + GitShas.shortSha(commit);
    String at = label + ": pipeline ";
    if (remoteUrl.isBlank()) {
      return withoutPipeline(taskId, label, "no remote recorded");
    }
    return switch (holdings.standing(landed, remoteUrl)) {
      case Read<CommitPipeline> read -> pipelineRead(taskId, task, landed, label, at, read.value());
      case Refused<CommitPipeline> refused -> unreached(at, project, refused.words());
      case Unreadable<CommitPipeline> unreadable
          when unreadable.cause() == Observation.Cause.UNREACHED ->
          unreached(at, project, unreadable.words());
      case Unreadable<CommitPipeline> unreadable -> unread(at, project, commit, unreadable.words());
      case null -> throw new IllegalStateException("pipeline read");
      case Gone<CommitPipeline> gone -> unread(at, project, commit, gone.words());
    };
  }

  private Reading pipelineRead(
      String taskId,
      TaskState task,
      Deployment.Target landed,
      String label,
      String at,
      CommitPipeline pipeline) {
    if (!pipeline.hosted()) {
      return withoutPipeline(taskId, label, "no code-host address");
    }
    return switch (Pipeline.of(pipeline.status())) {
      case GREEN -> Reading.green();
      case RED -> reds.red(taskId, task, landed, label, at, pipeline.url());
      case RUNNING -> Reading.waiting(at + "running");
      case NONE -> none(taskId, landed, label, at);
      case UNKNOWN -> Reading.waiting(at + "state unknown");
    };
  }

  private static Reading unreached(String at, String project, String words) {
    return new Reading(Kind.UNREACHED, at + words, project, "", List.of());
  }

  private static Reading unread(String at, String project, String commit, String words) {
    log.atWarn()
        .setMessage("deploy pipeline unreadable")
        .addKeyValue("project", project)
        .addKeyValue("commit", GitShas.shortSha(commit))
        .addKeyValue("cause", words)
        .addKeyValue("effect", "the deploy stays open")
        .log();
    return new Reading(Kind.UNREAD, at + words, project, "", List.of());
  }

  /** The first repository still open, by {@link Kind} order. */
  private static @Nullable Reading stillOpen(@Nullable Reading open, Reading one) {
    if (one.kind() == Kind.GREEN) {
      return open;
    }
    return open == null || one.kind().compareTo(open.kind()) > 0 ? one : open;
  }

  private Reading none(String taskId, Deployment.Target landed, String label, String at) {
    if (landed.isBare()) {
      return Reading.bare(landed.project());
    }
    if (clock.millis() - landed.landing().pushedAt() < NO_PIPELINE_AFTER.toMillis()) {
      return Reading.waiting(at + "not started");
    }
    withoutPipeline(
        taskId, label, "the host listed none after " + NO_PIPELINE_AFTER.toMinutes() + " min");
    return Reading.bare(landed.project());
  }

  /**
   * The one way a deploy settles with no pipeline behind it: none can come, so none is waited for.
   */
  private Reading withoutPipeline(String taskId, String label, String why) {
    log.atInfo()
        .setMessage("deploy settled without a pipeline")
        .addKeyValue("task", taskId)
        .addKeyValue("commit", label)
        .addKeyValue("cause", why)
        .log();
    return Reading.green();
  }

  /**
   * Declared in the order a read still open outranks another: a read that reached the host and
   * failed outranks one that never reached it.
   */
  public enum Kind {
    GREEN,
    WAITING,
    UNREACHED,
    UNREAD,
    UNOPENED,
    RED
  }

  /**
   * {@code said} names the repository, the commit and what the pipeline did; {@code url} is the
   * pipeline's, blank where none ran; {@code bare}, the repositories green only because the host
   * listed no pipeline in time.
   */
  public record Reading(Kind kind, String said, String project, String url, List<String> bare) {

    /** A red whose deploy worktree could not be opened faults the run; any other read is a run. */
    JobOutcome outcome() {
      return kind == Kind.UNOPENED ? JobOutcome.faulted(said) : JobOutcome.ran();
    }

    static Reading green() {
      return new Reading(Kind.GREEN, "", "", "", List.of());
    }

    static Reading bare(String project) {
      return new Reading(Kind.GREEN, "", "", "", List.of(project));
    }

    static Reading waiting(String said) {
      return new Reading(Kind.WAITING, said, "", "", List.of());
    }
  }
}
