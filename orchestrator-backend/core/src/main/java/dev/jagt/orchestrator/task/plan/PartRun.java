package dev.jagt.orchestrator.task.plan;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

/**
 * One part of an approved plan as jagt holds it: what the plan declared, whether its session handed
 * back, the sessions started fresh for the context limit and the question it asks the human once
 * past the cap.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_DEFAULT)
public record PartRun(
    String id,
    String repo,
    String slice,
    List<String> after,
    @With boolean ended,
    @With int freshStarts,
    @With long freshStartAt,
    @With @Nullable String asks) {

  public PartRun {
    after = after == null ? List.of() : List.copyOf(after);
  }

  public static PartRun declared(String id, String repo, String slice, List<String> after) {
    return new PartRun(id, repo, slice, after, false, 0, 0, null);
  }

  public String windowKey(String taskId) {
    return taskId + "~" + id;
  }

  /** What a part is doing, as the board's hover names it. */
  public enum State {
    ENDED,
    ASKING,
    WAITING,
    RUNNING
  }

  public State stateIn(List<PartRun> parts) {
    if (ended) {
      return State.ENDED;
    }
    if (asks != null) {
      return State.ASKING;
    }
    return waitsFor(parts) ? State.WAITING : State.RUNNING;
  }

  public boolean waitsFor(List<PartRun> parts) {
    return parts.stream().anyMatch(other -> after.contains(other.id()) && !other.ended());
  }
}
