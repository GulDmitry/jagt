package dev.jagt.orchestrator.protocol.message;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Violation;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Anything that crosses into jagt from outside. Judged before it is acted on, never after, and
 * judged in ONE place so that no caller can be the one that forgot.
 */
@FunctionalInterface
public interface Message {

  /** Every rule broken, field and consistency together; empty means the message can be acted on. */
  List<Violation> violations(MessageContext context);

  /** The sender's reason ({@link Why}), null where the message asks for none. */
  default @Nullable String why() {
    return null;
  }

  /**
   * What goes back to whoever sent it. A refusal is a correction — the sender's next move is the
   * same message with every line fixed — so it names each field and what was expected there.
   */
  static String refusal(List<Violation> violations) {
    return "This message was not accepted. Fix every line and send it again:\n"
        + violations.stream().map(Violation::toString).collect(Collectors.joining("\n"));
  }
}
