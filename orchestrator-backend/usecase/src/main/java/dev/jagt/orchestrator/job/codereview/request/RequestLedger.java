package dev.jagt.orchestrator.job.codereview.request;

import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Drafted;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Ended;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Failed;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Opened;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Posted;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Read;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Signalled;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry.Spent;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the entries of one request say: every answer is derived here, none is stored. {@code taskId}
 * is blank for a request no task holds.
 */
public record RequestLedger(String url, String project, String taskId, List<LedgerEntry> entries) {

  private static final String TREE = "tree:";

  public RequestLedger {
    entries = List.copyOf(entries);
  }

  /** The key of the ledger a task's own change is read under, before any request holds it. */
  public static String treeKey(String taskId) {
    return TREE + taskId;
  }

  /** True for the ledger of a task's own change: no host holds a request at its key. */
  public boolean tree() {
    return url.startsWith(TREE);
  }

  public static RequestLedger of(String url, String project, String taskId) {
    return new RequestLedger(url, project, taskId, List.of());
  }

  static RequestLedger of(String url, List<LedgerEntry> entries) {
    return entries.stream()
        .filter(Opened.class::isInstance)
        .map(Opened.class::cast)
        .findFirst()
        .map(opened -> new RequestLedger(url, opened.project(), opened.taskId(), entries))
        .orElseGet(() -> new RequestLedger(url, "", "", entries));
  }

  public Subject holder() {
    return new Subject(project, url, "", taskId);
  }

  /** True where the change keyed {@code diffKey} was read. */
  public boolean read(String diffKey) {
    return entries.stream()
        .anyMatch(entry -> entry instanceof Read read && read.diffKey().equals(diffKey));
  }

  /** True where a read of the change keyed {@code diffKey} failed: it is paid once. */
  public boolean failed(String diffKey) {
    return entries.stream()
        .anyMatch(entry -> entry instanceof Failed failed && failed.diffKey().equals(diffKey));
  }

  public List<String> heads() {
    return entries.stream()
        .filter(Read.class::isInstance)
        .map(entry -> ((Read) entry).diffKey())
        .toList();
  }

  public boolean posted(String noteKey) {
    return entries.stream()
        .anyMatch(entry -> entry instanceof Posted posted && posted.noteKey().equals(noteKey));
  }

  /** The notes posted on {@code threadId}. */
  public int answers(String threadId) {
    return (int)
        entries.stream()
            .filter(entry -> entry instanceof Posted posted && posted.threadId().equals(threadId))
            .count();
  }

  /** True where the newest word of {@code threadId} is a draft no note has answered. */
  public boolean drafted(String threadId) {
    return pending().getOrDefault(threadId, false);
  }

  /** The threads whose newest word is a draft no note has answered, open on the host or not. */
  public Set<String> unanswered() {
    Set<String> unanswered = new LinkedHashSet<>();
    pending()
        .forEach((thread, drafted) -> {
          if (drafted) {
            unanswered.add(thread);
          }
        });
    return unanswered;
  }

  /** The threads still open on the host whose newest word is a draft no note has answered. */
  public Set<String> owed(Set<String> open) {
    Set<String> owed = new LinkedHashSet<>(unanswered());
    owed.retainAll(open);
    return owed;
  }

  /** The change was read or its read failed, and no draft is owed. */
  public boolean shipMayGo(String diffKey, Set<String> open) {
    return (read(diffKey) || failed(diffKey)) && owed(open).isEmpty();
  }

  /** The last counts the host showed per note. */
  public Map<String, String> counts() {
    Map<String, String> counts = new LinkedHashMap<>();
    entries.stream()
        .filter(Signalled.class::isInstance)
        .map(Signalled.class::cast)
        .forEach(signalled -> counts.put(signalled.noteKey(), signalled.counts()));
    return counts;
  }

  public double costUsd() {
    return entries.stream()
        .filter(Spent.class::isInstance)
        .mapToDouble(entry -> ((Spent) entry).costUsd())
        .sum();
  }

  public boolean spentUp(double ceilingUsd) {
    return costUsd() >= ceilingUsd;
  }

  public boolean ended() {
    return entries.stream().anyMatch(Ended.class::isInstance);
  }

  private Map<String, Boolean> pending() {
    Map<String, Boolean> pending = new LinkedHashMap<>();
    for (LedgerEntry entry : entries) {
      if (entry instanceof Drafted drafted) {
        pending.put(drafted.threadId(), true);
      } else if (entry instanceof Posted posted && !posted.threadId().isBlank()) {
        pending.put(posted.threadId(), false);
      }
    }
    return pending;
  }
}
