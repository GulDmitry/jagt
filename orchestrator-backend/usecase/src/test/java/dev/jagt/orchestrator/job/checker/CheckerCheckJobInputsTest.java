package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceEnvironmentBuilder.acceptanceEnvironment;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerCheckJobInputsTest {

  private CheckerCheckWorldModel world;

  @BeforeEach
  void acceptanceOn(@TempDir Path root) {
    world = new CheckerCheckWorldModel(root);
  }

  @Test
  void stopsOnReadEndedStopNamingTheTicketWhereNoTextCameOfIt() {
    acceptanceEnvironment().build(world.root());
    world.ticketText(Optional.empty());
    TaskState task = askedDeploy().withTicketUrl("https://t.example/ABC-42").build();

    world.run(task);

    verify(world.outcomes()).unread("ABC-42", "ticket");
    verify(world.reader(), never()).check(any(), any(), any(), any(), anyInt());
    verify(world.outcomes(), never()).apply(any(), any(), any());
  }

  @Test
  void leavesTheStandingStopAloneWhileTheTicketIsStillMissing() {
    acceptanceEnvironment().build(world.root());
    world.ticketText(Optional.empty());
    TaskState stopped =
        askedDeploy()
            .withTicketUrl("https://t.example/ABC-42")
            .withStop(new TaskStop(TaskStop.Trigger.ACCEPTANCE_UNREAD, 1L, "no ticket"))
            .build();

    world.run(stopped);

    verify(world.outcomes(), never()).unread(any(), any());
    verify(world.outcomes(), never()).inputsRead(any());
    verify(world.reader(), never()).check(any(), any(), any(), any(), anyInt());
  }

  @Test
  void endsTheStopAndChecksOnceTheTicketTextIsThere() {
    acceptanceEnvironment().build(world.root());
    world.ticketText(Optional.of("Sort the list."));
    TaskState stopped =
        askedDeploy()
            .withTicketUrl("https://t.example/ABC-42")
            .withStop(new TaskStop(TaskStop.Trigger.ACCEPTANCE_UNREAD, 1L, "no ticket"))
            .build();

    world.run(stopped);

    verify(world.outcomes()).inputsRead("ABC-42");
    verify(world.reader()).check(any(), any(), any(), any(), anyInt());
  }

  @Test
  void stopsNamingTheDeployWhereTheTaskHasNoWorktree() {
    acceptanceEnvironment().build(world.root());
    TaskState task = askedDeploy().withWorktree(null).build();

    world.run(task);

    verify(world.outcomes()).unread("ABC-42", "deploy");
    verify(world.reader(), never()).check(any(), any(), any(), any(), anyInt());
  }
}
