package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.assistant.RoundReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The model reads of the code reviewer. A read that failed is reported as its job's failure; a
 * third-party read comes back with the entry that charges it to the request.
 */
@Component
@RequiredArgsConstructor
public class ReviewReads {

  private final RoundReader rounds;
  private final JobFaults faults;

  /** A judgement and the entry that charges its read to the request. */
  record Charged(Judgement judged, LedgerEntry spent) {}

  Charged read(RoundReviewer.Round round) {
    Answer<Judgement> read = rounds.read(round);
    return new Charged(
        reported(read.facts().orElse(Judgement.failed("the review answered nothing"))),
        new LedgerEntry.Spent(read.usage().costUsd()));
  }

  void unread(Answer<?> read) {
    faults.faulted(read.failure().isBlank() ? "the request was unread" : read.failure());
  }

  Judgement reported(Judgement judged) {
    if (!judged.failure().isBlank()) {
      faults.faulted(judged.failure());
    }
    return judged;
  }
}
