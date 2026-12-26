package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Writing;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PanelPlanTest {

  @TempDir private Path stateRoot;
  @TempDir private Path worktree;

  private final ChargedReviews reviews = mock(ChargedReviews.class);
  private final MasterBriefs briefs = mock(MasterBriefs.class);
  private final RoundSources sources = mock(RoundSources.class, RETURNS_DEEP_STUBS);
  private final ConfigFile.ArbiterConfig act =
      new ConfigFile.ArbiterConfig("act", null, null, null, null);
  private final QuotedRound emptyRead = new QuotedRound("", "", "", "", List.of(), "");
  private final Judgement ready =
      new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);

  private PanelPlan panel;
  private TaskState planPending;

  @BeforeEach
  void wirePanel() {
    StateService state = stateService().withRoot(stateRoot).build();
    MasterReview stored = new MasterReview(new ReviewSeal(state));
    panel = new PanelPlan(reviews, briefs, sources, stored);
    planPending = TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.PLAN_PENDING).build();
    when(briefs.author()).thenReturn("");
    when(reviews.review(eq("ABC-1"), any())).thenReturn(ready);
  }

  @Test
  void writesNothingForPlanWhereTheBriefCouldNotBeRead() {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.empty());

    Writing written = panel.plan("ABC-1", planPending, act);

    assertThat(written).isInstanceOf(Writing.Unwritten.class);
    assertThat(worktree.resolve(MasterReview.FILE)).doesNotExist();
  }

  @Test
  void writesReadyVerdictForPlanThePlannerFoundNothingWrongWith() throws Exception {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(sources.quotes().plan("ABC-1", planPending)).thenReturn(Optional.of(emptyRead));
    when(sources.quotes().planFile(planPending)).thenReturn("1. add the v3 route");

    Writing written = panel.plan("ABC-1", planPending, act);

    assertThat(written).isInstanceOf(Writing.Written.class);
    assertThat(Files.readString(worktree.resolve(MasterReview.FILE)))
        .startsWith("# ABC-1 — master review")
        .endsWith("VERDICT: ready\n");
  }

  @Test
  void asksNoPlannerWhereWhatTheHumanTypedCouldNotBeRead() throws Exception {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(sources.quotes().plan("ABC-1", planPending)).thenReturn(Optional.empty());

    panel.plan("ABC-1", planPending, act);

    verify(reviews, never()).review(any(), any());
    assertThat(Files.readString(worktree.resolve(MasterReview.FILE)))
        .contains(
            "could not read the round: what the human typed to the session could not be read");
  }

  @Test
  void saysTheWorktreeIsGoneForPlanWhereDoneRemovedItBeforeTheFileWasWritten() {
    TaskState task =
        TaskStateBuilder.of("proj", worktree.resolve("gone").toString(), TaskStatus.PLAN_PENDING)
            .build();
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(sources.quotes().plan("ABC-1", task)).thenReturn(Optional.empty());

    Writing written = panel.plan("ABC-1", task, act);

    assertThat(written).isInstanceOf(Writing.Gone.class);
  }
}
