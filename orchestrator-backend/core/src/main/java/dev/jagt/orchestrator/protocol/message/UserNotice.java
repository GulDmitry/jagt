package dev.jagt.orchestrator.protocol.message;

import static dev.jagt.orchestrator.protocol.WireValues.absent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.protocol.Violation;
import java.util.List;

/** Something a human is to be told now, outside any task's own line. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UserNotice(String title, String message) implements Message {

  public static final Schema SCHEMA =
      Schema.of(
              "Send an OS push notification to the human. Never for a question: that is"
                  + " update_agent_status with outcome=question.")
          .text("title", "Defaults to 'jagt'.")
          .field(
              "message",
              "string",
              Need.REQUIRED,
              "One line, for a banner that is read in passing.");

  public UserNotice {
    title = absent(title);
    message = absent(message);
  }

  @Override
  public List<Violation> violations(MessageContext context) {
    return message == null
        ? List.of(new Violation("message", "required: a banner with no line says nothing"))
        : List.of();
  }
}
