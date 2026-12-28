package dev.jagt.orchestrator.job.refine;

import static dev.jagt.orchestrator.job.refine.TestRefineSettingsBuilder.refineSettings;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.RequestProposer.OpenedRequests;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent.Kind;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.Removal;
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

class RequestProposerRemovalTest {

  private static final String REQUEST = "https://host.invalid/r/1";
  private static final Removal FIX = new Removal("stops-ci-loop", "https://host.invalid/r/0");

  @TempDir private Path data;

  private final ProposalRequests requests = mock(ProposalRequests.class);
  private final ProposalDrafts drafts = mock(ProposalDrafts.class);
  private final FakeClock clock = new FakeClock();
  private ClassLedger ledger;
  private RequestProposer proposer;

  @BeforeEach
  void proposerOverTheLedger() {
    ledger = new ClassLedger(new JsonMapper(), new Layout(data, null));
    proposer = new RequestProposer(drafts, requests, ledger, clock);
  }

  @Test
  @Tag("scenario:refine-requests/a-removal-is-proposed")
  void opensOneRequestToRemoveFixAndRecordsItRemoval() {
    when(drafts.removal(FIX, "docs/decisions/", 180))
        .thenReturn(new ProposalDrafts.Draft("Remove", "Body", Map.of("docs/decisions/r.md", "t")));
    when(requests.open(eq("proj"), eq("jagt/refine-remove-stops-ci-loop"), any()))
        .thenReturn(new Answer<>(Optional.of(REQUEST), TokenUsage.NONE));
    Settings homed =
        refineSettings()
            .withProject("proj")
            .withHomes(Map.of("architecture", List.of("docs/decisions/")))
            .build();

    OpenedRequests opened = proposer.removeFixes(homed, List.of(FIX));

    assertThat(opened).isEqualTo(OpenedRequests.one());
    assertThat(ledger.events())
        .containsExactly(new ClassEvent("stops-ci-loop", Kind.REMOVAL, clock.millis(), REQUEST));
  }

  @Test
  @Tag("scenario:refine-requests/a-removal-has-no-home")
  void opensNoRemovalRequestWhereHomesHoldNoArchitectureRow() {
    OpenedRequests opened =
        proposer.removeFixes(refineSettings().withProject("proj").build(), List.of(FIX));

    assertThat(opened).isEqualTo(OpenedRequests.none());
    verify(requests, never()).open(any(), any(), any());
  }
}
