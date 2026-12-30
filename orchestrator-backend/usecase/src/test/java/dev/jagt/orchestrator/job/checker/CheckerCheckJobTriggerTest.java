package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceEnvironmentBuilder.acceptanceEnvironment;
import static dev.jagt.orchestrator.job.TestAcceptanceRoleBuilder.acceptanceRole;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerCheckJobTriggerTest {

  private CheckerCheckWorldModel world;

  @BeforeEach
  void acceptanceOn(@TempDir Path root) {
    world = new CheckerCheckWorldModel(root);
  }

  @Test
  void opensWithNoEnvironmentNamedWhereTheRolesTriggerOmitsEnvironmentNamed() {
    Path role = acceptanceRole().withTrigger("deployed, pipelines-green").build(world.root());

    world.run(role, askedDeploy().build());

    verify(world.reader()).check(any(), any(), any(), any(), anyInt());
  }

  @Test
  void opensNothingWithNoEnvironmentNamedWhereTheRolesTriggerNamesIt() {
    Path role = acceptanceRole().build(world.root());

    world.run(role, askedDeploy().build());

    verify(world.reader(), never()).check(any(), any(), any(), any(), anyInt());
  }

  @Test
  void opensOnTaskNoLongerOpenWhereTheRolesTriggerOmitsTrackerOpen() {
    Path role = acceptanceRole().build(world.root());
    acceptanceEnvironment().build(world.root());

    world.run(role, askedDeploy().withStatus(TaskStatus.DONE).build());

    verify(world.reader()).check(any(), any(), any(), any(), anyInt());
  }
}
