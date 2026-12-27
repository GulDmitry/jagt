package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestJudgementBuilder.judgement;
import static dev.jagt.orchestrator.e2e.TestNewTaskBuilder.newTask;
import static org.mockito.Mockito.doReturn;

import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.TaskProvisioning;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.Getter;
import org.springframework.context.ApplicationContext;

@Getter
public final class MasterWorldModel {

  static final String TASK = "ABC-7";

  private final UserNotifier userNotifier;
  private final TaskProvisioning provisioning;
  private final FlowHarness flow;
  private final CodeHost codeHost;

  MasterWorldModel(ApplicationContext context, Path workspace, int port) {
    userNotifier = context.getBean(UserNotifier.class);
    provisioning = context.getBean(TaskProvisioning.class);
    codeHost = context.getBean(CodeHost.class);
    flow = FlowHarness.forTask(context, workspace, TASK, port);
  }

  void leavesNothingBehind() {
    flow.leaveNothingBehind();
  }

  void theTaskHoldsItsFirstRound() throws IOException, InterruptedException {
    ConfigWorldModel.writeConfig(
        flow.paths().configFile(),
        flow.paths().repo(),
        MasterModeCase.rounds().findFirst().orElseThrow());
    provisioning.initializeTask(newTask().build());
    Files.writeString(flow.paths().worktree().resolve("widget.txt"), "fixed\n");
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "widget fixed\n");
  }

  void theMasterShippedTheRoundAndItsRequestIsUp() throws IOException, InterruptedException {
    theTaskHoldsItsFirstRound();
    ConfigWorldModel.writeConfig(
        flow.paths().configFile(),
        flow.paths().repo(),
        MasterModeCase.deploys().findFirst().orElseThrow());
    flow.reviewer().judges(judgement().build());
    flow.agent().agentReports("REVIEW_PENDING", "widget fixed", "");
    flow.awaits().awaitRun("master-review");
    flow.awaits().awaitTask(reached -> reached.standing().status() == TaskStatus.SHIPPING);
    flow.agent().pushesTheRoundAndReportsItsRequest();
  }

  void theSessionWasHandedTheConflict() throws IOException, InterruptedException {
    HostThreadsWorldModel.theHostReads(codeHost, flow.paths().request(), List.of(), List.of());
    theMasterShippedTheRoundAndItsRequestIsUp();
    RepositoryWorldModel.commitOnDeployBranch(
        flow.paths().repo(), "widget.txt", "someone else's line\n");
    flow.agent().act("sweep");
    flow.awaits().awaitRun("reconcile");
    flow.awaits().awaitRun("master-deploy");
    flow.awaits().awaitTask(task -> task.standing().status() == TaskStatus.DEPLOY_CONFLICT);
    flow.awaits().awaitRun("deploy-conflict");
    flow.awaits().awaitTold("did not deploy");
  }

  void theTaskHoldsItsFirstRoundAndItsVerificationFails() throws IOException, InterruptedException {
    ConfigWorldModel.writeConfig(
        flow.paths().configFile(),
        flow.paths().repo(),
        MasterModeCase.rounds().findFirst().orElseThrow());
    ConfigWorldModel.failVerificationWith(
        flow.paths().configFile(), "echo widget broken >&2; exit 1");
    flow.reviewer().judges(judgement().build());
    provisioning.initializeTask(newTask().build());
    Files.writeString(flow.paths().worktree().resolve("widget.txt"), "fixed\n");
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "widget fixed\n");
  }

  void configuredFor(MasterModeCase master) throws IOException {
    ConfigWorldModel.writeConfig(flow.paths().configFile(), flow.paths().repo(), master);
  }

  void opensTheTask() throws IOException, InterruptedException {
    provisioning.initializeTask(newTask().build());
  }

  void advancesTheClock(Clock clock) {
    Instant later = clock.instant().plus(Duration.ofMinutes(2));
    doReturn(later).when(clock).instant();
    doReturn(later.toEpochMilli()).when(clock).millis();
  }

  TaskStatus settledStatus(MasterModeCase master) {
    return flow.awaits().settled(master).standing().status();
  }

  boolean masterRead() {
    return flow.reviewer().asked();
  }

  String sessionBriefing() throws IOException {
    return flow.awaits().taskContext();
  }
}
