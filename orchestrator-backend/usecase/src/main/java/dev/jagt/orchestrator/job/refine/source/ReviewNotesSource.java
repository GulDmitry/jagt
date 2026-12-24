package dev.jagt.orchestrator.job.refine.source;

import dev.jagt.orchestrator.port.host.layout.CodeReviewPaths;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * The code reviewer's notes that did not stand, as its statistics record them: a note or reply a
 * human rated down, with the reason, and a note the session did not fix, answered no change or left
 * a question.
 */
@Component
@RequiredArgsConstructor
class ReviewNotesSource implements RefineSource {

  private static final String UNKNOWN = "unknown";

  private static final Set<String> UNFIXED = Set.of("no-change", "question");

  private final RecordLines lines;
  private final CodeReviewPaths codeReview;

  @Override
  public String id() {
    return "review-notes";
  }

  @Override
  public List<RefineItem> since(long cursor) {
    return lines.since(codeReview.stats(), cursor, this::unstood);
  }

  private Optional<RefineItem> unstood(JsonNode line) {
    return subject(line).map(subject -> item(line, subject));
  }

  private RefineItem item(JsonNode line, String subject) {
    return new RefineItem(
        id(),
        Instant.parse(line.path("at").asString("")).toEpochMilli(),
        line.path("request").asString(""),
        subject,
        "");
  }

  private static Optional<String> subject(JsonNode line) {
    if (line.path("dislikes").asInt(0) > 0) {
      String reason = line.path("reason").asString("");
      return Optional.of(reason.isBlank() ? UNKNOWN : reason);
    }
    String resolution = line.path("resolution").asString("");
    boolean unfixedNote =
        "note".equals(line.path("kind").asString("")) && UNFIXED.contains(resolution);
    return unfixedNote ? Optional.of("not fixed, " + resolution) : Optional.empty();
  }
}
