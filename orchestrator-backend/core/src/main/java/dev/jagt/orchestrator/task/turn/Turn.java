package dev.jagt.orchestrator.task.turn;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonValue;
import dev.jagt.orchestrator.task.text.ListTail;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Whose move a task waits on, since when, and the step that handed it over. {@code id} counts the
 * turns, a relay or a report starting the next; {@code marks} holds the last value each step
 * carried and what the session had last reported when it was relayed, one entry each per step, so
 * it is bounded; {@code run} when {@code step} was relayed, rounds running that answered one
 * unchanged report.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Turn(
    String step,
    long id,
    String digest,
    long since,
    @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> marks,
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Long> run) {

  public static final int MAX_RUN = 20;

  /** The mark holding why a session due to start waits; the card shows it as what it waits on. */
  public static final String START_WAITS = "start-waits";

  private static final String ANSWERS = ":answers";
  private static final String SENT = ":sent";

  public Turn {
    step = step == null ? "" : step;
    digest = digest == null ? "" : digest;
    marks = marks == null ? Map.of() : Map.copyOf(marks);
    run = run == null ? List.of() : List.copyOf(run);
  }

  public static Turn none() {
    return new Turn("", 0, "", 0, Map.of(), List.of());
  }

  /** From a relay until the session's next report, which empties the digest. */
  @JsonIgnore
  public boolean open() {
    return !digest.isEmpty();
  }

  /** The same step with the same facts, while the session still holds the turn it opened. */
  public boolean holds(String step, String digest) {
    return open() && this.step.equals(step) && this.digest.equals(digest);
  }

  /** No relay opened and no report closed a turn between the two; marks aside. */
  public boolean sameTurnAs(Turn other) {
    return id == other.id && since == other.since;
  }

  public boolean marked(String step, String value) {
    return value.equals(marks.get(step));
  }

  public @Nullable String mark(String step) {
    return marks.get(step);
  }

  public static String sentKey(String step) {
    return step + SENT;
  }

  /** What the session had last reported when this turn's step was relayed. */
  public String answered() {
    return marks.getOrDefault(step + ANSWERS, "");
  }

  /** The status the open step was sent at, unknown for a turn opened without one. */
  public @Nullable String sentAt() {
    return marks.get(sentKey(step));
  }

  /**
   * {@code answered} fingerprints the session's last report; a round answering another one starts
   * the run afresh.
   */
  public Turn relayed(String step, String digest, String answered, long now) {
    Map<String, String> grown = new HashMap<>(marks);
    grown.put(step, digest);
    grown.put(step + ANSWERS, answered);
    return new Turn(step, id + 1, digest, now, grown, ran(step, answered, now));
  }

  /**
   * A report closes the turn it answers and starts the next holder's; the step it answered stays on
   * record.
   */
  public Turn closed(long now) {
    return new Turn(step, id + 1, "", now, marks, run);
  }

  public Turn withMark(String step, String value) {
    return new Turn(this.step, id, digest, since, with(step, value), run);
  }

  public Turn withoutMark(String step) {
    Map<String, String> kept = new HashMap<>(marks);
    kept.remove(step);
    return new Turn(this.step, id, digest, since, kept, run);
  }

  private List<Long> ran(String step, String answered, long now) {
    boolean continues = this.step.equals(step) && answered.equals(marks.get(step + ANSWERS));
    List<Long> grown = new ArrayList<>(continues ? run : List.of());
    grown.add(now);
    return ListTail.last(grown, MAX_RUN);
  }

  private Map<String, String> with(String step, String value) {
    Map<String, String> grown = new HashMap<>(marks);
    grown.put(step, value);
    return grown;
  }

  public static String digestOf(String text) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash, 0, 16);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 missing for a text of " + text.length(), e);
    }
  }

  public sealed interface Holder {

    String ROLE_PREFIX = "role:";

    /** The one word a journal line keeps the holder as. */
    @JsonValue
    default String wire() {
      return switch (this) {
        case null -> throw new IllegalStateException("holder");
        case Fixed fixed -> fixed.name();
        case Role role -> ROLE_PREFIX + role.id();
      };
    }

    @JsonCreator
    static Holder fromWire(String wire) {
      return wire.startsWith(ROLE_PREFIX)
          ? new Role(wire.substring(ROLE_PREFIX.length()))
          : Fixed.valueOf(wire);
    }

    enum Fixed implements Holder {
      SESSION,
      /** The one role that acts where the human stands. */
      ARBITER,
      HUMAN,
      /** The code host: a pipeline or a reviewer. */
      CI,
      NOBODY
    }

    /** A checker whose read is running holds the turn. */
    record Role(String id) implements Holder {}
  }
}
