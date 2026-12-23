package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestReviewFactsBuilder.reviewFacts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = Clock.class)
final class ReviewAfterShipFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  @MockitoSpyBean private CodeHost codeHost;

  private final ReviewWorldModel world;
  private String shipped;

  @Autowired
  ReviewAfterShipFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new ReviewWorldModel(context, workspace(), port);
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @BeforeEach
  void theAgentHandsBackAndThePushedRoundOpensItsRequest()
      throws IOException, InterruptedException {
    shipped = world.theAgentHandsBackAndThePushedRoundOpensItsRequest();
  }

  @ParameterizedTest(name = "[{index}] {0}")
  @MethodSource("dev.jagt.orchestrator.e2e.ReviewRoundCase#matrix")
  void sweptRoundEndsWhereItsFactsSayAndBriefsTheAgentOnlyWhenThereIsWork(ReviewRoundCase round)
      throws Exception {
    FlowHarness flow = world.getFlow();
    when(assistants.codeHost().readReview(flow.paths().request()))
        .thenReturn(new Answer<>(Optional.ofNullable(round.round()), TokenUsage.NONE));
    world.theHostReadsThreads(codeHost, round.threads(), round.failingJobs());

    assertThat(flow.agent().act("sweep")).contains(round.sentence());
    flow.awaits().awaitRun("reconcile");

    assertThat(flow.awaits().task().standing().status()).isEqualTo(round.expected());
    assertThat(
            Files.readString(flow.paths().worktree().resolve("task_context.md"))
                .contains("Review round for"))
        .as("the agent was handed this round")
        .isEqualTo(round.briefed());
  }

  @Test
  void roundTripFromShipToDeployAndBackOutAgain() throws Exception {
    FlowHarness flow = world.getFlow();
    assertThat(shipped).contains("relayed to the agent", "SHIPPING");
    assertThat(Files.readString(flow.paths().worktree().resolve("task_context.md")))
        .contains(
            "proj: " + flow.paths().worktree() + ", merges into main",
            "EXACTLY \"" + ReviewWorldModel.TASK + " " + ReviewWorldModel.TITLE + "\"",
            "reviewRequestUrl=<the url>");
    assertThat(flow.awaits().task().placement().mrUrl()).isEqualTo(flow.paths().request());
    assertThat(
            RepositoryWorldModel.git(
                flow.paths().origin(), "log", "-1", "--format=%s", ReviewWorldModel.TASK))
        .contains(ReviewWorldModel.TASK + " " + ReviewWorldModel.TITLE);

    when(assistants.codeHost().readReview(flow.paths().request()))
        .thenReturn(new Answer<>(Optional.of(reviewFacts().build()), TokenUsage.NONE));
    world.theHostReadsThreads(codeHost, List.of("bot (Widget.kt:12): tighten this"), List.of());
    flow.agent().act("sweep");
    assertThat(Files.readString(flow.paths().worktree().resolve("task_context.md")))
        .contains("bot (Widget.kt:12): tighten this", "Do NOT push or post anything yourself");

    Files.writeString(flow.paths().worktree().resolve("widget.txt"), "tightened\n");
    Files.writeString(
        flow.paths().worktree().resolve("review_replies.md"), "> tighten this\n\nDone.\n");
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "comment addressed\n");
    flow.agent().agentReports("REVIEW_PENDING", "comment addressed", "");

    assertThat(flow.agent().act("ship")).contains("relayed to the agent");
    assertThat(Files.readString(flow.paths().worktree().resolve("task_context.md")))
        .contains(
            "its request is already open",
            "do NOT create another or retitle it",
            "post each drafted reply to its thread");
    flow.agent()
        .agentCommitsAndPushes(
            flow.paths().worktree(), ReviewWorldModel.TASK + " address review comments");
    flow.agent()
        .agentReports(
            "CI_POLLING",
            "review request: " + flow.paths().request(),
            ", \"reviewRequestUrl\": \"" + flow.paths().request() + "\"");
    assertThat(
            RepositoryWorldModel.git(
                flow.paths().origin(), "log", "-1", "--format=%s", ReviewWorldModel.TASK))
        .contains(ReviewWorldModel.TASK + " address review comments");

    when(assistants.codeHost().readReview(flow.paths().request()))
        .thenReturn(
            new Answer<>(Optional.of(reviewFacts().withApproved(true).build()), TokenUsage.NONE));
    world.theHostReadsThreads(codeHost, List.of(), List.of());
    assertThat(flow.agent().act("sweep")).contains("approved, checks success");
    flow.awaits().awaitRun("reconcile");
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.APPROVED);

    assertThat(flow.agent().act("deploy"))
        .contains("Merged " + ReviewWorldModel.TASK + " into dev", "DEPLOYED");
    assertThat(
            Objects.requireNonNull(flow.awaits().task().work().deployment())
                .targets()
                .getFirst()
                .landing()
                .merge())
        .isNotBlank();
    assertThat(RepositoryWorldModel.git(flow.paths().origin(), "log", "-1", "--format=%s", "dev"))
        .contains("Merge branch '" + ReviewWorldModel.TASK + "' into dev");

    assertThat(flow.agent().act("revert"))
        .contains("Reverted " + ReviewWorldModel.TASK + " on dev", "REVERTED");
    assertThat(RepositoryWorldModel.git(flow.paths().origin(), "log", "-1", "--format=%s", "dev"))
        .contains("Revert \"Merge branch '" + ReviewWorldModel.TASK + "' into dev\"");

    assertThat(flow.awaits().task().standing().history())
        .extracting(StatusChange::status)
        .containsExactly(
            TaskStatus.NEW,
            TaskStatus.REVIEW_PENDING,
            TaskStatus.SHIPPING,
            TaskStatus.CI_POLLING,
            TaskStatus.REVIEW_PENDING,
            TaskStatus.SHIPPING,
            TaskStatus.CI_POLLING,
            TaskStatus.APPROVED,
            TaskStatus.DEPLOYED,
            TaskStatus.REVERTED);
    assertThat(flow.awaits().task().standing().history())
        .extracting(StatusChange::status, StatusChange::origin)
        .contains(
            tuple(TaskStatus.REVIEW_PENDING, ActionOrigin.MCP),
            tuple(TaskStatus.DEPLOYED, ActionOrigin.BOARD));

    assertThat(flow.agent().act("done"))
        .contains("worktree deleted", "Branch '" + ReviewWorldModel.TASK + "' was kept");
    assertThat(flow.paths().worktree()).doesNotExist();
    assertThat(world.getStateService().task(ReviewWorldModel.TASK)).isEmpty();
    assertThat(
            RepositoryWorldModel.git(
                flow.paths().repo(), "branch", "--list", ReviewWorldModel.TASK))
        .contains(ReviewWorldModel.TASK);
  }

  @Test
  void approvedRequestDeploysItselfWhenDeployOnApprovalIsOnAndNamesTheCodeHostAsWhoActed()
      throws Exception {
    FlowHarness flow = world.getFlow();
    Files.writeString(
        world.getPaths().configFile(),
        "  deploy: { onApproval: true }\n",
        StandardOpenOption.APPEND);
    when(assistants.codeHost().readReview(flow.paths().request()))
        .thenReturn(
            new Answer<>(Optional.of(reviewFacts().withApproved(true).build()), TokenUsage.NONE));
    world.theHostReadsThreads(codeHost, List.of(), List.of());
    flow.agent().act("sweep");
    flow.awaits().awaitRun("reconcile");
    flow.awaits().awaitRun("reconcile");

    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.DEPLOYED);
    assertThat(flow.awaits().task().standing().history())
        .extracting(StatusChange::status, StatusChange::origin)
        .contains(tuple(TaskStatus.DEPLOYED, ActionOrigin.CODE_HOST));
  }
}
