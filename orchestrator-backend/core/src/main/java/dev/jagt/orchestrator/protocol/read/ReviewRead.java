package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.List;

/** What an answer about a review round has to hold before a round is relayed off it. */
public final class ReviewRead {

  public static final Schema SCHEMA =
      Schema.answer()
          .field("exists", "boolean", Need.REQUIRED, null)
          .field("failure", "string", Need.REQUIRED, null)
          .field("approved", "boolean", Need.REQUIRED, null)
          .choice(
              "pipelineStatus",
              List.of("success", "failed", "running", "none", "unknown"),
              Need.REQUIRED,
              null)
          .field("pipelineFailure", "string", Need.REQUIRED, null)
          .field("pipelineUrl", "string", Need.REQUIRED, null)
          .field("merged", "boolean", Need.REQUIRED, null)
          .field("closed", "boolean", Need.REQUIRED, null)
          .field("openedAt", "string", Need.REQUIRED, null)
          .field("threadsTotal", "integer", Need.REQUIRED, null)
          .texts("threads", Need.REQUIRED, null)
          .field("signedInAs", "string", Need.REQUIRED, null);

  private ReviewRead() {}

  /**
   * What went wrong belongs to a failing run or a listing not got: under any other verdict it
   * describes nothing.
   */
  public static List<Violation> violations(ReviewFacts facts) {
    String said =
        facts.pipeline().status() == null
            ? ""
            : facts.pipeline().status().strip().toLowerCase(java.util.Locale.ROOT);
    boolean wrong = said.contains("fail") || "unknown".equals(said);
    return facts.pipeline().failure().isBlank() || wrong
        ? List.of()
        : List.of(
            new Violation(
                "pipelineFailure",
                "given only where pipelineStatus is failed or unknown; it said "
                    + facts.pipeline().status()));
  }
}
