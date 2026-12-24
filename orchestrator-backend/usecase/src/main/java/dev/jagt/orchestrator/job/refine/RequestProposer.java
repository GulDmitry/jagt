package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.job.refine.ProposalDrafts.Draft;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent.Kind;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.job.refine.proposal.Removal;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Opens one request per proposal on {@code jagt/refine-<class>} and records {@code proposed}. A
 * proposal that cannot be drafted or opened stays {@code watching}, tried again next tick.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RequestProposer {

  static final String PREFIX = "jagt/refine-";

  private final ProposalDrafts drafts;
  private final ProposalRequests requests;
  private final ClassLedger ledger;
  private final Clock clock;
  private final JobFaults faults;

  /** The number of requests opened. */
  int propose(Settings settings, List<Proposal> due) {
    if (settings.project().isBlank()) {
      return 0;
    }
    int opened = 0;
    for (Proposal proposal : due) {
      opened += propose(settings, proposal);
    }
    return opened;
  }

  private int propose(Settings settings, Proposal proposal) {
    String key = proposal.cluster().key();
    return open(settings, key, PREFIX + key, Kind.PROPOSED, () -> drafts.of(settings, proposal));
  }

  /** The number of requests opened, each proposing the removal of an accepted fix. */
  int removeFixes(Settings settings, List<Removal> due) {
    List<String> folders = settings.homes().getOrDefault(ProposalDrafts.ARCHITECTURE, List.of());
    if (settings.project().isBlank() || folders.isEmpty()) {
      return 0;
    }
    int opened = 0;
    for (Removal removal : due) {
      opened +=
          open(
              settings,
              removal.key(),
              PREFIX + "remove-" + removal.key(),
              Kind.REMOVAL,
              () -> removal(settings, removal, folders.getFirst()));
    }
    return opened;
  }

  private Answer<Draft> removal(Settings settings, Removal removal, String folder) {
    return new Answer<>(
        Optional.of(drafts.removal(removal, folder, settings.unmatchedDays())), TokenUsage.NONE);
  }

  private int open(
      Settings settings, String key, String branch, Kind kind, Supplier<Answer<Draft>> drafted) {
    Answer<String> answer;
    try {
      Answer<Draft> draft = drafted.get();
      if (draft.facts().isEmpty()) {
        unproven(key, draft.failure());
        return 0;
      }
      answer = requests.open(settings.project(), branch, draft.facts().get());
    } catch (PortFailure | UncheckedIOException thrown) {
      faults.faulted(Causes.of(thrown));
      log.atWarn()
          .setMessage("refine request failed")
          .addKeyValue("key", key)
          .addKeyValue("cause", Causes.of(thrown))
          .addKeyValue("effect", "the class stays watching and the next tick tries again")
          .setCause(thrown)
          .log();
      return 0;
    }
    if (answer.facts().isEmpty() || answer.facts().get().isBlank()) {
      failed(key, answer.failure().isBlank() ? "the host opens no request" : answer.failure());
      return 0;
    }
    ledger.record(new ClassEvent(key, kind, clock.millis(), answer.facts().get()));
    log.atInfo()
        .setMessage("refine request opened")
        .addKeyValue("key", key)
        .addKeyValue("url", answer.facts().get())
        .log();
    return 1;
  }

  private void unproven(String key, String cause) {
    log.atWarn()
        .setMessage("refine change unproven")
        .addKeyValue("key", key)
        .addKeyValue("cause", cause.isBlank() ? "no draft" : cause)
        .addKeyValue("effect", "the class stays watching and the next run tries again")
        .log();
  }

  private void failed(String key, String cause) {
    faults.faulted(cause);
    log.atWarn()
        .setMessage("refine request failed")
        .addKeyValue("key", key)
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "the class stays watching and the next tick tries again")
        .log();
  }
}
