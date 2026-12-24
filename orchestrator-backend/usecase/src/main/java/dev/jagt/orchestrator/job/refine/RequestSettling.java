package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent;
import dev.jagt.orchestrator.job.refine.proposal.ClassEvent.Kind;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.Clusters;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Records the host's word on each open request: a proposal merged is accepted, closed is rejected;
 * a removal merged is removed, closed is kept. A closed request keeps the human's last note as its
 * reason.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RequestSettling {

  private static final int REASON_LIMIT = 300;

  private final RequestNotes notes;
  private final ClassLedger ledger;
  private final Clusters clusters;
  private final Clock clock;

  /** The number of classes settled; an unread request stays proposed and is read next tick. */
  int settle(Settings settings) {
    if (settings.project().isBlank()) {
      return 0;
    }
    int settled = 0;
    for (ClassEvent proposed : clusters.awaiting(ledger.events())) {
      settled += settle(settings.project(), proposed);
    }
    return settled;
  }

  private int settle(String project, ClassEvent proposed) {
    Answer<RequestChange> read = notes.change(project, proposed.detail());
    if (read.facts().isEmpty()) {
      unread(proposed, read.failure());
      return 0;
    }
    boolean removal = proposed.kind() == Kind.REMOVAL;
    return switch (read.facts().get().state()) {
      case MERGED -> record(proposed, removal ? Kind.REMOVED : Kind.ACCEPTED, "");
      case CLOSED -> closed(project, proposed, removal ? Kind.KEPT : Kind.REJECTED);
      case OPEN -> 0;
    };
  }

  private int closed(String project, ClassEvent proposed, Kind kind) {
    Answer<List<RequestNote>> read = notes.notes(project, proposed.detail());
    if (read.facts().isEmpty()) {
      unread(proposed, read.failure());
      return 0;
    }
    return record(proposed, kind, reason(read.facts().get()));
  }

  private int record(ClassEvent proposed, Kind kind, String reason) {
    ledger.record(new ClassEvent(proposed.key(), kind, clock.millis(), proposed.detail(), reason));
    return 1;
  }

  /** The newest note a person wrote, on one line and cut at {@link #REASON_LIMIT}. */
  private static String reason(List<RequestNote> all) {
    return all.reversed().stream()
        .filter(note -> note.kind() == AuthorKind.PERSON)
        .map(note -> note.body().replaceAll("\\s+", " ").strip())
        .filter(body -> !body.isEmpty())
        .map(body -> body.length() > REASON_LIMIT ? body.substring(0, REASON_LIMIT) : body)
        .findFirst()
        .orElse("");
  }

  private static void unread(ClassEvent proposed, String cause) {
    log.atWarn()
        .setMessage("refine request unread")
        .addKeyValue("key", proposed.key())
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "the class stays proposed and the request is read next tick")
        .log();
  }
}
