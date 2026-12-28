package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestNewTaskBuilder.newTask;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Clock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = {Clock.class, CodeHost.class})
final class LifecycleShippedFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final LifecycleWorldModel world;
  private final CodeHost codeHost;

  @Autowired
  LifecycleShippedFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new LifecycleWorldModel(context, workspace(context), port);
    codeHost = context.getBean(CodeHost.class);
  }

  @BeforeEach
  void theAgentHandsBackAndThePushedRoundOpensItsRequest()
      throws IOException, InterruptedException {
    world.writesOneProject();
    FlowHarness flow = world.getFlow();
    world.getProvisioning().initializeTask(newTask().withTask(LifecycleWorldModel.TASK).build());
    Files.writeString(flow.paths().worktree().resolve("widget.txt"), "fixed\n");
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "widget fixed\n");
    flow.agent().agentReports("REVIEW_PENDING", "widget fixed", "");
    flow.agent().act("ship");
    flow.agent()
        .agentCommitsAndPushes(
            flow.paths().worktree(), LifecycleWorldModel.TASK + " Widget layout is off");
    flow.agent()
        .agentReports(
            "CI_POLLING",
            "review request: " + flow.paths().request(),
            ", \"reviewRequestUrl\": \"" + flow.paths().request() + "\"");
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.LifecycleRowsWorldModel#misreports")
  void roundEndsWhereItsFactsSayWhateverTheAgentClaims(
      String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
      throws IOException, InterruptedException {
    FlowHarness flow = world.getFlow();
    flow.reviewer().sweepsRound(round);

    flow.agent().agentSays(report, "done", "");
    flow.awaits().awaitRun("reconcile");

    assertThat(flow.awaits().task().standing().status()).isEqualTo(expected);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.LifecycleRowsWorldModel#silentRetries")
  void agentThatRetriesAndReportsNothingEndsWhereTheNextReadSays(
      String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
      throws IOException, InterruptedException {
    FlowHarness flow = world.getFlow();
    when(assistants.codeHost().readReview(flow.paths().request()))
        .thenReturn(Billed.read(round, TokenUsage.NONE));
    HostThreadsWorldModel.theHostReadsRound(codeHost, flow.paths().request(), round);
    flow.agent().act("sweep");
    flow.agent().agentReports("IN_PROGRESS", "retrying the pipeline", "");
    when(assistants.codeHost().readReview(flow.paths().request()))
        .thenReturn(Billed.read(retried, TokenUsage.NONE));
    HostThreadsWorldModel.theHostReadsRound(codeHost, flow.paths().request(), retried);
    flow.agent().act("sweep");

    flow.awaits().awaitRun("reconcile");

    assertThat(flow.awaits().awaitTask(task -> task.standing().status() == expected))
        .extracting(task -> task.standing().status())
        .isEqualTo(expected);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.LifecycleRowsWorldModel#ships")
  void shipInFlightLandsNoVerdictTheAgentClaims(
      String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
      throws IOException, InterruptedException {
    FlowHarness flow = world.getFlow();
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "second round\n");
    flow.agent().agentReports("REVIEW_PENDING", "second round", "");
    flow.agent().act("ship");

    flow.agent().agentSays(report, "pushed", "");

    assertThat(flow.awaits().task().standing().status()).isEqualTo(expected);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.LifecycleRowsWorldModel#deploys")
  void deployedTaskStaysDeployedWhateverTheAgentClaims(
      String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
      throws IOException, InterruptedException {
    FlowHarness flow = world.getFlow();
    flow.reviewer().sweepsRound(round);
    flow.agent().act("deploy");

    flow.agent().agentSays(report, "again", "");

    assertThat(flow.awaits().task().standing().status()).isEqualTo(expected);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.LifecycleRowsWorldModel#reverts")
  void revertedTaskStaysRevertedWhateverTheAgentClaims(
      String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
      throws IOException, InterruptedException {
    FlowHarness flow = world.getFlow();
    flow.reviewer().sweepsRound(round);
    flow.agent().act("deploy");
    flow.agent().act("revert");

    flow.agent().agentSays(report, "again", "");

    assertThat(flow.awaits().task().standing().status()).isEqualTo(expected);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.LifecycleRowsWorldModel#stopsAndLifts")
  void thirdReportThatAnswersNoRoundStopsTheTaskWhereItStoodThenLiftFreesIt(
      String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
      throws IOException, InterruptedException {
    FlowHarness flow = world.getFlow();
    String request = ", \"reviewRequestUrl\": \"" + flow.paths().request() + "\"";
    flow.reviewer().sweepsRound(round);
    flow.agent().agentSays("CI_POLLING", "pushed nothing", request);
    flow.agent().agentSays("CI_POLLING", "pushed nothing", request);
    flow.agent().agentSays("CI_POLLING", "pushed nothing", request);
    flow.awaits().awaitRun("reconcile");
    boolean stoppedByReport = flow.awaits().task().work().stopped();
    TaskStatus statusStopped = flow.awaits().task().standing().status();

    flow.agent().act("lift");

    assertThat(stoppedByReport).isTrue();
    assertThat(statusStopped).isEqualTo(expected);
    assertThat(flow.awaits().task().work().stopped()).isFalse();
    assertThat(flow.awaits().task().standing().status()).isEqualTo(expected);
  }
}
