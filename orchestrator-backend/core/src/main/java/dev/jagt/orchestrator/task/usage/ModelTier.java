package dev.jagt.orchestrator.task.usage;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The rungs, as a person reads them, a session may be moved up through, the one it started on
 * first, and the index of the one it runs on.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ModelTier(@JsonProperty("models") List<String> rungs, int rung) {

  public ModelTier {
    rungs = List.copyOf(rungs);
    rung = Math.max(0, Math.min(rung, rungs.size() - 1));
  }

  /**
   * The ladder above {@code start}: {@code start}, then every rung listed after it; a start no rung
   * names stands in for the first. Null where no rung is above.
   */
  public static @Nullable ModelTier above(String start, List<String> ladder) {
    int at = Math.max(0, ladder.indexOf(start));
    List<String> above = ladder.subList(Math.min(at + 1, ladder.size()), ladder.size());
    return above.isEmpty()
        ? null
        : new ModelTier(Stream.concat(Stream.of(start), above.stream()).toList(), 0);
  }

  @JsonIgnore
  public String current() {
    return rungs.get(rung);
  }

  @JsonIgnore
  public String configured() {
    return rungs.getFirst();
  }

  @JsonIgnore
  public boolean higher() {
    return rung + 1 < rungs.size();
  }

  @JsonIgnore
  public boolean raised() {
    return rung > 0;
  }

  public ModelTier raise() {
    return new ModelTier(rungs, rung + 1);
  }

  public ModelTier lower() {
    return new ModelTier(rungs, 0);
  }
}
