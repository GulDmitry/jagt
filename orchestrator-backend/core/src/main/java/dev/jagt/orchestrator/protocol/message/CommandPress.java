package dev.jagt.orchestrator.protocol.message;

import static dev.jagt.orchestrator.protocol.WireValues.absent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.protocol.Violation;
import java.util.List;

/** One command no task owns, with what a human types after it. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CommandPress(String verb, String tail) implements Message {

  public static Schema schema(String description) {
    return Schema.of(description)
        .field("verb", "string", Need.REQUIRED, "The command's id, as `help` lists it.")
        .text("tail", "What a human types after the verb; left out where it takes nothing.");
  }

  public CommandPress {
    verb = absent(verb);
    tail = tail == null ? "" : tail.strip();
  }

  @Override
  public List<Violation> violations(MessageContext context) {
    return verb == null
        ? List.of(new Violation("verb", "required: the command to run"))
        : List.of();
  }
}
