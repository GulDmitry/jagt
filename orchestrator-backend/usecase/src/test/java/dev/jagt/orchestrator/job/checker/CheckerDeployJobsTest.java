package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class CheckerDeployJobsTest {

  private final CodeHost codeHost = mock(CodeHost.class);
  private final CheckerDeployJobs deployJobs = new CheckerDeployJobs(codeHost);
  private final TaskState task = askedDeploy().build();
  private final Deployment deployment = Objects.requireNonNull(task.work().deployment());

  @Test
  void briefNamesNoJobWhereTheHostReportsNone() {
    when(codeHost.deployJobOn(any(), any(), any())).thenReturn(new Reading.Gone<>());

    String brief = deployJobs.briefOf(task, deployment);

    assertThat(brief).isEmpty();
  }

  @Test
  void briefSaysUnknownWhereTheHostCannotBeRead() {
    when(codeHost.deployJobOn(any(), any(), any()))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    String brief = deployJobs.briefOf(task, deployment);

    assertThat(brief).contains("Deploy job: unknown for 0123456789abcdef");
  }

  @Test
  void briefNamesTheLaterCommitWhereTheJobRanOnOneHoldingTheTip() {
    DeployJob job =
        new DeployJob(
            new JobName("deploy-prod"),
            42,
            new CommitPipeline("success", "https://git.example.invalid/shop/web/-/pipelines/31"),
            "bbbb222");
    when(codeHost.deployJobOn(any(), any(), any())).thenReturn(new Reading.Read<>(job));

    String brief = deployJobs.briefOf(task, deployment);

    assertThat(brief)
        .isEqualTo(
            "\nDeploy job: deploy-prod (id 42) is green in"
                + " https://git.example.invalid/shop/web/-/pipelines/31"
                + " on commit bbbb222, a later commit holding 0123456789abcdef.");
  }

  @Test
  void briefNamesNoLaterCommitWhereTheJobRanOnTheTipItself() {
    DeployJob job =
        new DeployJob(
            new JobName("deploy-prod"),
            42,
            new CommitPipeline("success", "https://git.example.invalid/shop/web/-/pipelines/31"),
            "0123456789abcdef");
    when(codeHost.deployJobOn(any(), any(), any())).thenReturn(new Reading.Read<>(job));

    String brief = deployJobs.briefOf(task, deployment);

    assertThat(brief)
        .isEqualTo(
            "\nDeploy job: deploy-prod (id 42) is green in"
                + " https://git.example.invalid/shop/web/-/pipelines/31"
                + " on commit 0123456789abcdef.");
  }

  @Test
  void briefReadsOnlyLandedTargetsWhoseRepositoryHasRemote() {
    when(codeHost.deployJobOn(any(), any(), any()))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));
    TaskState mixed =
        TaskStateBuilder.of("web", "/wt", TaskStatus.DEPLOYED)
            .repos(
                List.of(
                    TaskRepo.of("web", "/wt").withRemoteUrl("git@host:acme/web.git"),
                    TaskRepo.of("api", "/wt-api").withRemoteUrl(" "),
                    TaskRepo.of("db", "/wt-db").withRemoteUrl("git@host:acme/db.git")))
            .build();
    Deployment targets =
        new Deployment(
            1,
            List.of(
                Deployment.Target.of("web", "dev").withMerge("bbbb222"),
                Deployment.Target.of("api", "dev").withMerge("aaaa111"),
                Deployment.Target.of("db", "dev")),
            1,
            "digest");

    String brief = deployJobs.briefOf(mixed, targets);

    assertThat(brief).isEqualTo("\nDeploy job: unknown for bbbb222; prove the landing yourself.");
  }
}
