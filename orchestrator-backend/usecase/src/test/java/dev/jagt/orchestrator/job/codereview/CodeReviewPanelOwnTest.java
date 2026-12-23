package dev.jagt.orchestrator.job.codereview;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.assistant.RoundReader;
import dev.jagt.orchestrator.service.master.ChargedReviews;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CodeReviewPanelOwnTest {

  @TempDir private Path root;

  private final ChargedReviews charged = mock(ChargedReviews.class);
  private final Assistants assistants = mock(Assistants.class);
  private final OrchestratorPaths paths = mock(OrchestratorPaths.class);
  private final ReviewLedger ledger = mock(ReviewLedger.class);

  @Test
  void ownReadLeavesOutWhatTheReviewBeforeTheShipRaised() throws IOException {
    Files.createDirectories(root.resolve("roles/code-reviewer"));
    Files.writeString(root.resolve("roles/code-reviewer/brief.md.dist"), "the brief");
    when(paths.root()).thenReturn(root);
    Finding leak = new Finding("A.java", "leaks", "", "wrong", "close()", "resource");
    Finding gap = new Finding("B.java", "no test", "", "unproven", "run()", "test");
    when(charged.review(any(), any()))
        .thenReturn(
            new Judgement(
                "", Verdict.NOT_READY, List.of(leak, gap), "", List.of(), "", Press.NONE));
    StateService state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("shop", "/wt", TaskStatus.REVIEW_PENDING).build());
    PreShipCoverage coverage = new PreShipCoverage(state);
    coverage.raise("ABC-42", List.of(leak));
    Subject own = new Subject("shop", "https://h/a/b/7", "remote.example:a/b.git", "ABC-42");

    Judgement judged =
        new CodeReviewPanel(
                charged,
                paths,
                new ReviewReads(new RoundReader(assistants), new FakeJobFaults()),
                coverage,
                ledger)
            .review(own, RequestChange.defaults(), root, "", Settings.defaults());

    assertThat(judged.findings()).containsExactly(gap);
  }
}
