package dev.jagt.orchestrator.job.refine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.RequestProposer.OpenedRequests;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedgerFailed;
import dev.jagt.orchestrator.job.refine.proposal.Removal;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class RefineJobTest {

  private final RefineSettings settings = mock(RefineSettings.class);
  private final RefineRun run = mock(RefineRun.class);
  private final RefineProposals proposals = mock(RefineProposals.class);
  private final RequestSettling settling = mock(RequestSettling.class);
  private final RequestProposer proposer = mock(RequestProposer.class);
  private final RefineJob job = new RefineJob(settings, run, proposals, settling, proposer);

  @Test
  @Tag("scenario:refine/the-role-is-off")
  void readsNothingWhileTheRoleIsOff() {
    when(settings.load()).thenReturn(Settings.defaults(false));

    job.run();

    verify(run, never()).collect(any(), any());
  }

  @Test
  void proposesTheProposalsDueAfterCollecting() {
    Settings on = Settings.defaults(true);
    when(settings.load()).thenReturn(on);
    when(run.due(on)).thenReturn(true);
    when(run.collect(any(), any())).thenReturn(List.of());
    when(proposals.due(on)).thenReturn(List.of());
    when(proposer.propose(on, List.of())).thenReturn(OpenedRequests.none());
    when(proposer.removeFixes(any(), any())).thenReturn(OpenedRequests.none());

    job.run();

    verify(proposer).propose(on, List.of());
  }

  @Test
  @Tag("scenario:refine-requests/a-request-cannot-be-opened")
  void faultsWithTheCauseOfRequestThatCannotBeOpened() {
    Settings on = Settings.defaults(true);
    when(settings.load()).thenReturn(on);
    when(run.due(on)).thenReturn(true);
    when(run.collect(any(), any())).thenReturn(List.of());
    when(proposer.propose(any(), any())).thenReturn(OpenedRequests.failed("push refused"));
    when(proposer.removeFixes(any(), any())).thenReturn(OpenedRequests.none());

    JobOutcome outcome = job.run();

    assertThat(outcome).isEqualTo(JobOutcome.faulted("push refused"));
  }

  @Test
  @Tag("scenario:refine-requests/a-removal-is-proposed")
  void proposesTheRemovalsDueAfterTheProposals() {
    Settings on = Settings.defaults(true);
    Removal removal = new Removal("a", "https://host.invalid/r/0");
    when(settings.load()).thenReturn(on);
    when(run.due(on)).thenReturn(true);
    when(run.collect(any(), any())).thenReturn(List.of());
    when(proposals.removals(on)).thenReturn(List.of(removal));
    when(proposer.propose(any(), any())).thenReturn(OpenedRequests.none());
    when(proposer.removeFixes(any(), any())).thenReturn(OpenedRequests.none());

    job.run();

    verify(proposer).removeFixes(on, List.of(removal));
  }

  @Test
  @Tag("scenario:refine-requests/proposals-are-made-once-per-interval")
  void proposesNothingWhereTheIntervalHasNotPassed() {
    Settings on = Settings.defaults(true);
    when(settings.load()).thenReturn(on);
    when(run.due(on)).thenReturn(false);

    job.run();

    verify(proposer, never()).propose(any(), any());
    verify(proposer, never()).removeFixes(any(), any());
  }

  @Test
  @Tag("scenario:refine/the-ledger-cannot-be-kept")
  void endsTheRunWithTheLedgersFailureWhereTheLedgerCannotBeKept() {
    when(settings.load()).thenReturn(Settings.defaults(true));
    when(run.collect(any(), any()))
        .thenThrow(new ClassLedgerFailed(Path.of("classes"), new RuntimeException("full")));

    assertThatThrownBy(job::run).isInstanceOf(ClassLedgerFailed.class);
  }
}
