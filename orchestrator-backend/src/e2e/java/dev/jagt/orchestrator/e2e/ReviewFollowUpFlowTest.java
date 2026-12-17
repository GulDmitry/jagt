package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestReviewFactsBuilder.reviewFacts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = Clock.class)
final class ReviewFollowUpFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final ReviewWorldModel world;

  @Autowired
  ReviewFollowUpFlowTest(ApplicationContext context, @LocalServerPort int port) {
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
    world.theAgentHandsBackAndThePushedRoundOpensItsRequest();
  }

  @Test
  void followUpRequestAfterMergedOneLiftsTheStopAndIsReadByTheNextSweep(@TempDir Path clone)
      throws Exception {
    FlowHarness flow = world.getFlow();
    for (String round : List.of("second", "third", "fourth")) {
      Files.writeString(flow.paths().worktree().resolve("task_notes.md"), round + " round\n");
      flow.agent().agentReports("REVIEW_PENDING", round + " round", "");
      flow.agent().act("ship");
      flow.agent()
          .agentReports(
              "CI_POLLING",
              "review request: " + flow.paths().request(),
              ", \"reviewRequestUrl\": \"" + flow.paths().request() + "\"");
    }
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "fifth round\n");
    flow.agent().agentReports("REVIEW_PENDING", "fifth round", "");
    assertThat(world.getStops().mayShip(ReviewWorldModel.TASK)).isFalse();
    assertThat(Objects.requireNonNull(flow.awaits().task().work().stop()).trigger())
        .isEqualTo(TaskStop.Trigger.SHIPS);
    assertThat(flow.awaits().task().work().stop().request()).isEqualTo(flow.paths().request());
    assertThat(
            world.getViews().all().stream()
                .filter(view -> ReviewWorldModel.TASK.equals(view.id()))
                .findFirst()
                .orElseThrow()
                .actions()
                .stream()
                .map(TaskView.ActionView::id)
                .toList())
        .contains("ship");
    long ships =
        flow.awaits().task().standing().history().stream()
            .filter(step -> step.status() == TaskStatus.SHIPPING)
            .count();
    String main = RepositoryWorldModel.git(flow.paths().origin(), "rev-parse", "main").strip();

    try {
      RepositoryWorldModel.git(
          clone, "clone", "-q", RepositoryWorldModel.remoteUrl(flow.paths().origin()), ".");
      RepositoryWorldModel.git(clone, "config", "user.email", "e2e@example.com");
      RepositoryWorldModel.git(clone, "config", "user.name", "jagt e2e");
      RepositoryWorldModel.git(
          clone,
          "merge",
          "--no-ff",
          "-m",
          "Merge " + ReviewWorldModel.TASK,
          "origin/" + ReviewWorldModel.TASK);
      RepositoryWorldModel.git(clone, "push", "-q", "origin", "main");

      assertThat(flow.agent().act("ship")).contains("already merged");
      assertThat(
              flow.awaits().task().standing().history().stream()
                  .filter(step -> step.status() == TaskStatus.SHIPPING)
                  .count())
          .isEqualTo(ships);
      assertThat(
              world.getViews().all().stream()
                  .filter(view -> ReviewWorldModel.TASK.equals(view.id()))
                  .findFirst()
                  .orElseThrow()
                  .actions()
                  .stream()
                  .map(TaskView.ActionView::id)
                  .toList())
          .doesNotContain("ship");

      String followUp = flow.paths().request().replace("/merge_requests/1", "/merge_requests/2");
      when(assistants.codeHost().readReview(followUp))
          .thenReturn(new Answer<>(Optional.of(reviewFacts().build()), TokenUsage.NONE));
      flow.agent().agentReports("IN_PROGRESS", "more work after the merge", "");
      Files.writeString(flow.paths().worktree().resolve("widget.txt"), "follow-up\n");
      flow.agent()
          .agentCommitsAndPushes(flow.paths().worktree(), ReviewWorldModel.TASK + " follow-up");
      flow.agent()
          .agentReports(
              "CI_POLLING",
              "review request: " + followUp,
              ", \"reviewRequestUrl\": \"" + followUp + "\"");

      assertThat(flow.awaits().task().work().stopped()).isFalse();
      assertThat(world.getStops().mayShip(ReviewWorldModel.TASK)).isTrue();
      assertThat(flow.agent().act("sweep")).doesNotContain("stopped");
      verify(assistants.codeHost(), atLeastOnce()).readReview(followUp);
    } finally {
      RepositoryWorldModel.git(clone, "push", "-q", "--force", "origin", main + ":refs/heads/main");
      RepositoryWorldModel.git(flow.paths().repo(), "fetch", "-q", "origin");
    }
  }
}
