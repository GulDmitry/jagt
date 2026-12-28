package dev.jagt.orchestrator.job.triage;

import static dev.jagt.orchestrator.service.triage.TestTriageJudgementBuilder.triageJudgement;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StopTriagePanelFailuresTest {

  @TempDir private Path root;
  private StopTriagePanelWorldModel world;

  @BeforeEach
  void readsTheTriageBriefFromTheStateRoot() {
    world = StopTriagePanelWorldModel.of(root);
  }

  @Test
  void failedReadFailsNamingItsCause() throws Exception {
    when(world.reviews().review(eq("ABC-42"), any()))
        .thenReturn(Judgement.failed("git state changed"));

    assertThatThrownBy(() -> world.panel().read("ABC-42", world.stopped(), world.trail(), "haiku"))
        .isInstanceOf(StopTriageFailed.class)
        .hasMessage("git state changed");
  }

  @Test
  void findingNamingNoWhoFails() throws Exception {
    when(world.reviews().review(eq("ABC-42"), any()))
        .thenReturn(triageJudgement().withIssue("a loop of some kind").withPattern("F").build());

    assertThatThrownBy(() -> world.panel().read("ABC-42", world.stopped(), world.trail(), "haiku"))
        .isInstanceOf(StopTriageFailed.class);
  }

  @Test
  void missingBriefFailsBeforeAnythingIsAsked() throws Exception {
    Files.delete(root.resolve("roles/triage/brief.md.dist"));

    assertThatThrownBy(() -> world.panel().read("ABC-42", world.stopped(), world.trail(), "haiku"))
        .isInstanceOf(StopTriageFailed.class);
  }

  @Test
  void theTrailListsTheLastTwelveStepsAndEveryRoundAsTheTaskRecordedThem() {
    List<StatusChange> steps =
        new ArrayList<>(
            IntStream.range(0, 13)
                .mapToObj(index ->
                    new StatusChange(
                        TaskStatus.IN_PROGRESS, 1_000_000L * index, ActionOrigin.BOARD))
                .toList());
    steps.set(12, new StatusChange(TaskStatus.VERIFYING, 90_000_000L, null).because("probes red"));
    TaskState task =
        TaskStateBuilder.of("proj", "/wt/alpha", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.history(steps))
            .round(rb ->
                rb.trail(
                    new RoundTrail(
                        List.of(
                            new RoundTrail.Round(
                                100_000_000L, 2, "d", RoundKey.stored("thread n\njob unit-tests")),
                            new RoundTrail.Round(
                                200_000_000L, 0, "e", RoundKey.stored("thread n"))),
                        0)))
            .build();

    StopTriagePanel.Trail read = StopTriagePanel.Trail.of(task);

    assertThat(read.excerpt().lines().toList())
        .hasSize(14)
        .doesNotContain("1970-01-01T00:00:00Z IN_PROGRESS by BOARD")
        .contains(
            "1970-01-01T00:16:40Z IN_PROGRESS by BOARD",
            "1970-01-02T01:00:00Z VERIFYING: probes red",
            "1970-01-02T03:46:40Z round, threads 2, checks red",
            "1970-01-03T07:33:20Z round, threads 0");
    assertThat(read.commits()).contains("/wt/alpha").contains("base");
  }
}
