package dev.jagt.orchestrator.task.review;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.With;

/**
 * One review round: whether it is APPROVED, the latest pipeline result, and every discussion THREAD
 * still awaiting the agent's answer — one entry per thread, its notes pre-formatted oldest first as
 * {@code <author>: <body>}, so a reviewer answering a reply reads as the exchange it is. {@code
 * newestNotes} holds the host's ids of the newest note of each unresolved thread awaiting the
 * agent, set from the host's own read and never by the model. {@code awaitingReviewer} holds the
 * unresolved threads whose newest note is the agent's own. Plus {@code Pipeline.failure}, what the
 * host says went wrong when that result is a failure, or why the listing could not be got when it
 * is unknown. {@code exists=false} means the HOST says there is no such request — a read that
 * failed carries no facts at all, and no caller may merge the two. {@code openedAt} is the HOST's
 * stamp, 0 when unknown; jagt's own is never substituted, being wrong by days for a request a task
 * was resumed on. {@code Pipeline.url} is the address of the newest pipeline, blank when there is
 * none. {@code merged} is the HOST's word that the request was merged, whatever way it was. {@code
 * closed} is its word that the request was closed unmerged. {@code Discussion.omitted} counts the
 * awaiting threads the read left out past its cap, the oldest listed first.
 */
public record ReviewFacts(Request request, Pipeline pipeline, Discussion discussion) {

  /**
   * The same for two reads carrying the same host note ids, whatever the copied text; unknown where
   * there is none or any is blank.
   */
  public RoundKey noteKey() {
    return RoundKey.of(discussion.newestNotes().stream().distinct().sorted().toList());
  }

  /** The same round with {@code ids}, the host's, as its newest notes. */
  public ReviewFacts withNewestNotes(List<String> ids) {
    return new ReviewFacts(request, pipeline, discussion.withNewestNotes(ids));
  }

  public String noteFingerprint() {
    return noteKey().stored();
  }

  /** The same round with its checks left unsaid. */
  public ReviewFacts withoutChecks() {
    return new ReviewFacts(request, new Pipeline("", "", ""), discussion);
  }

  /**
   * The threads whose newest note is by {@code account}, and does not open with {@link AiLine} as
   * the note that opens the thread, moved to {@code awaitingReviewer}; blank moves none. A thread
   * left open keeps only the notes after the newest one by {@code account}.
   */
  public ReviewFacts answeredBy(String account) {
    List<String> open = new ArrayList<>();
    List<String> answered = new ArrayList<>(discussion.awaitingReviewer());
    for (int i = 0; i < discussion.threads().size(); i++) {
      if (newestAuthorIs(discussion.threads().get(i), account)) {
        answered.add(discussion.threads().get(i));
      } else {
        open.add(afterAnswerBy(account, discussion.threads().get(i)));
      }
    }
    return new ReviewFacts(
        request, pipeline, discussion.withThreads(open).withAwaitingReviewer(answered));
  }

  private static String afterAnswerBy(String account, String thread) {
    List<String> lines = thread.strip().lines().toList();
    int answer = -1;
    for (int i = 0; i < lines.size(); i++) {
      if (authorIs(lines.get(i), account)) {
        answer = i;
      }
    }
    if (answer < 0) {
      return thread;
    }
    List<String> kept = new ArrayList<>(answer > 0 ? lines.subList(0, 1) : List.of());
    kept.addAll(lines.subList(answer + 1, lines.size()));
    return String.join("\n", kept);
  }

  private static boolean authorIs(String note, String account) {
    String who = normal(account);
    int colon = note.indexOf(':');
    return !who.isEmpty() && colon > 0 && normal(note.substring(0, colon)).equals(who);
  }

  private static boolean newestAuthorIs(String thread, String account) {
    String who = normal(account);
    List<String> lines = thread.strip().lines().toList();
    String newest = lines.isEmpty() ? "" : lines.getLast();
    int colon = newest.indexOf(':');
    if (who.isEmpty() || colon <= 0 || !normal(newest.substring(0, colon)).equals(who)) {
      return false;
    }
    return !(AiLine.opens(newest.substring(colon + 1)) && opensThread(lines));
  }

  private static boolean opensThread(List<String> lines) {
    return lines.size() == 1 || (lines.size() == 2 && !lines.getFirst().contains(" "));
  }

  private static String normal(String author) {
    String stripped = author.strip();
    return (stripped.startsWith("@") ? stripped.substring(1) : stripped).toLowerCase(Locale.ROOT);
  }

  public record Request(
      boolean exists, boolean approved, boolean merged, boolean closed, long openedAt) {}

  @With
  public record Pipeline(String status, String failure, String url) {}

  public record Discussion(
      @With List<String> threads,
      @With List<String> awaitingReviewer,
      @With List<String> newestNotes,
      int omitted) {

    public Discussion {
      awaitingReviewer = List.copyOf(awaitingReviewer);
      newestNotes = List.copyOf(newestNotes);
    }
  }
}
