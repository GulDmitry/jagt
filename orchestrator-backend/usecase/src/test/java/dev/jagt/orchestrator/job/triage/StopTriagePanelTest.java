package dev.jagt.orchestrator.job.triage;

import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static dev.jagt.orchestrator.service.triage.TestTriageJudgementBuilder.triageJudgement;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.master.ChargedReviews;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class StopTriagePanelTest {

  @TempDir private Path root;

  private final ChargedReviews reviews = mock(ChargedReviews.class);
  private StopTriagePanel panel;
  private final TaskState stopped =
      TaskStateBuilder.of("proj", "/wt/alpha", TaskStatus.IN_PROGRESS)
          .build()
          .withWork(
              w -> w.withStop(new TaskStop(TaskStop.Trigger.ROUNDS, 0L, "round sent 4 times")));
  private final StopTriagePanel.Trail trail =
      new StopTriagePanel.Trail("10:00 round relayed", "abc1234 Change");

  @BeforeEach
  void readsTheTriageBriefFromTheStateRoot() throws Exception {
    Files.createDirectories(root.resolve("roles/triage"));
    Files.writeString(root.resolve("roles/triage/brief.md.dist"), "brief");
    panel = new StopTriagePanel(reviews, orchestratorPaths().withRoot(root).build());
  }

  @Test
  void readyVerdictIsLiftSafeAndTheFindingNamesWhoClassAndFamily() throws Exception {
    when(reviews.review(eq("ABC-42"), any()))
        .thenReturn(
            triageJudgement()
                .withIssue("jagt: ships counted past a merge")
                .withPattern("H")
                .build());

    StopTriage read = panel.read("ABC-42", stopped, trail, "haiku");

    assertThat(read)
        .isEqualTo(
            new StopTriage(
                StopTriage.Who.JAGT,
                "ships counted past a merge",
                "H",
                StopTriage.Lift.SAFE,
                "the trail shows one tree",
                ""));
  }

  @Test
  void notReadyVerdictIsLiftUnsafe() throws Exception {
    when(reviews.review(eq("ABC-42"), any()))
        .thenReturn(
            triageJudgement()
                .withVerdict(Verdict.NOT_READY)
                .withIssue("session: same tree handed back")
                .withPattern("F")
                .build());

    StopTriage read = panel.read("ABC-42", stopped, trail, "haiku");

    assertThat(read.lift()).isEqualTo(StopTriage.Lift.UNSAFE);
    assertThat(read.who()).isEqualTo(StopTriage.Who.SESSION);
  }

  @Test
  void familyOutsideTheDefectRangeIsUnknown() throws Exception {
    when(reviews.review(eq("ABC-42"), any()))
        .thenReturn(triageJudgement().withIssue("none: the work moved").withPattern("Z").build());

    StopTriage read = panel.read("ABC-42", stopped, trail, "haiku");

    assertThat(read.family()).isEqualTo("unknown");
  }

  @Test
  void theReaderIsGivenTheBriefTheStopTheTrailAndTheCommits() throws Exception {
    when(reviews.review(eq("ABC-42"), any())).thenReturn(triageJudgement().build());

    Files.writeString(root.resolve("roles/triage/brief.md.dist"), "the triage brief");

    panel.read("ABC-42", stopped, trail, "haiku");

    ArgumentCaptor<RoundReviewer.Round> round = ArgumentCaptor.forClass(RoundReviewer.Round.class);
    verify(reviews).review(eq("ABC-42"), round.capture());
    assertThat(round.getValue().prompt())
        .contains(
            "the triage brief", "round sent 4 times", "10:00 round relayed", "abc1234 Change");
    assertThat(round.getValue().model()).isEqualTo("haiku");
    assertThat(round.getValue().worktrees()).containsExactly(Path.of("/wt/alpha"));
  }

  @Test
  void theEvidenceJoinsEveryPremiseTheReadRestedOn() throws Exception {
    when(reviews.review(eq("ABC-42"), any()))
        .thenReturn(
            new Judgement(
                "",
                Verdict.READY,
                List.of(new Finding("-", "none: the work moved", "unknown", "noise", "-", "scope")),
                "",
                List.of(
                    new RoundReviewer.Premise("tree changed", ""),
                    new RoundReviewer.Premise("tests green", "")),
                "",
                Press.NONE));

    StopTriage read = panel.read("ABC-42", stopped, trail, "haiku");

    assertThat(read.evidence()).isEqualTo("tree changed; tests green");
  }
}
