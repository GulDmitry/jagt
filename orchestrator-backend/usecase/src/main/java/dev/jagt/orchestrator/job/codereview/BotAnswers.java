package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.Digests;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.NotePoster;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.job.codereview.request.head.SubjectCheckout;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.NoteAnchor;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.Resolution;
import dev.jagt.orchestrator.service.CodeReviewSettings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Answers review bots: one answer per bot note, at most three per thread. A thread past the bound
 * stays unanswered until it resolves or the request closes; a thread whose newest note is the
 * reviewer's own is left. A request whose third-party reads cost the ceiling is not answered.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BotAnswers {

  static final int PER_THREAD = 3;

  private final RequestNotes notes;
  private final ReviewLedger ledger;
  private final CodeReviewPanel panel;
  private final SubjectCheckout checkout;
  private final NotePoster poster;

  public JobOutcome answer(Subject subject, CodeReviewSettings.Settings settings, String model) {
    RequestLedger request = ledger.request(subject.url());
    if (request.spentUp(settings.maxCostUsd())) {
      return JobOutcome.ran();
    }
    Answer<List<RequestNote>> read = notes.notes(subject.project(), subject.url());
    if (read.facts().isEmpty()) {
      return ReviewReads.unread(read);
    }
    Map<String, List<RequestNote>> threads = new LinkedHashMap<>();
    read.facts()
        .get()
        .forEach(note -> threads.computeIfAbsent(note.thread(), _ -> new ArrayList<>()).add(note));
    List<JobOutcome> outcomes = new ArrayList<>();
    threads.forEach((thread, inThread) -> {
      if (due(request, thread, inThread)) {
        if (!request.drafted(thread)) {
          panel.record(subject, List.of(new LedgerEntry.Drafted(thread, AuthorKind.BOT)));
        }
        outcomes.add(reply(subject, thread, inThread, model));
      }
    });
    return JobOutcome.settled(outcomes);
  }

  private static boolean due(RequestLedger request, String thread, List<RequestNote> inThread) {
    RequestNote newest = inThread.getLast();
    return newest.kind() == AuthorKind.BOT
        && newest.resolution() != Resolution.RESOLVED
        && request.answers(thread) < PER_THREAD;
  }

  private JobOutcome reply(
      Subject subject, String thread, List<RequestNote> inThread, String model) {
    Answer<RequestChange> change = notes.change(subject.project(), subject.url());
    if (change.facts().isEmpty()) {
      return ReviewReads.unread(change);
    }
    Optional<SubjectCheckout.Open> opened = checkout.open(subject, change.facts().get().headSha());
    if (opened.isEmpty()) {
      return JobOutcome.ran();
    }
    try (SubjectCheckout.Open open = opened.get()) {
      Judgement judged = panel.answer(subject, inThread, open.path(), model);
      if (!judged.failure().isBlank() || judged.findings().isEmpty()) {
        log.atWarn()
            .setMessage("code review answer failed")
            .addKeyValue("request", subject.url())
            .addKeyValue("thread", thread)
            .addKeyValue("cause", judged.failure().isBlank() ? "no answer" : judged.failure())
            .addKeyValue("effect", "the note is answered on the next read")
            .log();
        return ReviewReads.outcomeOf(judged);
      }
      RequestNote newest = inThread.getLast();
      String key = Digests.of(subject.url(), "answer", newest.id());
      NotePoster.Posting posting =
          poster.post(
              subject,
              new NotePoster.Note(
                  change.facts().get().headSha(),
                  key,
                  thread,
                  judged.findings().getFirst().issue(),
                  newest.id(),
                  NoteAnchor.NONE));
      panel.record(subject, posting.entries());
      return JobOutcome.ran();
    }
  }
}
