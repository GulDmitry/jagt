package dev.jagt.orchestrator.port.codehost;

import java.util.List;

/**
 * What the host itself reads of a request's unresolved threads, no model involved: the host's id of
 * the newest note of each thread awaiting an answer, the text of the {@code MAX_LISTED} oldest
 * unresolved threads in the form {@code ReviewFacts} reads, how many unresolved threads there are
 * in all, and the account the host's CLI acts as ({@code ""} where it does not say).
 */
public record OpenThreads(
    List<String> newestNotes, List<String> threads, int total, String signedInAs) {

  public static final int MAX_LISTED = 20;

  public static final OpenThreads NONE = new OpenThreads(List.of(), List.of(), 0, "");

  public OpenThreads {
    newestNotes = List.copyOf(newestNotes);
    threads = List.copyOf(threads);
  }

  /** The first {@code MAX_LISTED} of {@code unresolved}, oldest first, and their count. */
  public static OpenThreads of(
      List<String> newestNotes, List<String> unresolved, String signedInAs) {
    return new OpenThreads(
        newestNotes,
        unresolved.subList(0, Math.min(MAX_LISTED, unresolved.size())),
        unresolved.size(),
        signedInAs);
  }

  public int omitted() {
    return Math.max(0, total - threads.size());
  }
}
