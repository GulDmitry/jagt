package dev.jagt.orchestrator.job.refine;

import static dev.jagt.orchestrator.job.refine.TestRefineSettingsBuilder.refineSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.RequestProposer.OpenedRequests;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.ClassedItem;
import dev.jagt.orchestrator.job.refine.proposal.Cluster;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class RequestProposerDraftsTest {

  @TempDir private Path data;

  private final ProposalRequests requests = mock(ProposalRequests.class);
  private final ProposalDrafts drafts = mock(ProposalDrafts.class);
  private final Settings named = refineSettings().withProject("proj").build();
  private final Cluster cluster =
      new Cluster(
          "red-lint",
          "other",
          List.of(new ClassedItem("red-lint", "other", 1, "ABC-1", "red", "lint", "")),
          false,
          "");

  private RequestProposer proposer;

  @BeforeEach
  void proposerOverTheLedger() {
    proposer =
        new RequestProposer(
            drafts,
            requests,
            new ClassLedger(new JsonMapper(), new Layout(data, null)),
            new FakeClock());
  }

  @Test
  @Tag("scenario:refine-change/an-unproven-change-opens-no-request")
  void opensNoRequestForChangeTheReplayDoesNotProve() {
    when(drafts.of(any(), any()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "the change is red on the base too"));

    OpenedRequests opened =
        proposer.propose(named, List.of(new Proposal(cluster, "check", List.of("fitness.yml"))));

    assertThat(opened).isEqualTo(OpenedRequests.none());
    verify(requests, never()).open(any(), any(), any());
  }

  @Test
  @Tag("scenario:refine-change/an-unproven-change-opens-no-request")
  void warnsNamingTheClassAndTheCauseForChangeTheReplayDoesNotProve() {
    when(drafts.of(any(), any()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "the change is red on the base too"));

    try (FakeLogCapture log = new FakeLogCapture(RequestProposer.class)) {
      proposer.propose(named, List.of(new Proposal(cluster, "check", List.of("fitness.yml"))));

      assertThat(log.events())
          .singleElement()
          .extracting(ILoggingEvent::getKeyValuePairs)
          .satisfies(pairs ->
              assertThat(pairs)
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("key=red-lint", "cause=the change is red on the base too"));
    }
  }
}
