package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.assistant.RoundReader;
import dev.jagt.orchestrator.task.observe.PaidAnswer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The model reads of the code reviewer. A read that failed is its job's failure, answered as the
 * outcome the job returns; a third-party read comes back with the entry that charges it to the
 * request.
 */
@Component
@RequiredArgsConstructor
public class ReviewReads {

  private final RoundReader rounds;

  Charged read(RoundReviewer.Round round) {
    Answer<Judgement> read = rounds.read(round);
    return new Charged(
        read.facts().orElse(Judgement.failed("the review answered nothing")),
        new LedgerEntry.Spent(read.usage().costUsd()));
  }

  static JobOutcome unread(PaidAnswer<?, ?> read) {
    return JobOutcome.faulted(read.failure().isBlank() ? "the request was unread" : read.failure());
  }

  static JobOutcome outcomeOf(Judgement judged) {
    return judged.failure().isBlank() ? JobOutcome.ran() : JobOutcome.faulted(judged.failure());
  }

  /** A judgement and the entry that charges its read to the request. */
  record Charged(Judgement judged, LedgerEntry spent) {}
}
