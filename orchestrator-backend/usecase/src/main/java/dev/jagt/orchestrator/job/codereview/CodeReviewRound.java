package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.Digests;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.NotePoster;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.job.codereview.request.ReviewLedger;
import dev.jagt.orchestrator.job.codereview.request.Subject;
import dev.jagt.orchestrator.job.codereview.request.head.DiffAnchors;
import dev.jagt.orchestrator.job.codereview.request.head.SubjectCheckout;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.codehost.review.NoteAnchor;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * One request read once per new head: the reviews a request gets scale with its size, one per new
 * head and at most 2 plus its changed lines over 500 (an estimate). A request nobody may be noted
 * on is never read, so no model is asked.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CodeReviewRound {

  private static final int BASE_REVIEWS = 2;
  private static final int LINES_PER_REVIEW = 500;

  private final RequestNotes notes;
  private final ReviewLedger ledger;
  private final CodeReviewPanel panel;
  private final SubjectCheckout checkout;
  private final NotePoster poster;

  public JobOutcome run(Subject subject, Settings settings, String model) {
    if (subject.own() || !settings.postOthers()) {
      return JobOutcome.ran();
    }
    RequestLedger request = ledger.request(subject.url());
    if (request.spentUp(settings.maxCostUsd())) {
      log.atDebug()
          .setMessage("code review spend ceiling reached")
          .addKeyValue("request", subject.url())
          .addKeyValue("limit", settings.maxCostUsd())
          .log();
      return JobOutcome.ran();
    }
    Answer<RequestChange> read = notes.change(subject.project(), subject.url());
    if (read.facts().isEmpty()) {
      log.atWarn()
          .setMessage("code review change unread")
          .addKeyValue("request", subject.url())
          .addKeyValue("cause", read.failure())
          .addKeyValue("effect", "the request is read again on the next tick")
          .log();
      return ReviewReads.unread(read);
    }
    RequestChange change = read.facts().get();
    if (change.state() != RequestState.OPEN) {
      log.atInfo()
          .setMessage("code review dropped a request that is over")
          .addKeyValue("request", subject.url())
          .addKeyValue("state", change.state())
          .log();
      return JobOutcome.ran();
    }
    if (settled(request, change)) {
      return JobOutcome.ran();
    }
    if (change.diff().lines().count() > settings.maxDiffLines()) {
      log.atInfo()
          .setMessage("code review skipped a large diff")
          .addKeyValue("request", subject.url())
          .addKeyValue("limit", settings.maxDiffLines())
          .log();
      panel.record(subject, List.of(read(change.headSha(), LedgerEntry.Read.Coverage.SKIPPED)));
      return JobOutcome.ran();
    }
    return judge(subject, change, settings, model);
  }

  private static boolean settled(RequestLedger request, RequestChange change) {
    List<String> heads = request.heads();
    return heads.contains(change.headSha())
        || request.failed(change.headSha())
        || heads.size() >= allowed(change);
  }

  static int allowed(RequestChange change) {
    long changed =
        change
            .diff()
            .lines()
            .filter(line ->
                (line.startsWith("+") && !line.startsWith("+++"))
                    || (line.startsWith("-") && !line.startsWith("---")))
            .count();
    return BASE_REVIEWS + (int) (changed / LINES_PER_REVIEW);
  }

  private JobOutcome judge(Subject subject, RequestChange change, Settings settings, String model) {
    Optional<SubjectCheckout.Open> opened = checkout.open(subject, change.headSha());
    if (opened.isEmpty()) {
      return JobOutcome.ran();
    }
    try (SubjectCheckout.Open open = opened.get()) {
      Judgement judged = panel.review(subject, change, open.path(), model, settings);
      if (!judged.failure().isBlank()) {
        log.atWarn()
            .setMessage("code review failed")
            .addKeyValue("request", subject.url())
            .addKeyValue("cause", judged.failure())
            .addKeyValue("effect", "the head stays unreviewed until it changes")
            .log();
        panel.record(subject, List.of(new LedgerEntry.Failed(change.headSha(), judged.failure())));
        return ReviewReads.outcomeOf(judged);
      }
      if (post(subject, change, judged.findings())) {
        panel.record(subject, List.of(read(change.headSha(), LedgerEntry.Read.Coverage.REVIEWED)));
      }
      return JobOutcome.ran();
    }
  }

  private static LedgerEntry read(String head, LedgerEntry.Read.Coverage coverage) {
    return new LedgerEntry.Read(head, coverage);
  }

  private boolean post(Subject subject, RequestChange change, List<Finding> findings) {
    for (Finding finding : findings) {
      if (finding.is(Finding.Severity.NOISE)) {
        continue;
      }
      NotePoster.Posting posting = postOne(subject, change, finding);
      panel.record(subject, posting.entries());
      if (posting.outcome() == NotePoster.Outcome.FAILED
          || posting.outcome() == NotePoster.Outcome.DROPPED) {
        return false;
      }
    }
    return true;
  }

  private NotePoster.Posting postOne(Subject subject, RequestChange change, Finding finding) {
    String head = change.headSha();
    String key = Digests.of(subject.url(), head, finding.file(), finding.anchor(), finding.kind());
    String threadKey = Digests.of(subject.url(), finding.file(), finding.anchor(), finding.kind());
    int line = DiffAnchors.lineOf(change.diff(), finding.file(), finding.anchor());
    return poster.post(
        subject,
        new NotePoster.Note(
            head, key, threadKey, text(finding), "", new NoteAnchor(finding.file(), line, head)));
  }

  static String text(Finding finding) {
    return finding.file().isBlank()
        ? finding.issue()
        : "`" + finding.file() + "`: " + finding.issue();
  }
}
