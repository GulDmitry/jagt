package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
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
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PanelReviewTest {

  @TempDir private Path stateRoot;
  @TempDir private Path worktree;

  private final ChargedReviews reviews = mock(ChargedReviews.class);
  private final MasterBriefs briefs = mock(MasterBriefs.class);
  private final RoundSources sources = mock(RoundSources.class, RETURNS_DEEP_STUBS);
  private final RoleYields yields = mock(RoleYields.class);
  private final QuotedRound emptyRead = new QuotedRound("", "", "", "", List.of(), "");
  private final ConfigFile.ArbiterConfig act =
      new ConfigFile.ArbiterConfig("act", null, null, null, null);
  private final Judgement ready =
      new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);

  private StateService state;
  private MasterReview stored;
  private PanelReview panel;
  private TaskState reviewPending;

  @BeforeEach
  void wirePanel() {
    state = stateService().withRoot(stateRoot).build();
    stored = new MasterReview(new ReviewSeal(state));
    panel = new PanelReview(reviews, briefs, sources, stored, yields);
    reviewPending =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(briefs.author()).thenReturn("");
    when(sources.quotes().round("ABC-1", reviewPending)).thenReturn(Optional.of(emptyRead));
    when(sources.reviewed()).thenReturn(spy(new ReviewedRounds()));
    when(reviews.review(eq("ABC-1"), any())).thenReturn(ready);
  }

  @Nested
  class ReadingRounds {

    @Test
    void asksNoReviewerWhereWhatTheHumanTypedCouldNotBeRead() throws Exception {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.quotes().round("ABC-1", reviewPending)).thenReturn(Optional.empty());

      panel.review("ABC-1", reviewPending, act);

      verify(reviews, never()).review(any(), any());
      assertThat(Files.readString(worktree.resolve(MasterReview.FILE)))
          .contains(
              "could not read the round: what the human typed to the session could not be read");
    }

    @Test
    void writesNothingAndAsksNoReviewerWhereTheBriefCouldNotBeRead() {
      when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.empty());

      Writing written = panel.review("ABC-1", reviewPending, act);

      assertThat(written).isInstanceOf(Writing.Unwritten.class);
      verify(reviews, never()).review(any(), any());
    }

    @Test
    void saysSoAfterWritingTheReviewFileIntoTheWorktree() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.quotes().round("ABC-1", reviewPending)).thenReturn(Optional.empty());

      Writing written = panel.review("ABC-1", reviewPending, act);

      assertThat(written).isInstanceOf(Writing.Written.class);
      assertThat(worktree.resolve(MasterReview.FILE)).exists();
    }

    @Test
    void saysTheWorktreeIsGoneWhereDoneRemovedItBeforeTheReviewFileWasWritten() {
      TaskState task =
          TaskStateBuilder.of(
                  "proj", worktree.resolve("gone").toString(), TaskStatus.REVIEW_PENDING)
              .build();
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.quotes().round("ABC-1", task)).thenReturn(Optional.empty());

      Writing written = panel.review("ABC-1", task, act);

      assertThat(written).isInstanceOf(Writing.Gone.class);
    }

    @Test
    void doesNotReadAgainRoundWhoseReadyVerdictStillStands() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.fingerprints().carried("ABC-1", reviewPending, ""))
          .thenReturn(Optional.of(new Writing.Written()));

      Writing written = panel.review("ABC-1", reviewPending, act);

      assertThat(written).isInstanceOf(Writing.Written.class);
      verify(reviews, never()).review(any(), any());
      assertThat(worktree.resolve(MasterReview.FILE)).doesNotExist();
    }
  }

  @Nested
  class StoredVerdict {

    @Test
    void asksTheHumanWhereReviewerThrewInsteadOfAnswering() throws Exception {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(reviews.review(eq("ABC-1"), any())).thenThrow(new IllegalStateException("cli gone"));

      panel.review("ABC-1", reviewPending, act);

      assertThat(Files.readString(worktree.resolve(MasterReview.FILE)))
          .contains(
              "The reviewer could not read the round: the review threw"
                  + " java.lang.IllegalStateException: cli gone")
          .endsWith("VERDICT: unread\n");
    }

    @Test
    void storesTheOwnDiffAndTheHandBackItWasAskedAboutWhereEveryReviewerReadIt() {
      TaskState task =
          TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING)
              .build()
              .withWork(
                  w -> w.withTurn(new Turn("round-not-ready", 5, "", 5_000, Map.of(), List.of())));
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.quotes().round("ABC-1", task)).thenReturn(Optional.of(emptyRead));
      when(sources.quotes().ownDiff(task)).thenReturn(Optional.of("abc123"));

      state.putTask("ABC-1", task);

      panel.review("ABC-1", task, act);

      assertThat(stored.of(state.task("ABC-1").orElseThrow()))
          .get()
          .returns("abc123", MasterVerdict::ownDiff)
          .returns(5L, MasterVerdict::round);
    }

    @Test
    void storesTheOwnDiffTheRolesWereAskedAboutNotTheOneLeftWhenTheyAnswered() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.quotes().ownDiff(reviewPending)).thenReturn(Optional.of("diff-asked"));
      when(reviews.review(eq("ABC-1"), any()))
          .thenAnswer(_ -> {
            when(sources.quotes().ownDiff(reviewPending)).thenReturn(Optional.of("diff-after"));
            return ready;
          });
      state.putTask("ABC-1", reviewPending);

      panel.review("ABC-1", reviewPending, act);

      assertThat(stored.of(state.task("ABC-1").orElseThrow()))
          .get()
          .returns("diff-asked", MasterVerdict::ownDiff);
    }

    @Test
    void storesNoOwnDiffWhereReviewerCouldNotReadTheRound() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.quotes().ownDiff(reviewPending)).thenReturn(Optional.of("abc123"));
      when(reviews.review(eq("ABC-1"), any())).thenReturn(Judgement.failed("no tracker tool"));

      state.putTask("ABC-1", reviewPending);

      panel.review("ABC-1", reviewPending, act);

      assertThat(stored.of(state.task("ABC-1").orElseThrow()))
          .get()
          .returns("", MasterVerdict::ownDiff);
    }

    @Test
    void recordsTheCommitsTheRoundWasReadOverWhereEveryReviewerReadIt() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.quotes().heads(reviewPending)).thenReturn(Map.of("proj", "abc1234"));
      when(sources.quotes().round("ABC-1", reviewPending)).thenReturn(Optional.of(emptyRead));
      when(reviews.review(eq("ABC-1"), any())).thenReturn(ready);
      state.putTask("ABC-1", reviewPending);

      panel.review("ABC-1", reviewPending, act);

      verify(sources.reviewed()).reviewed(reviewPending, Map.of("proj", "abc1234"));
    }

    @Test
    void recordsNoCommitsWhereReviewerCouldNotReadTheRound() {
      when(briefs.master(eq("ABC-1"), any()))
          .thenReturn(Optional.of("| QA | is it tested right |"));
      when(sources.quotes().round("ABC-1", reviewPending)).thenReturn(Optional.of(emptyRead));
      when(reviews.review(eq("ABC-1"), any())).thenReturn(Judgement.failed("no tracker tool"));
      state.putTask("ABC-1", reviewPending);

      panel.review("ABC-1", reviewPending, act);

      verify(sources.reviewed(), never()).reviewed(any(), any());
    }
  }
}
