package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestNewTaskBuilder.newTask;
import static dev.jagt.orchestrator.e2e.TestReviewFactsBuilder.reviewFacts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.TaskProvisioning;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Files;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = Clock.class)
class LifecycleFlowTest extends FlowHarness.World {

  private static final String TASK = "ABC-7";

  private static final Set<String> STEPS =
      Set.of(
          "PLAN",
          "SHIP",
          "CI_RED",
          "GREEN",
          "RETRY",
          "REVIEW_ROUND",
          "DEPLOY",
          "REVERT",
          "STOP_AND_LIFT",
          "DEPLOY_CONFLICT");

  private static final Map<String, String> EXCLUDED =
      Map.of(
          "DEPLOY_CONFLICT",
          "needs two repositories and a second writer on the deploy branch:"
              + " ReviewAndDeployFlowTest and MasterModeFlowTest hold it");

  private static final ReviewFacts RED = reviewFacts().withPipeline("failed").build();
  private static final ReviewFacts GREEN = reviewFacts().build();
  private static final ReviewFacts APPROVED = reviewFacts().withApproved(true).build();
  private static final ReviewFacts THREADS =
      reviewFacts().withThreads(List.of("http://mr/1#note_1\nbot: tighten this")).build();

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final TaskProvisioning provisioning;
  private final FlowHarness flow;

  @Autowired
  LifecycleFlowTest(
      TaskProvisioning provisioning, ApplicationContext context, @LocalServerPort int port) {
    this.provisioning = provisioning;
    this.flow = new FlowHarness(context, workspace, TASK, port);
  }

  @BeforeEach
  void oneProject() throws Exception {
    E2eWorkspace.writeConfig(flow.configFile(), flow.repo(), "shared", false);
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    flow.leaveNothingBehind();
  }

