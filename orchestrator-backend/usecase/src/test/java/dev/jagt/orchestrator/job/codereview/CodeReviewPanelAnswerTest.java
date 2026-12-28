package dev.jagt.orchestrator.job.codereview;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.RoundReader;
import dev.jagt.orchestrator.service.master.ChargedReviews;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class CodeReviewPanelAnswerTest {

  @TempDir private Path root;

  private final Assistants assistants = mock(Assistants.class);
  private final RoundReviewer reviewer = mock(RoundReviewer.class);
  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);
  private final ReviewLedger ledger = mock(ReviewLedger.class);
  private final Subject other = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "");
  private CodeReviewPanel panel;

  @BeforeEach
  void setUp() throws Exception {
    Files.createDirectories(root.resolve("roles/code-reviewer"));
    Files.writeString(root.resolve("roles/code-reviewer/brief.md.dist"), "the brief");
    when(paths.root()).thenReturn(root);
    when(assistants.reviewer()).thenReturn(reviewer);
    when(reviewer.review(any()))
        .thenReturn(new Answer<>(Optional.empty(), new TokenUsage(0, 0, 0, 0, 0.0)));
    panel =
        new CodeReviewPanel(
            mock(ChargedReviews.class),
            paths,
            new ReviewReads(new RoundReader(assistants)),
            new PreShipCoverage(stateService().withRoot(root).build()),
            ledger);
  }

  @Test
  void answerQuotesEveryNoteOfTheThreadInOrderToTheReader() {
    List<RequestNote> thread =
        List.of(
            RequestNote.defaults()
                .withId("1")
                .withKind(AuthorKind.ACTOR)
                .withAuthor("jagt-bot")
                .withBody("first note"),
            RequestNote.defaults()
                .withId("2")
                .withKind(AuthorKind.BOT)
                .withAuthor("lint-bot")
                .withBody("second note"));

    panel.answer(other, thread, root, "");

    ArgumentCaptor<RoundReviewer.Round> round = ArgumentCaptor.captor();
    verify(reviewer).review(round.capture());
    assertThat(round.getValue().prompt())
        .contains("ACTOR jagt-bot: first note\nBOT lint-bot: second note\n");
  }

  @Test
  void thirdPartyReadIsChargedToTheRequestsLedger() {
    when(reviewer.review(any()))
        .thenReturn(new Answer<>(Optional.empty(), new TokenUsage(1, 10, 0, 5, 0.75)));

    panel.review(other, RequestChange.defaults(), root, "", Settings.defaults());

    verify(ledger).append(other, new LedgerEntry.Spent(0.75));
  }

  @Test
  void openWritesTheOpenedEntryOfTheRequestToTheLedger() {
    Subject held = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "t1");

    panel.open(held);

    verify(ledger).append(held, new LedgerEntry.Opened("https://h/a/b/7", "shop", "t1"));
  }
}
