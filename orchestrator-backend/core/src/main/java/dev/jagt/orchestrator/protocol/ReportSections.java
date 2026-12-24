package dev.jagt.orchestrator.protocol;

import static dev.jagt.orchestrator.protocol.WireValues.absent;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** The sections a hand-back owes its project's report template. */
final class ReportSections {

  private ReportSections() {}

  static Optional<Violation> violation(
      @Nullable TaskStatus reported, Map<String, String> given, List<String> template) {
    if (reported == null || !StageStatuses.awaitsReview(reported)) {
      return Optional.empty();
    }
    List<String> missing =
        template.stream().filter(section -> absent(given.get(section)) == null).toList();
    return missing.isEmpty()
        ? Optional.empty()
        : Optional.of(
            new Violation(
                "reportSections",
                "required with REVIEW_PENDING, the template's sections missing: " + missing));
  }
}