  @Test
  void everyBasicStepHasRowOrReasonedExclusion() {
    Set<Object> rows =
        Stream.of(
                misreports(),
                silentRetries(),
                plans(),
                ships(),
                deploys(),
                reverts(),
                stopsAndLifts())
            .flatMap(rowsOfOneSource -> rowsOfOneSource.map(row -> row.get()[5]))
            .collect(Collectors.toSet());

    assertThat(rows).doesNotContainAnyElementsOf(EXCLUDED.keySet());
    assertThat(Stream.concat(rows.stream(), EXCLUDED.keySet().stream()).collect(Collectors.toSet()))
        .isEqualTo(STEPS);
    assertThat(EXCLUDED.values()).noneMatch(String::isBlank);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.LifecycleFlowTest#plans")
  void planWaitsForApprovalWhateverTheAgentReportsNext(
      String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
      throws Exception {
    provisioning.initializeTask(newTask().withTask(TASK).build());
    Files.writeString(
        flow.worktree().resolve("plan.md"), "## Acceptance criteria\n\n- [here] Widget left.\n");
    flow.agentReports("PLAN_PENDING", "plan written", "");

    flow.agentSays(report, "handing back", "");

    assertThat(flow.task().standing().status()).isEqualTo(expected);
  }

  @Nested
  class AfterTheFirstRoundShipped {

    @BeforeEach
    void theAgentHandsBackAndThePushedRoundOpensItsRequest() throws Exception {
      provisioning.initializeTask(newTask().withTask(TASK).build());
      Files.writeString(flow.worktree().resolve("widget.txt"), "fixed\n");
      Files.writeString(flow.worktree().resolve("task_notes.md"), "widget fixed\n");
      flow.agentReports("REVIEW_PENDING", "widget fixed", "");
      flow.act("ship");
      flow.agentCommitsAndPushes(flow.worktree(), TASK + " Widget layout is off");
      flow.agentReports(
          "CI_POLLING",
          "review request: " + flow.request(),
          ", \"reviewRequestUrl\": \"" + flow.request() + "\"");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dev.jagt.orchestrator.e2e.LifecycleFlowTest#misreports")
    void roundEndsWhereItsFactsSayWhateverTheAgentClaims(
        String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
        throws Exception {
      when(assistants.codeHost().readReview(flow.request()))
          .thenReturn(new Answer<>(Optional.of(round), TokenUsage.NONE));
      flow.act("sweep");

      flow.agentSays(report, "done", "");

      assertThat(flow.task().standing().status()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dev.jagt.orchestrator.e2e.LifecycleFlowTest#silentRetries")
    void agentThatRetriesAndReportsNothingEndsWhereTheNextReadSays(
        String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
        throws Exception {
      when(assistants.codeHost().readReview(flow.request()))
          .thenReturn(new Answer<>(Optional.of(round), TokenUsage.NONE));
      flow.act("sweep");
      flow.agentReports("IN_PROGRESS", "retrying the pipeline", "");
      when(assistants.codeHost().readReview(flow.request()))
          .thenReturn(new Answer<>(Optional.of(retried), TokenUsage.NONE));
      flow.act("sweep");

      flow.awaitRun("reconcile");

      assertThat(flow.awaitTask(task -> task.standing().status() == expected))
          .extracting(task -> task.standing().status())
          .isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dev.jagt.orchestrator.e2e.LifecycleFlowTest#ships")
    void shipInFlightLandsNoVerdictTheAgentClaims(
        String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
        throws Exception {
      Files.writeString(flow.worktree().resolve("task_notes.md"), "second round\n");
      flow.agentReports("REVIEW_PENDING", "second round", "");
      flow.act("ship");

      flow.agentSays(report, "pushed", "");

      assertThat(flow.task().standing().status()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dev.jagt.orchestrator.e2e.LifecycleFlowTest#deploys")
    void deployedTaskStaysDeployedWhateverTheAgentClaims(
        String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
        throws Exception {
      when(assistants.codeHost().readReview(flow.request()))
          .thenReturn(new Answer<>(Optional.of(round), TokenUsage.NONE));
      flow.act("sweep");
      flow.act("deploy");

      flow.agentSays(report, "again", "");

      assertThat(flow.task().standing().status()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dev.jagt.orchestrator.e2e.LifecycleFlowTest#reverts")
    void revertedTaskStaysRevertedWhateverTheAgentClaims(
        String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
        throws Exception {
      when(assistants.codeHost().readReview(flow.request()))
          .thenReturn(new Answer<>(Optional.of(round), TokenUsage.NONE));
      flow.act("sweep");
      flow.act("deploy");
      flow.act("revert");

      flow.agentSays(report, "again", "");

      assertThat(flow.task().standing().status()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dev.jagt.orchestrator.e2e.LifecycleFlowTest#stopsAndLifts")
    void reportThatAnswersNoRoundStopsTheTaskWhereItStoodThenLiftFreesIt(
        String name, ReviewFacts round, ReviewFacts retried, String report, TaskStatus expected)
        throws Exception {
      when(assistants.codeHost().readReview(flow.request()))
          .thenReturn(new Answer<>(Optional.of(round), TokenUsage.NONE));
      flow.act("sweep");
      flow.agentSays(
          "CI_POLLING", "pushed nothing", ", \"reviewRequestUrl\": \"" + flow.request() + "\"");
      boolean stoppedAfterReport = flow.task().work().stopped();
      TaskStatus statusWhileStopped = flow.task().standing().status();

      flow.act("lift");

      assertThat(stoppedAfterReport).isTrue();
      assertThat(statusWhileStopped).isEqualTo(expected);
      assertThat(flow.task().work().stopped()).isFalse();
      assertThat(flow.task().standing().status()).isEqualTo(expected);
    }
  }

  static Stream<Arguments> misreports() {
    return Stream.of(
        Arguments.of(
            "red checks, the agent claims REVIEWED",
            RED,
            RED,
            "REVIEWED",
            TaskStatus.CI_FAILED,
            "CI_RED"),
        Arguments.of(
            "green unapproved, the agent claims APPROVED",
            GREEN,
            GREEN,
            "APPROVED",
            TaskStatus.REVIEWED,
            "GREEN"),
        Arguments.of(
            "open threads, the agent claims REVIEWED",
            THREADS,
            THREADS,
            "REVIEWED",
            TaskStatus.CI_POLLING,
            "REVIEW_ROUND"));
  }

  static Stream<Arguments> silentRetries() {
    return Stream.of(
        Arguments.of(
            "the agent retries and reports nothing, checks go green",
            RED,
            GREEN,
            "",
            TaskStatus.REVIEWED,
            "RETRY"),
        Arguments.of(
            "the agent retries and reports nothing, the request gets approved",
            RED,
            APPROVED,
            "",
            TaskStatus.APPROVED,
            "RETRY"),
        Arguments.of(
            "the agent retries and reports nothing, checks stay red, it stays at work",
            RED,
            RED,
            "",
            TaskStatus.IN_PROGRESS,
            "RETRY"));
  }

  static Stream<Arguments> plans() {
    return Stream.of(
        Arguments.of(
            "a plan waits, the agent hands back before it is approved",
            GREEN,
            GREEN,
            "REVIEW_PENDING",
            TaskStatus.PLAN_PENDING,
            "PLAN"));
  }

  static Stream<Arguments> ships() {
    return Stream.of(
        Arguments.of(
            "shipping, the agent claims APPROVED before it pushed",
            GREEN,
            GREEN,
            "APPROVED",
            TaskStatus.SHIPPING,
            "SHIP"));
  }

  static Stream<Arguments> deploys() {
    return Stream.of(
        Arguments.of(
            "deployed, the agent claims APPROVED again",
            APPROVED,
            APPROVED,
            "APPROVED",
            TaskStatus.DEPLOYED,
            "DEPLOY"));
  }

  static Stream<Arguments> reverts() {
    return Stream.of(
        Arguments.of(
            "reverted, the agent claims DEPLOYED",
            APPROVED,
            APPROVED,
            "DEPLOYED",
            TaskStatus.REVERTED,
            "REVERT"));
  }

  static Stream<Arguments> stopsAndLifts() {
    return Stream.of(
        Arguments.of(
            "a round answered by a report that pushed nothing stops the task, a lift frees it",
            THREADS,
            THREADS,
            "",
            TaskStatus.CI_POLLING,
            "STOP_AND_LIFT"));
  }
}
