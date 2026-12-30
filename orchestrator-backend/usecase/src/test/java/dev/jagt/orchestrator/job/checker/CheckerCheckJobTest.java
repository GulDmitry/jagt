package dev.jagt.orchestrator.job.checker;

import static dev.jagt.orchestrator.job.TestAcceptanceEnvironmentBuilder.acceptanceEnvironment;
import static dev.jagt.orchestrator.job.TestAcceptanceVerdictBuilder.acceptanceVerdict;
import static dev.jagt.orchestrator.job.TestAskedDeployBuilder.askedDeploy;
import static dev.jagt.orchestrator.job.checker.TestAnswerBuilder.answer;
import static dev.jagt.orchestrator.job.checker.TestTaskReducerBuilder.taskReducer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.checker.CheckerReads.CheckedVerdict;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerCheckJobTest {

  private CheckerCheckWorldModel world;

  @BeforeEach
  void acceptanceOn(@TempDir Path root) {
    world = new CheckerCheckWorldModel(root);
  }

  @Test
  void checksNothingWhereAcceptanceIsOff() {
    when(world.config().load()).thenReturn(ConfigFile.defaults());

    world.run(askedDeploy().build());

    verify(world.reader(), never()).check(any(), any(), any(), any(), anyInt());
  }

  @Test
  void waitsForTheDeploysPipelineToBeGreenBeforeItChecks() {
    acceptanceEnvironment().build(world.root());

    world.run(askedDeploy().withAskedDigest(null).build());

    verify(world.reader(), never()).check(any(), any(), any(), any(), anyInt());
  }

  @Test
  void checksDeployOnceThenLeavesItAloneAcrossRestart() {
    acceptanceEnvironment().build(world.root());
    when(world.outcomes().apply(any(), any(), any())).thenReturn(AcceptanceEnding.PASSED);
    world.run(askedDeploy().build());

    world.run(askedDeploy().build());

    verify(world.reader(), times(1)).check(any(), any(), any(), any(), anyInt());
  }

  @Test
  void faultsWithTheCauseTheWorkspaceRequestCouldNotBeMadeWith() {
    when(world.reader().check(any(), any(), any(), any(), anyInt()))
        .thenReturn(new CheckedVerdict(answer().of(acceptanceVerdict().build()), "host down"));
    acceptanceEnvironment().build(world.root());

    JobOutcome outcome = world.run(askedDeploy().build());

    assertThat(outcome).isEqualTo(JobOutcome.faulted("host down"));
  }

  @Test
  void sendsRowNotMetBackToTheSession() {
    var notMet = acceptanceVerdict().notMet("list is sorted", "GET /list unsorted").build();
    when(world.reader().check(any(), any(), any(), any(), anyInt()))
        .thenReturn(new CheckedVerdict(answer().of(notMet), ""));
    acceptanceEnvironment().build(world.root());
    TaskState task = askedDeploy().build();

    world.run(task);

    verify(world.outcomes()).apply(eq("ABC-42"), eq(task), eq(notMet));
  }

  @Test
  void asksTheReadForOneRowPerCriterionTheTicketLists() {
    world.ticketText(Optional.of("## Acceptance criteria\n- it greets\n- it leaves\n"));
    acceptanceEnvironment().build(world.root());

    world.run(askedDeploy().build());

    verify(world.reader()).check(any(), any(), any(), any(), eq(2));
  }

  @Test
  void handsMetVerdictToTheOutcomesToMarkPassed() {
    acceptanceEnvironment().build(world.root());

    world.run(askedDeploy().build());

    verify(world.outcomes()).apply(eq("ABC-42"), any(), eq(acceptanceVerdict().build()));
  }

  @Test
  void runsCheckAgainOnTheSameShaWhereItsTurnWasLeftOpenUnanswered() throws IOException {
    Files.createDirectories(world.root().resolve("roles/acceptance"));
    Files.copy(
        Path.of("../../roles/acceptance/brief.md.dist"),
        world.root().resolve("roles/acceptance/brief.md.dist"));
    acceptanceEnvironment().build(world.root());
    TaskState restarted =
        taskReducer().build().turns().relayed(askedDeploy().build(), "accept", "digest", "", 1);

    world.run(restarted);

    verify(world.reader())
        .check(
            eq("ABC-42"),
            eq("again"),
            eq("digest"),
            argThat(run ->
                run.prompt().contains("The same check on the same sha")
                    && "proj@0123456789abcdef".equals(run.sha())),
            anyInt());
  }
}
