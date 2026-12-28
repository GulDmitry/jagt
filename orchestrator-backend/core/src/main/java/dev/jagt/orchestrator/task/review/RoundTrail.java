package dev.jagt.orchestrator.task.review;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.text.ListTail;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The rounds relayed into a task since {@code since}, the last lift; {@code unread} the causes of
 * the reads that ended unread since the last readable round, oldest first.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record RoundTrail(
    List<Round> rounds,
    long since,
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Observation.Cause> unread) {

  public static final int MAX_ROUNDS = 20;

  public RoundTrail {
    rounds = rounds == null ? List.of() : List.copyOf(rounds);
    unread = unread == null ? List.of() : List.copyOf(unread);
  }

  public RoundTrail(List<Round> rounds, long since) {
    this(rounds, since, List.of());
  }

  public static RoundTrail none() {
    return new RoundTrail(List.of(), 0);
  }

  public static RoundTrail liftedAt(long now) {
    return new RoundTrail(List.of(), now);
  }

  public RoundTrail withoutLast() {
    return rounds.isEmpty()
        ? this
        : new RoundTrail(rounds.subList(0, rounds.size() - 1), since, unread);
  }

  public RoundTrail withRound(Round round) {
    List<Round> grown = new ArrayList<>(rounds);
    grown.add(round);
    return new RoundTrail(ListTail.last(grown, MAX_ROUNDS), since, unread);
  }

  public RoundTrail withUnread(Observation.Cause cause) {
    List<Observation.Cause> grown = new ArrayList<>(unread);
    grown.add(cause);
    return new RoundTrail(rounds, since, ListTail.last(grown, MAX_ROUNDS));
  }

  public RoundTrail withoutUnread() {
    return unread.isEmpty() ? this : new RoundTrail(rounds, since);
  }

  /** The round's key is the last round's, with the checks not red then nor now. */
  public boolean noNewNote(RoundKey key) {
    return !rounds.isEmpty() && rounds.getLast().key().sameAs(key) && !key.red();
  }

  /** A thread's newest note that the last round did not carry; a head or a failing job is none. */
  public boolean newNotes(RoundKey key) {
    Set<String> last =
        rounds.isEmpty() ? Set.of() : new HashSet<>(rounds.getLast().key().noteIds());
    return key.noteIds().stream().anyMatch(id -> !last.contains(id));
  }

  /**
   * The notes of {@code key} told as new or unchanged against the last round's; blank before a
   * second round or where no note id is known.
   */
  public String sinceLast(RoundKey key) {
    if (rounds.isEmpty() || key.noteIds().isEmpty()) {
      return "";
    }
    Set<String> last = new HashSet<>(rounds.getLast().key().noteIds());
    long fresh = key.noteIds().stream().filter(id -> !last.contains(id)).count();
    long kept = key.noteIds().size() - fresh;
    List<String> told = new ArrayList<>();
    if (fresh > 0) {
      told.add("new notes: " + fresh);
    }
    if (kept > 0) {
      told.add("still open, unchanged: " + kept);
    }
    return "Since the last round — " + String.join("; ", told) + ".";
  }

  /** The last round relayed was answered by a plan instead of the work, so it was not done. */
  public boolean divertedToPlan(List<StatusChange> history) {
    return !rounds.isEmpty()
        && history.stream()
            .anyMatch(
                change -> change.status().holdsPlan() && change.at() >= rounds.getLast().at());
  }

  /** No round relayed carried an open thread or a red check: no change was asked of the work. */
  public boolean askedNoChange() {
    return rounds.stream().noneMatch(round -> round.threads() > 0 || round.key().red());
  }

  public boolean relayed(String digest) {
    return !rounds.isEmpty() && rounds.getLast().digest().equals(digest);
  }

  /** {@code key} is the round's host ids; unknown for a round stored before keys. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  public record Round(long at, int threads, String digest, RoundKey key) {

    public Round {
      key = key == null ? RoundKey.unknown() : key;
    }
  }
}
