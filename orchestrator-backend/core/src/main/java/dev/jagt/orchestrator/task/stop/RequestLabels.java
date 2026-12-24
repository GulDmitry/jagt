package dev.jagt.orchestrator.task.stop;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The label names a project's {@code requestLabels} gives each event of a request jagt put on the
 * host: {@code opened}, {@code merged} (merged with no change asked of it) and {@code
 * stopped.<trigger>}, the trigger of a stop in lower case. None for an event the map does not name.
 */
public record RequestLabels(@JsonValue Map<String, List<String>> byEvent) {

  public static final String OPENED = "opened";
  public static final String MERGED = "merged";
  public static final RequestLabels NONE = new RequestLabels(Map.of());

  private static final String STOPPED = "stopped.";

  @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
  public RequestLabels {
    byEvent = byEvent == null ? Map.of() : copy(byEvent);
  }

  /** The event of a stop of {@code trigger}. */
  public static String stopped(TaskStop.Trigger trigger) {
    return STOPPED + trigger.name().toLowerCase(Locale.ROOT);
  }

  /** The labels to set on {@code event}, none where none is configured. */
  public List<String> on(String event) {
    return byEvent.getOrDefault(event, List.of());
  }

  /** The keys of the map that name no event: a misspelt key sets nothing. */
  public List<String> unknownEvents() {
    Set<String> known =
        Stream.concat(
                Stream.of(OPENED, MERGED),
                Arrays.stream(TaskStop.Trigger.values()).map(RequestLabels::stopped))
            .collect(Collectors.toSet());
    return byEvent.keySet().stream().filter(event -> !known.contains(event)).toList();
  }

  private static Map<String, List<String>> copy(Map<String, List<String>> labels) {
    Map<String, List<String>> copy = new LinkedHashMap<>();
    labels.forEach(
        (event, names) -> copy.put(event, names == null ? List.of() : List.copyOf(names)));
    return Collections.unmodifiableMap(copy);
  }
}
