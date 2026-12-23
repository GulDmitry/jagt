package dev.jagt.orchestrator.job.codereview;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Round;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.RoundReader;
import dev.jagt.orchestrator.service.master.ChargedReviews;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class CodeReviewPanelColdReadTest {

  @TempDir private Path root;

  private final ChargedReviews charged = Mockito.mock(ChargedReviews.class);
  private final Assistants assistants = Mockito.mock(Assistants.class);
  private final RoundReviewer reviewer = Mockito.mock(RoundReviewer.class);
  private final OrchestratorPaths paths = Mockito.mock(OrchestratorPaths.class);
  private final ReviewLedger ledger = Mockito.mock(ReviewLedger.class);

  @Test
  @Tag("scenario:code-review/the-cold-read-compares-the-diff-alone-with-the-description")
  void firstCallSeesTheDiffAloneAndTheReviewIsToldItsAccount() throws Exception {
    Files.createDirectories(root.resolve("roles/code-reviewer"));
    Files.writeString(root.resolve("roles/code-reviewer/brief.md.dist"), "the brief");
    Mockito.when(paths.root()).thenReturn(root);
    Mockito.when(assistants.reviewer()).thenReturn(reviewer);
    Judgement account =
        new Judgement(
            "",
            Verdict.READY,
            List.of(),
            "It stops after one failed attempt.",
            List.of(),
            "",
            Press.NONE);
    Judgement review = new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);
    Mockito.when(reviewer.review(Mockito.any()))
        .thenReturn(new Answer<>(Optional.of(account), TokenUsage.NONE))
        .thenReturn(new Answer<>(Optional.of(review), TokenUsage.NONE));
    Subject other = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "");
    RequestChange change =
        RequestChange.defaults()
            .withDescription("it retries three times")
            .withDiff("+  if (++attempts >= 1) throw failed;");

    new CodeReviewPanel(
            charged,
            paths,
            new ReviewReads(new RoundReader(assistants), new FakeJobFaults()),
            new PreShipCoverage(stateService().withRoot(root).build()),
            ledger)
        .review(other, change, root, "", new Settings(true, true, 5000, 1.0, true));

    ArgumentCaptor<Round> rounds = ArgumentCaptor.forClass(Round.class);
    Mockito.verify(reviewer, Mockito.times(2)).review(rounds.capture());
    assertThat(rounds.getAllValues().get(0).prompt())
        .contains("++attempts >= 1")
        .doesNotContain("it retries three times");
    assertThat(rounds.getAllValues().get(1).prompt())
        .contains("it retries three times")
        .contains("It stops after one failed attempt.");
  }

  @Test
  @Tag("scenario:code-review/the-cold-read-is-off")
  void oneCallPerReadWhenTheColdReadIsOff() throws Exception {
    Files.createDirectories(root.resolve("roles/code-reviewer"));
    Files.writeString(root.resolve("roles/code-reviewer/brief.md.dist"), "the brief");
    Mockito.when(paths.root()).thenReturn(root);
    Mockito.when(assistants.reviewer()).thenReturn(reviewer);
    Judgement review = new Judgement("", Verdict.READY, List.of(), "", List.of(), "", Press.NONE);
    Mockito.when(reviewer.review(Mockito.any()))
        .thenReturn(new Answer<>(Optional.of(review), TokenUsage.NONE));
    Subject other = new Subject("shop", "https://h/a/b/7", "git@h:a/b.git", "");

    new CodeReviewPanel(
            charged,
            paths,
            new ReviewReads(new RoundReader(assistants), new FakeJobFaults()),
            new PreShipCoverage(stateService().withRoot(root).build()),
            ledger)
        .review(other, RequestChange.defaults(), root, "", Settings.defaults());

    ArgumentCaptor<Round> rounds = ArgumentCaptor.forClass(Round.class);
    Mockito.verify(reviewer, Mockito.times(1)).review(rounds.capture());
    assertThat(rounds.getValue().prompt()).doesNotContain("<account");
  }
}
