package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.Objects;
import lombok.RequiredArgsConstructor;

/**
 * The line that briefs a checker with the green deploy job of each landed target, read from the
 * code host. Where the host reports none the line is blank; where it cannot say, the line says
 * unknown.
 */
@RequiredArgsConstructor
public class CheckerDeployJobs {

  private final CodeHost codeHost;

  public String briefOf(TaskState task, Deployment deployment) {
    StringBuilder brief = new StringBuilder();
    for (Deployment.Target target : deployment.landedTargets()) {
      task.placement()
          .repo(target.project())
          .map(TaskRepo::remoteUrl)
          .filter(remoteUrl -> remoteUrl != null && !remoteUrl.isBlank())
          .ifPresent(remoteUrl -> brief.append(line(target, read(target, remoteUrl))));
    }
    return brief.toString();
  }

  private Reading<DeployJob> read(Deployment.Target target, String remoteUrl) {
    return codeHost.deployJobOn(target.project(), remoteUrl, Objects.requireNonNull(target.tip()));
  }

  private static String line(Deployment.Target target, Reading<DeployJob> read) {
    return switch (read) {
      case Reading.Read<DeployJob>(DeployJob job) ->
          "\nDeploy job: "
              + job.name().value()
              + " (id "
              + job.id()
              + ") is green in "
              + job.pipeline().url()
              + " on commit "
              + job.commit()
              + laterCommitClause(job, target)
              + ".";
      case Reading.Gone<DeployJob> gone -> "";
      case Reading.Unreadable<DeployJob> unreadable -> unknown(target);
      case Reading.Refused<DeployJob> refused -> unknown(target);
      case null -> throw new IllegalStateException("no deploy job read");
    };
  }

  private static String laterCommitClause(DeployJob job, Deployment.Target target) {
    return job.commit().equals(target.tip()) ? "" : ", a later commit holding " + target.tip();
  }

  private static String unknown(Deployment.Target target) {
    return "\nDeploy job: unknown for " + target.tip() + "; prove the landing yourself.";
  }
}
