package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class PanelAnswerTest {

  @TempDir private Path worktree;

  private final ChargedReviews reviews = mock(ChargedReviews.class);
  private final MasterBriefs briefs = mock(MasterBriefs.class);
  private final Judgement ready =
      new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);
  private final RoundSources sources = mock(RoundSources.class, RETURNS_DEEP_STUBS);
  private final ConfigFile.ArbiterConfig act =
      new ConfigFile.ArbiterConfig("act", null, null, null, null);
  private final QuotedRound emptyRead = new QuotedRound("", "", "", "", List.of(), "");

  private PanelAnswer panel;
  private TaskState inProgress;

  @BeforeEach
  void wirePanel() {
    panel = new PanelAnswer(reviews, briefs, sources);
    inProgress = TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.IN_PROGRESS).build();
    when(briefs.author()).thenReturn("");
    when(reviews.review(eq("ABC-1"), any())).thenReturn(ready);
    when(sources.quotes().question(inProgress)).thenReturn(Optional.of(emptyRead));
  }

  @Test
  void answersQuestionWithTheFindingsTheReviewerReturned() {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(reviews.review(eq("ABC-1"), any()))
        .thenReturn(
            new Judgement(
                "",
                Verdict.READY,
                List.of(new Finding("", "keep v2 beside v3", "", "blocking", "", "")),
                "",
                List.of(),
                "do proj drop the old keys",
                Press.NONE));

    QuestionAnswer decision =
        panel.answer("ABC-1", inProgress, "outcome=question — keep v2?", act, false);

    assertThat(decision)
        .isEqualTo(new PanelDecision("keep v2 beside v3", "do proj drop the old keys", Press.NONE));
  }

  @Test
  void answersWithTheMoveTheReviewerNamed() {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(reviews.review(eq("ABC-1"), any()))
        .thenReturn(
            new Judgement(
                "",
                Verdict.READY,
                List.of(new Finding("", "ship it, the tree is green", "", "noise", "", "")),
                "",
                List.of(),
                "",
                new Press.Move("ship")));

    QuestionAnswer decision =
        panel.answer("ABC-1", inProgress, "outcome=question — ship to push?", act, false);

    assertThat(decision)
        .isEqualTo(new PanelDecision("ship it, the tree is green", "", new Press.Move("ship")));
  }

  @Test
  void answersNothingWhereTheReviewerNamedNothing() {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(reviews.review(eq("ABC-1"), any()))
        .thenReturn(new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE));

    QuestionAnswer decision =
        panel.answer("ABC-1", inProgress, "outcome=question — keep v2?", act, false);

    assertThat(decision).isInstanceOf(PanelUndecided.class);
  }

  @Test
  void namesTheReviewersFailureAsWhyNothingWasDecided() {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(reviews.review(eq("ABC-1"), any()))
        .thenReturn(
            new Judgement(
                "stopped",
                Verdict.NOT_READY,
                List.of(new Finding("", "keep v2", "", "blocking", "", "")),
                "",
                List.of(),
                "",
                Press.NONE));

    QuestionAnswer decision =
        panel.answer("ABC-1", inProgress, "outcome=question — keep v2?", act, false);

    assertThat(decision).isEqualTo(new PanelUndecided("stopped"));
  }

  @Test
  void answersNothingWhereTheBriefOrWhatTheHumanSaidCouldNotBeRead() {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(sources.quotes().question(inProgress)).thenReturn(Optional.empty());

    QuestionAnswer decision =
        panel.answer("ABC-1", inProgress, "outcome=question — keep v2?", act, false);

    assertThat(decision).isInstanceOf(PanelUndecided.class);
    verify(reviews, never()).review(any(), any());
  }

  @Test
  void leavesTheQuestionToTheHumanWhereTheTrackerCouldNotSayAboutNamedTicket() {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(sources.quotes().named("ABC-1", "Is ABC-7 closed?"))
        .thenReturn(List.of(new NamedTickets.Fact("ABC-7", "", false)));

    QuestionAnswer decision = panel.answer("ABC-1", inProgress, "Is ABC-7 closed?", act, false);

    assertThat(decision).isEqualTo(new PanelUndecided("the tracker could not say about ABC-7"));
    verify(reviews, never()).review(any(), any());
  }

  @Test
  void givesTheMasterTheStatusJagtReadForNamedTicket() {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(sources.quotes().named("ABC-1", "Is ABC-7 closed?"))
        .thenReturn(List.of(new NamedTickets.Fact("ABC-7", "Done", true)));

    panel.answer("ABC-1", inProgress, "Is ABC-7 closed?", act, false);

    ArgumentCaptor<RoundReviewer.Round> asked = ArgumentCaptor.captor();
    verify(reviews).review(eq("ABC-1"), asked.capture());
    assertThat(asked.getValue().prompt())
        .contains("ABC-7: status \"Done\", at the stage that closes work: yes");
  }

  @Test
  void namesEveryWorktreeOfTheTaskToTheMasterAnsweringQuestion() {
    TaskState task = TaskStateBuilder.of("proj", "/wt/ABC-1-proj", TaskStatus.IN_PROGRESS).build();
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("judge hard"));
    when(sources.quotes().question(task)).thenReturn(Optional.of(emptyRead));
    when(reviews.review(eq("ABC-1"), any())).thenReturn(Judgement.failed("stopped"));

    panel.answer("ABC-1", task, "keep v2?", act, false);

    ArgumentCaptor<RoundReviewer.Round> asked = ArgumentCaptor.captor();
    verify(reviews).review(eq("ABC-1"), asked.capture());
    assertThat(asked.getValue().worktrees()).containsExactly(Path.of("/wt/ABC-1-proj"));
  }
}
