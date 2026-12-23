package dev.jagt.orchestrator.protocol;

import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/** The wire spelling of what a report means, and the report a spelling claims. */
final class OutcomeWords {

  private OutcomeWords() {}

  static Stream<String> of(AgentReport kind) {
    return kind == AgentReport.PLAIN
        ? Stream.of(spelled(kind), "no_plan")
        : Stream.of(spelled(kind));
  }

  static String spelled(AgentReport kind) {
    return kind == AgentReport.PLAIN ? "progress" : kind.name().toLowerCase(Locale.ROOT);
  }

  static String spelledAll(Set<AgentReport> kinds) {
    return kinds.stream().map(OutcomeWords::spelled).sorted().collect(Collectors.joining(", "));
  }

  static String normalised(String outcome) {
    return outcome.strip().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
  }

  static AgentReport claimed(@Nullable String outcome) {
    if (outcome == null) {
      return AgentReport.PLAIN;
    }
    return switch (normalised(outcome)) {
      case "question" -> AgentReport.QUESTION;
      case "permission" -> AgentReport.PERMISSION;
      case "no_changes" -> AgentReport.NO_CHANGES;
      case "wait" -> AgentReport.WAIT;
      case null, default -> AgentReport.PLAIN;
    };
  }
}
