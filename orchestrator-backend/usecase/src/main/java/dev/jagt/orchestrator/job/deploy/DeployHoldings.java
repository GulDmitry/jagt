package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * The one reader of the pipelines holding a deploy commit: its own, and the newest finished one on
 * the deploy branch that contains it. A deploy's verdict is derived over both, here alone.
 */
@RequiredArgsConstructor
final class DeployHoldings {

  private final CodeHost codeHost;

  /**
   * The pipeline that stands for {@code landed}'s commit: its own, unless that one is red and a
   * later green one holds the commit.
   */
  Reading<CommitPipeline> standing(Deployment.Target landed, String remoteUrl) {
    Reading<CommitPipeline> own =
        codeHost.onCommit(landed.project(), remoteUrl, Objects.requireNonNull(landed.tip()));
    boolean red =
        own instanceof Reading.Read<CommitPipeline> read
            && Pipeline.of(read.value().status()) == Pipeline.RED;
    return red && laterGreen(landed, remoteUrl)
        ? new Reading.Read<>(CommitPipeline.succeeded())
        : own;
  }

  /**
   * Whether a red-pipeline conflict on {@code held} ends: a later green pipeline holds its commit,
   * or the task no longer holds the repository.
   */
  boolean disproved(TaskState task, Deployment.Target held) {
    Optional<TaskRepo> repo = task.placement().repo(held.project());
    if (repo.isEmpty()) {
      return true;
    }
    String remoteUrl = repo.get().remoteUrl();
    return held.landed()
        && remoteUrl != null
        && !remoteUrl.isBlank()
        && laterGreen(held, remoteUrl);
  }

  private boolean laterGreen(Deployment.Target landed, String remoteUrl) {
    return codeHost.onBranchSince(
                landed.project(),
                remoteUrl,
                landed.deployBranch(),
                Objects.requireNonNull(landed.tip()))
            instanceof Reading.Read<CommitPipeline> read
        && read.value().hosted()
        && Pipeline.of(read.value().status()) == Pipeline.GREEN;
  }
}
