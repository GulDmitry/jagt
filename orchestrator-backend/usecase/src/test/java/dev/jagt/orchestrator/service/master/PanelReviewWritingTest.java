package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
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
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PanelReviewWritingTest {

  @TempDir private Path stateRoot;
  @TempDir private Path worktree;

  private final ChargedReviews reviews = mock(ChargedReviews.class);
  private final MasterBriefs briefs = mock(MasterBriefs.class);
  private final RoundSources sources = mock(RoundSources.class, RETURNS_DEEP_STUBS);
  private final ConfigFile.ArbiterConfig act =
      new ConfigFile.ArbiterConfig("act", null, null, null, null);

  private PanelReview panel;
  private TaskState reviewPending;

  @BeforeEach
  void wirePanel() {
    StateService state = stateService().withRoot(stateRoot).build();
    MasterReview stored = new MasterReview(new ReviewSeal(state));
    panel = new PanelReview(reviews, briefs, sources, stored, mock(RoleYields.class));
    reviewPending =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    QuotedRound emptyRead = new QuotedRound("", "", "", "", List.of(), "");
    when(sources.quotes().round("ABC-1", reviewPending)).thenReturn(Optional.of(emptyRead));
    when(briefs.author()).thenReturn("");
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("| QA | is it tested right |"));
    when(reviews.review(eq("ABC-1"), any()))
        .thenReturn(new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE));
    state.putTask("ABC-1", reviewPending);
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void answersGoneWhereTheCommitsCouldNotBeRecordedForTheRemovedWorktree() {
    ReviewedRounds kept = mock(ReviewedRounds.class);
    when(kept.reviewed(any(), any())).thenReturn(new Writing.Gone("/removed"));
    when(sources.reviewed()).thenReturn(kept);

    Writing written = panel.review("ABC-1", reviewPending, act);

    assertThat(written).isEqualTo(new Writing.Gone("/removed"));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void answersUnwrittenWhereTheCommitsCouldNotBeWritten() {
    ReviewedRounds kept = mock(ReviewedRounds.class);
    when(kept.reviewed(any(), any())).thenReturn(new Writing.Unwritten("disk full"));
    when(sources.reviewed()).thenReturn(kept);

    Writing written = panel.review("ABC-1", reviewPending, act);

    assertThat(written).isEqualTo(new Writing.Unwritten("disk full"));
  }

  @Test
  @Tag("scenario:master/a-verdict-that-could-not-be-stamped-again")
  void answersTheFailureAndAsksNoRoleWhereTheStandingVerdictCouldNotBeStamped() {
    when(sources.fingerprints().carried("ABC-1", reviewPending, ""))
        .thenReturn(Optional.of(new Writing.Unwritten("disk full")));

    Writing written = panel.review("ABC-1", reviewPending, act);

    assertThat(written).isEqualTo(new Writing.Unwritten("disk full"));
    verifyNoInteractions(reviews);
  }
}
