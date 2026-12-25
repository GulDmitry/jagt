package dev.jagt.orchestrator.task.ticket;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import java.util.List;

/** What the human keeps from the task or does with it: the verbs withheld, and the shelf. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Keeps(
    // The ids of the verbs the human withholds from this task, sorted; empty by default.
    @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> withheld,
    // Set aside by hand; only a take-back or the task's own end clears it.
    @JsonInclude(JsonInclude.Include.NON_DEFAULT) @JsonSetter(nulls = Nulls.AS_EMPTY)
        boolean shelved) {

  public Keeps {
    withheld = withheld == null ? List.of() : List.copyOf(withheld);
  }

  public static Keeps none() {
    return new Keeps(List.of(), false);
  }

  public Keeps withWithheld(List<String> ids) {
    return new Keeps(ids, shelved);
  }

  public Keeps withShelved(boolean on) {
    return new Keeps(withheld, on);
  }
}
