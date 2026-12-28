package dev.jagt.orchestrator.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Clock;
import java.util.Objects;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = Clock.class)
final class MasterVerificationFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final MasterWorldModel world;

  @Autowired
  MasterVerificationFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new MasterWorldModel(context, workspace(context), port);
  }

  @BeforeEach
  void theTaskHoldsItsFirstRoundAndItsVerificationFails() throws IOException, InterruptedException {
    world.theTaskHoldsItsFirstRoundAndItsVerificationFails();
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @Test
  void sendsRedVerificationBackToTheSession() throws Exception {
    FlowHarness flow = world.getFlow();
    flow.agent().agentReports("REVIEW_PENDING", "VERIFYING", "widget fixed", "");
    flow.awaits().awaitRun("verify");

    flow.awaits().awaitTold("jagt ran this project's verification command and it failed");
    assertThat(
            flow.awaits()
                .awaitTask(task -> task.standing().status() == TaskStatus.IN_PROGRESS)
                .standing()
                .history())
        .extracting(StatusChange::status)
        .contains(TaskStatus.VERIFYING)
        .doesNotContain(TaskStatus.REVIEW_PENDING);
    assertThat(flow.awaits().taskContext())
        .contains("[proj] `sh -c echo widget broken >&2; exit 1` exited 1\nwidget broken");
    assertThat(flow.reviewer().asked()).isFalse();
  }

  @Test
  void stopsTaskHandedBackOnTheTreeItsVerificationFailedOn() throws Exception {
    FlowHarness flow = world.getFlow();
    flow.agent().agentReports("REVIEW_PENDING", "VERIFYING", "widget fixed", "");
    flow.awaits().awaitRun("verify");
    flow.awaits().awaitVerificationSentBack();
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "widget fixed again\n");

    flow.agent().agentReports("REVIEW_PENDING", "VERIFYING", "widget fixed again", "");
    flow.awaits().awaitRun("verify");

    flow.awaits().awaitMasterStop();
    assertThat(
            Objects.requireNonNull(
                    flow.awaits()
                        .awaitTask(taskState ->
                            taskState.work().stopped()
                                && Objects.requireNonNull(taskState.work().stop()).trigger()
                                    == TaskStop.Trigger.UNOWNED)
                        .work()
                        .stop())
                .evidence())
        .contains("keeps no lift");
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.VERIFYING);
    assertThat(flow.reviewer().reviewerPrompts())
        .singleElement()
        .asString()
        .contains("which jagt stopped because it suspects a loop");
  }

  @Test
  void stopsTaskWhoseVerificationRoundIsSentBackPastTheCeiling() throws Exception {
    FlowHarness flow = world.getFlow();
    ConfigWorldModel.stopRoundsOfOneStepAfter(flow.paths().configFile(), 1);
    flow.agent().agentReports("REVIEW_PENDING", "VERIFYING", "widget fixed", "");
    flow.awaits().awaitRun("verify");
    flow.awaits().awaitVerificationSentBack();
    Files.writeString(flow.paths().worktree().resolve("README.md"), "e2e fixture, edited\n");
    Files.writeString(
        flow.paths().worktree().resolve("task_notes.md"), "widget fixed another way\n");

    flow.agent().agentReports("REVIEW_PENDING", "VERIFYING", "widget fixed another way", "");
    flow.awaits().awaitRun("verify");

    assertThat(
            Objects.requireNonNull(
                    flow.awaits().awaitTask(taskState -> taskState.work().stopped()).work().stop())
                .trigger())
        .isEqualTo(TaskStop.Trigger.ROUNDS);
    flow.awaits().awaitMasterStop();
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.VERIFYING);
    assertThat(flow.reviewer().reviewerPrompts())
        .singleElement()
        .asString()
        .contains("which jagt stopped because it suspects a loop");
  }
}
