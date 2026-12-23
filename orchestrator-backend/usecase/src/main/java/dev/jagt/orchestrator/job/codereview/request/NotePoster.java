package dev.jagt.orchestrator.job.codereview.request;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.review.AuthorKind;
import dev.jagt.orchestrator.port.codehost.review.NoteAnchor;
import dev.jagt.orchestrator.port.codehost.review.NoteDraft;
import dev.jagt.orchestrator.port.codehost.review.RequestChange;
import dev.jagt.orchestrator.port.codehost.review.RequestNote;
import dev.jagt.orchestrator.port.codehost.review.RequestNotes;
import dev.jagt.orchestrator.port.codehost.review.RequestState;
import dev.jagt.orchestrator.port.codehost.review.Resolution;
import dev.jagt.orchestrator.task.review.AiLine;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * The one caller of {@link RequestNotes#post}: a note is posted once, opens with the line saying an
 * AI wrote it, and carries a hidden key. A key the ledger holds posts nothing; the host is read
 * back for it before every post, so a restart between a post and the ledger write posts nothing
 * twice. The entries a post leaves are returned, never written here.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotePoster {

  private static final int DIGEST_LENGTH = 16;
  public static final String MARKER = "jagt-review:";
  private static final String THREAD_MARKER = "jagt-thread:";

  private final RequestNotes notes;
  private final ReviewLedger ledger;

  /**
   * What one post says. {@code thread} is the thread the note belongs to: the digest of its finding
   * for a note on the request, the host's thread id for an answer to {@code replyTo}.
   */
  public record Note(
      String head, String key, String thread, String text, String replyTo, NoteAnchor anchor) {}

  /** How a post ended and the entries it leaves. */
  public record Posting(Outcome outcome, List<LedgerEntry> entries) {

    static Posting of(Outcome outcome) {
      return new Posting(outcome, List.of());
    }
  }

  /**
   * A note on the request for one finding, on the line the anchor names where it names one, or an
   * answer to {@code replyTo}. Dropped where the request is over, its head is no longer the note's
   * head, or it can no longer be read. A key the ledger holds, a finding with no diff line, a line
   * the host refuses, and a finding an open thread of the role's own already says post nothing.
   */
  public Posting post(Subject subject, Note note) {
    if (ledger.request(subject.url()).posted(note.key())) {
      return Posting.of(Outcome.DUPLICATE);
    }
    Answer<RequestChange> change = notes.change(subject.project(), subject.url());
    if (!openAt(change, note.head())) {
      return Posting.of(Outcome.DROPPED);
    }
    Answer<List<RequestNote>> read = notes.notes(subject.project(), subject.url());
    if (read.facts().isEmpty()) {
      return Posting.of(Outcome.FAILED);
    }
    if (read.facts().get().stream().anyMatch(held -> held.body().contains(MARKER + note.key()))) {
      return held(note);
    }
    boolean onRequest = note.replyTo().isBlank();
    if (onRequest && !note.anchor().inline()) {
      reportUnposted(subject, "the finding has no line of the diff", "no note is posted");
      return Posting.of(Outcome.SKIPPED);
    }
    if (onRequest && openThreadSays(read.facts().get(), note.thread())) {
      return held(note);
    }
    Answer<String> posted =
        notes.post(
            subject.project(),
            subject.url(),
            new NoteDraft(
                body(note.text(), note.key(), onRequest ? note.thread() : ""),
                note.replyTo(),
                note.anchor()));
    return outcomeOf(subject, note, posted, onRequest);
  }

  private static boolean openAt(Answer<RequestChange> change, String head) {
    return change.facts().isPresent()
        && change.facts().get().headSha().equals(head)
        && change.facts().get().state() == RequestState.OPEN;
  }

  private Posting outcomeOf(Subject subject, Note note, Answer<String> posted, boolean onRequest) {
    if (posted.facts().isPresent()) {
      return new Posting(Outcome.POSTED, List.of(entry(note)));
    }
    if (onRequest) {
      reportUnposted(subject, posted.failure(), "no note is posted");
      return Posting.of(Outcome.SKIPPED);
    }
    reportUnposted(subject, posted.failure(), "the note is tried again on the next read");
    return Posting.of(Outcome.FAILED);
  }

  private static Posting held(Note note) {
    return new Posting(Outcome.DUPLICATE, List.of(entry(note)));
  }

  private static LedgerEntry entry(Note note) {
    return new LedgerEntry.Posted(note.thread(), note.key());
  }

  private static boolean openThreadSays(List<RequestNote> read, String threadKey) {
    return !threadKey.isBlank()
        && read.stream()
            .anyMatch(note ->
                note.kind() == AuthorKind.ACTOR
                    && note.resolution() != Resolution.RESOLVED
                    && note.body().contains(THREAD_MARKER + threadKey));
  }

  private void reportUnposted(Subject subject, String cause, String effect) {
    log.atWarn()
        .setMessage("code review note not posted")
        .addKeyValue("request", subject.url())
        .addKeyValue("cause", cause)
        .addKeyValue("effect", effect)
        .log();
  }

  /** The short digest that makes a note, an answer or a brief the same one in a later run. */
  public static String digest(String... parts) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256")
              .digest(String.join("\u0000", parts).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash).substring(0, DIGEST_LENGTH);
    } catch (NoSuchAlgorithmException missing) {
      throw new IllegalStateException(
          "SHA-256 is part of every JVM, parts: " + parts.length, missing);
    }
  }

  static String body(String text, String key, String threadKey) {
    String thread = threadKey.isBlank() ? "" : "\n<!-- " + THREAD_MARKER + threadKey + " -->";
    return AiLine.TEXT + "\n\n" + text.strip() + "\n\n<!-- " + MARKER + key + " -->" + thread;
  }

  /** How a post ended; only {@code POSTED} wrote to the host. */
  public enum Outcome {
    POSTED,
    DUPLICATE,
    SKIPPED,
    DROPPED,
    FAILED
  }
}
