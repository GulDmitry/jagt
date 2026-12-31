package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceEnvironmentBuilder.acceptanceEnvironment;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.task.observe.JobName;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerCheckJobDeployJobTest {

  private CheckerCheckWorldModel world;

  @BeforeEach
  void acceptanceOn(@TempDir Path root) {
    world = new CheckerCheckWorldModel(root);
  }

  @Test
  @Tag("scenario:acceptance/a-deploy-job-in-a-later-commit-s-child-pipeline")
  void briefsTheGreenDeployJobOfTheLaterCommitHoldingTheSha() {
    acceptanceEnvironment().build(world.root());
    world.deployJob(
        new DeployJob(
            new JobName("deploy-prod"),
            42,
            new CommitPipeline("success", "https://host.example/p/7"),
            "fedcba9"));

    world.run(askedDeploy().build());

    verify(world.reader())
        .check(
            any(),
            any(),
            any(),
            argThat(
                run -> run.prompt().contains("deploy-prod") && run.prompt().contains("fedcba9")),
            anyInt());
  }
}
