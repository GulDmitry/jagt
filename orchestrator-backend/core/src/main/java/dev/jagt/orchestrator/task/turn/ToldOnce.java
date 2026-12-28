package dev.jagt.orchestrator.task.turn;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/**
 * What was said to the human once, each fact with the key it was said for; a fact absent was never
 * said. A point is told by its id; a delivery of it to one channel is recorded under the point's id
 * and the channel's name, due until its answer settles it.
 */
public record ToldOnce(
    Map<Kind, String> entries, Map<String, String> points, Map<String, Recorded> deliveries) {

  private static final String POINTS = "points";

  private static final String DELIVERIES = "deliveries";

  private static final String SEPARATOR = "@";

  private static final String UNSAID = "0";

  public ToldOnce {
    Map<Kind, String> copy = new EnumMap<>(Kind.class);
    copy.putAll(entries);
    entries = Collections.unmodifiableMap(copy);
    points = Collections.unmodifiableMap(new TreeMap<>(points));
    deliveries = Collections.unmodifiableMap(new TreeMap<>(deliveries));
  }

  public static ToldOnce none() {
    return new ToldOnce(Map.of(), Map.of(), Map.of());
  }

  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
  static ToldOnce of(Map<String, Object> stored) {
    Map<Kind, String> read = new EnumMap<>(Kind.class);
    for (Kind kind : Kind.values()) {
      Object value = stored.get(kind.id);
      String text = value == null ? "" : String.valueOf(value);
      if (!text.isBlank() && !UNSAID.equals(text)) {
        read.put(kind, text);
      }
    }
    Map<String, String> told = new TreeMap<>();
    if (stored.get(POINTS) instanceof Map<?, ?> named) {
      named.forEach((id, key) -> told.put(String.valueOf(id), String.valueOf(key)));
    }
    return new ToldOnce(read, told, deliveriesOf(stored.get(DELIVERIES)));
  }

  private static Map<String, Recorded> deliveriesOf(@Nullable Object stored) {
    Map<String, Recorded> read = new TreeMap<>();
    if (stored instanceof Map<?, ?> named) {
      named.forEach((id, value) -> {
        if (value instanceof Map<?, ?> fields) {
          read.put(String.valueOf(id), recordedOf(fields));
        }
      });
    }
    return read;
  }

  private static Recorded recordedOf(Map<?, ?> fields) {
    Object since = fields.get("since");
    return new Recorded(
        String.valueOf(fields.get("key")),
        Boolean.TRUE.equals(fields.get("due")),
        since instanceof Number number ? number.longValue() : 0L);
  }

  @JsonValue
  Map<String, Object> ids() {
    Map<String, Object> byId = new TreeMap<>();
    entries.forEach((kind, key) -> byId.put(kind.id, key));
    if (!points.isEmpty()) {
      byId.put(POINTS, points);
    }
    if (!deliveries.isEmpty()) {
      byId.put(DELIVERIES, deliveries);
    }
    return byId;
  }

  public boolean isEmpty() {
    return entries.isEmpty() && points.isEmpty() && deliveries.isEmpty();
  }

  public boolean has(Kind kind) {
    return entries.containsKey(kind);
  }

  public String valueOf(Kind kind) {
    return entries.getOrDefault(kind, "");
  }

  public boolean said(Kind kind, String key) {
    return key.equals(entries.getOrDefault(kind, UNSAID));
  }

  public ToldOnce with(Kind kind, String key) {
    Map<Kind, String> next = new EnumMap<>(Kind.class);
    next.putAll(entries);
    next.put(kind, key);
    return new ToldOnce(next, points, deliveries);
  }

  public boolean saidPoint(String pointId, String key) {
    return key.equals(points.get(pointId));
  }

  public ToldOnce withPoint(String pointId, String key) {
    Map<String, String> next = new TreeMap<>(points);
    next.put(pointId, key);
    return new ToldOnce(entries, next, deliveries);
  }

  /** Whether the delivery of {@code pointId} for {@code key} to {@code channel} is on record. */
  public boolean recorded(String pointId, String channel, String key) {
    Recorded found = deliveries.get(pointId + SEPARATOR + channel);
    return saidPoint(pointId, key) || (found != null && found.key().equals(key));
  }

  /** The deliveries recorded and not yet settled, in the order of their ids. */
  public List<Due> due() {
    List<Due> due = new ArrayList<>();
    deliveries.forEach((id, recorded) -> {
      int at = id.indexOf(SEPARATOR);
      if (recorded.due() && at > 0) {
        due.add(
            new Due(id.substring(0, at), id.substring(at + 1), recorded.key(), recorded.since()));
      }
    });
    return due;
  }

  public ToldOnce withDue(String pointId, String channel, String key, long since) {
    return withDelivery(pointId, channel, new Recorded(key, true, since));
  }

  /** Settled only while {@code key} is the one on record: a newer standing stays due. */
  public ToldOnce withSettled(String pointId, String channel, String key) {
    Recorded found = deliveries.get(pointId + SEPARATOR + channel);
    if (found == null || !found.key().equals(key)) {
      return this;
    }
    return withDelivery(pointId, channel, new Recorded(key, false, found.since()));
  }

  private ToldOnce withDelivery(String pointId, String channel, Recorded recorded) {
    Map<String, Recorded> next = new TreeMap<>(deliveries);
    next.put(pointId + SEPARATOR + channel, recorded);
    return new ToldOnce(entries, points, next);
  }

  public ToldOnce without(Kind... kinds) {
    Map<Kind, String> next = new EnumMap<>(Kind.class);
    next.putAll(entries);
    Arrays.stream(kinds).forEach(next::remove);
    return new ToldOnce(next, points, deliveries);
  }

  /** One delivery on record: the standing's key, whether its answer is awaited, and since when. */
  public record Recorded(String key, boolean due, long since) {}

  /** A delivery whose answer is awaited. */
  public record Due(String point, String channel, String key, long since) {}

  public enum Kind {
    @JsonProperty("AUTO_REVIEW_WINDOW")
    REVIEW_WINDOW("windowElapsed", "AUTO_REVIEW_WINDOW"),
    @JsonProperty("AUTO_REVIEW_UNREADABLE")
    REVIEW_UNREAD("unreadable", "AUTO_REVIEW_UNREADABLE"),
    @JsonProperty("CONFLICT_REQUEST_GONE")
    REQUEST_GONE("conflictRequestGone", "CONFLICT_REQUEST_GONE"),
    PRE_SHIP_TREE("preShipTree", "PRE_SHIP_TREE"),
    PRE_SHIP_FAILED("preShipFailed", "PRE_SHIP_FAILED"),
    PRE_SHIP_COVERED("preShipCovered", "PRE_SHIP_COVERED"),
    EXHAUSTED("exhausted", "EXHAUSTED"),
    // No writer: a released state.json carries it and must read back whole.
    SILENCE("silence", "SILENCE"),
    VERIFY_FAILED("verifyFailed", "VERIFY_FAILED"),
    VERIFY_OUTPUT("verifyOutput", "VERIFY_OUTPUT");

    private final String id;
    private final String wire;

    Kind(String id, String wire) {
      this.id = id;
      this.wire = wire;
    }

    public String wire() {
      return wire;
    }
  }
}
