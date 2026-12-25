package dev.jagt.orchestrator.service.master;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class PanelReviewQuoteTest {

  @TempDir private Path stateRoot;
  @TempDir private Path worktree;

  private final ChargedReviews reviews = mock(ChargedReviews.class);
  private final RoundSources sources = mock(RoundSources.class, RETURNS_DEEP_STUBS);
  private final MasterBriefs briefs = mock(MasterBriefs.class);
  private final ConfigFile.ArbiterConfig judge =
      new ConfigFile.ArbiterConfig("judge", null, null, null, null);
  private final Judgement ready =
      new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);

  private PanelReview panel;
  private TaskState reviewPending;

  @BeforeEach
  void wirePanel() {
    MasterReview stored =
        new MasterReview(new ReviewSeal(stateService().withRoot(stateRoot).build()));
    panel = new PanelReview(reviews, briefs, sources, stored, mock(RoleYields.class));
    reviewPending =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.REVIEW_PENDING).build();
    when(briefs.author()).thenReturn("");
    when(sources.quotes().round("ABC-1", reviewPending))
        .thenReturn(Optional.of(new QuotedRound("", "", "", "", List.of(), "")));
    when(reviews.review(eq("ABC-1"), any())).thenReturn(ready);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = ';',
      value = {
        "false;call any premise resting on the ticket unproven",
        "true;Read the ticket with your MCP tools"
      })
  void tellsReviewerWhatToDoWithTheTicketTheRoundDoesNotQuote(boolean loadsServer, String told) {
    when(briefs.master(eq("ABC-1"), any())).thenReturn(Optional.of("| QA | is it tested right |"));
    when(sources.ticket().now()).thenReturn(new TicketReach(loadsServer, ""));
    when(reviews.review(eq("ABC-1"), any())).thenReturn(Judgement.failed("stopped"));

    panel.review("ABC-1", reviewPending, judge);

    ArgumentCaptor<RoundReviewer.Round> round = ArgumentCaptor.captor();
    verify(reviews).review(eq("ABC-1"), round.capture());
    assertThat(round.getValue().shared()).doesNotContain("tracker tools").contains(told);
  }

  @Test
  @Tag("scenario:review/a-changed-file-the-plan-does-not-list")
  void givesEveryRoleTheRoundAsTheSamePrefixSoItIsReadFromCache() {
    when(briefs.master(eq("ABC-1"), any()))
        .thenReturn(
            Optional.of(
                """
                | role | question |
                | chaplain | should it exist |
                | developer | is the code right |\
                """));
    when(sources.scope().of(reviewPending))
        .thenReturn("<plan_scope>\n- src/Other.java\n</plan_scope>\n");
    when(sources.quotes().round("ABC-1", reviewPending))
        .thenReturn(Optional.of(new QuotedRound("", "", "+int x;\n", "", List.of(), "")));
    when(reviews.review(eq("ABC-1"), any())).thenReturn(Judgement.failed("stopped"));

    panel.review("ABC-1", reviewPending, judge);

    ArgumentCaptor<RoundReviewer.Round> round = ArgumentCaptor.captor();
    verify(reviews, times(2)).review(eq("ABC-1"), round.capture());
    assertThat(round.getAllValues())
        .extracting(RoundReviewer.Round::shared)
        .containsOnly(round.getAllValues().getFirst().shared())
        .allMatch(shared -> shared.contains("<diff>\n+int x;\n</diff>"))
        .allMatch(
            shared -> shared.contains("<plan_scope>\n- src/Other.java\n</plan_scope>\nThe round"));
  }
}
