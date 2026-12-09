package dev.jagt.orchestrator.protocol;

import static dev.jagt.orchestrator.protocol.WireValues.blank;

import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.task.review.MergeRequestFacts;
import java.util.ArrayList;
import java.util.List;

/** What an answer about an open review request has to hold for a `resume` to act on it. */
public final class MergeRequestRead {

  public static final Schema SCHEMA =
      Schema.answer()
          .field("exists", "boolean", Need.REQUIRED, null)
          .field("failure", "string", Need.REQUIRED, null)
          .field("sourceBranch", "string", Need.REQUIRED, null)
          .field("targetBranch", "string", Need.REQUIRED, null)
          .field("title", "string", Need.REQUIRED, null);

  private MergeRequestRead() {}

  /**
   * A request that exists names both of its branches: a resume with one missing has no task to cut.
   */
  public static List<Violation> violations(MergeRequestFacts facts) {
    if (!facts.exists()) {
      return List.of();
    }
    List<Violation> found = new ArrayList<>();
    if (blank(facts.sourceBranch())) {
      found.add(
          new Violation("sourceBranch", "the branch the request is FROM; it becomes the task"));
    }
    if (blank(facts.targetBranch())) {
      found.add(
          new Violation(
              "targetBranch", "the branch the request is INTO; the next ship targets it"));
    }
    return List.copyOf(found);
  }
}
