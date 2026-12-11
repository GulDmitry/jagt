package dev.jagt.orchestrator.adapter.assistant;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.OneLine;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/** The one-line causes a failed headless call reports. */
final class ReplyErrors {

  private ReplyErrors() {}

  static Optional<String> gateFailure(
      @Nullable JsonNode replied, boolean refused, Optional<String> unheard) {
    if (replied == null
        || replied.path("structured_output").isObject()
        || !(refused || unheard.isPresent())) {
      return Optional.empty();
    }
    JsonNode denials = replied.path("permission_denials");
    String error = denials.isArray() && !denials.isEmpty() ? oneLine(denials.toString()) : "none";
    return Optional.of(
        "the read gate refused the run's calls: "
            + unheard.orElse("a call was refused")
            + "; denied: "
            + error);
  }

  /** The CLI's own error text leads: stdout's envelope opens with counters that fill the clip. */
  static String failureText(Processes.Result result, @Nullable JsonNode envelope) {
    String said = envelope == null ? "" : errorOf(envelope);
    if (!said.isBlank()) {
      return said;
    }
    return result.stderr().isBlank() ? result.stdout() : result.stderr();
  }

  /** An error with a blank result still names its subtype and what ended its run. */
  static String errorOf(JsonNode envelope) {
    String result = envelope.path("result").asString("");
    return result.isBlank()
        ? String.join(
            ", ",
            Stream.of("subtype", "terminal_reason")
                .map(key -> envelope.path(key).asString(""))
                .filter(said -> !said.isBlank())
                .toList())
        : result;
  }

  /**
   * `%kvp` quotes a value but escapes nothing, so a multi-line stderr would break the console line
   * apart.
   */
  static @Nullable String oneLine(@Nullable String value) {
    return OneLine.clipped(value == null ? "" : value.replace('"', '\''));
  }
}
