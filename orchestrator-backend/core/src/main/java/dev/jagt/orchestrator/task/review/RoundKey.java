package dev.jagt.orchestrator.task.review;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.observe.RoundIds.OpenThread;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What a round is the same by: the host's ids, never a model's words. A round whose ids could not
 * be read is unknown, and an unknown is the same as nothing, itself included. There is no {@code
 * equals}: sameness is {@link #sameAs} alone.
 */
public final class RoundKey {

  private static final String THREAD = "thread ";
  private static final String HEAD = "head ";
  private static final String JOB = "job ";
  private static final RoundKey UNKNOWN = new RoundKey(List.of());

  private final List<String> facts;

  private RoundKey(List<String> facts) {
    this.facts = facts;
  }

  public static RoundKey unknown() {
    return UNKNOWN;
  }

  /** Unknown where the ids are unread or name nothing. */
  public static RoundKey of(RoundIds ids) {
    return ids instanceof RoundIds.Read read ? keyOf(read) : UNKNOWN;
  }

  private static RoundKey keyOf(RoundIds.Read read) {
    List<String> facts = new ArrayList<>();
    read.threads().stream()
        .sorted(Comparator.comparing((OpenThread open) -> open.thread().value()))
        .forEach(
            open -> facts.add(THREAD + open.thread().value() + " " + open.newestNote().value()));
    read.head().ifPresent(head -> facts.add(HEAD + head.value()));
    read.failingJobs().stream().map(job -> JOB + job.value()).sorted().forEach(facts::add);
    return facts.isEmpty() ? UNKNOWN : new RoundKey(List.copyOf(facts));
  }

  /** The key a {@link #stored()} text names; a blank text is unknown. */
  @JsonCreator
  public static RoundKey stored(String text) {
    return text == null || text.isBlank() ? UNKNOWN : new RoundKey(text.lines().toList());
  }

  /** Blank where unknown. */
  @JsonValue
  public String stored() {
    return String.join("\n", facts);
  }

  public boolean known() {
    return this != UNKNOWN;
  }

  public boolean sameAs(RoundKey other) {
    return known() && other.known() && facts.equals(other.facts);
  }

  /** Whether a failing job is part of the round. */
  public boolean red() {
    return facts.stream().anyMatch(fact -> fact.startsWith(JOB));
  }

  /** The newest note of each open thread, sorted by thread. */
  public List<String> noteIds() {
    return facts.stream()
        .filter(fact -> fact.startsWith(THREAD))
        .map(fact -> fact.substring(fact.lastIndexOf(' ') + 1))
        .toList();
  }
}
