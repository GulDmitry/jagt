package dev.jagt.orchestrator.job.refine;

import static dev.jagt.orchestrator.job.refine.TestRefineSettingsBuilder.refineSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.RequestProposer.OpenedRequests;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent.Kind;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.ClassedItem;
import dev.jagt.orchestrator.job.refine.proposal.Cluster;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class RequestProposerTest {

  private static final String REQUEST = "https://host.invalid/r/1";

  @TempDir private Path data;

  private final ProposalRequests requests = mock(ProposalRequests.class);
  private final ProposalDrafts drafts = mock(ProposalDrafts.class);
  private final FakeClock clock = new FakeClock();
  private final RefineSettings.Settings named = refineSettings().withProject("proj").build();
  private final Cluster cluster =
      new Cluster(
          "stops-ci-loop",
          "other",
          List.of(new ClassedItem("stops-ci-loop", "other", 1, "ABC-1", "stops", "ci loop", "")),
          true,
          "");
  private final Proposal architecture =
      new Proposal(cluster, "architecture", List.of("docs/decisions/"));
  private ClassLedger ledger;
  private RequestProposer proposer;

  @BeforeEach
  void proposerOverTheLedger() {
    ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));
    proposer = new RequestProposer(drafts, requests, ledger, clock);
    when(drafts.of(any(), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    new ProposalDrafts.Draft(
                        "Title", "Body", Map.of("docs/decisions/a.md", "text"))),
                TokenUsage.NONE));
  }

  @Test
  @Tag("scenario:refine-requests/a-recurred-class-is-due")
  void opensOneRequestOnTheClassBranchAndRecordsItProposed() {
    when(requests.open(eq("proj"), eq("jagt/refine-stops-ci-loop"), any()))
        .thenReturn(new Answer<>(Optional.of(REQUEST), TokenUsage.NONE));

    OpenedRequests opened = proposer.propose(named, List.of(architecture));

    assertThat(opened).isEqualTo(OpenedRequests.one());
    assertThat(ledger.events())
        .containsExactly(new ClassEvent("stops-ci-loop", Kind.PROPOSED, clock.millis(), REQUEST));
  }

  @Test
  @Tag("scenario:refine-requests/a-request-cannot-be-opened")
  void recordsNothingAndReportsTheFaultWhereTheRequestCannotBeOpened() {
    when(requests.open(any(), any(), any()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "push refused"));

    OpenedRequests opened = proposer.propose(named, List.of(architecture));

    assertThat(opened).isEqualTo(OpenedRequests.failed("push refused"));
    assertThat(ledger.events()).isEmpty();
  }

  @Test
  @Tag("scenario:refine-requests/a-request-cannot-be-opened")
  void recordsNothingWhereGitFailsWhileTheDraftIsPushed() {
    when(requests.open(any(), any(), any())).thenThrow(new PortFailure("git push failed"));

    OpenedRequests opened = proposer.propose(named, List.of(architecture));

    assertThat(opened.count()).isZero();
    assertThat(opened.failure()).contains("git push failed");
    assertThat(ledger.events()).isEmpty();
  }

  @Test
  @Tag("scenario:refine-requests/no-project-is-named-for-a-request")
  void opensNothingWhereNoProjectIsNamed() {
    proposer.propose(RefineSettings.Settings.defaults(true), List.of(architecture));

    verify(requests, never()).open(any(), any(), any());
  }
}
