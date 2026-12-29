package dev.jagt.orchestrator.capability.ship;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.review.AiLine;
import java.util.Set;
import java.util.TreeSet;

final class ShipReplies {

  private static final String AI_LINE =
      " Open each posted reply with this line, verbatim, then a blank line: " + AiLine.TEXT;

  private static final String THREADS =
      " Resolve threads exactly as your `<review_replies>` rules say.\n";

  private ShipReplies() {}

  static String step(ConfigFile config, boolean personReplies) {
    String step = postingStep(config, personReplies);
    return config.codeReview().postReviewRepliesOrDefault()
        ? step.replace(THREADS, AI_LINE + THREADS)
        : step;
  }

  /** Names the blocks the board already posted, which the ship must not post again. */
  static String skipping(ConfigFile config, Set<String> postedNotes) {
    if (postedNotes.isEmpty() || !config.codeReview().postReviewRepliesOrDefault()) {
      return "";
    }
    return "These blocks were already posted from the board: NEVER post them again, leave them in"
        + " the file, answering notes "
        + String.join(", ", new TreeSet<>(postedNotes))
        + ".\n";
  }

  private static String postingStep(ConfigFile config, boolean personReplies) {
    if (!config.codeReview().postReviewRepliesOrDefault()) {
      return "Do NOT post any replies — LEAVE review_replies.md untouched for the human to post.\n";
    }
    if (config.codeReview().reviewReplyAuthorsOrEmpty().isEmpty()) {
      return "If review_replies.md exists, post each drafted reply to its thread, then delete it."
          + kinds(personReplies)
          + THREADS;
    }
    return "If review_replies.md exists, post a drafted reply ONLY where the note its block answers"
        + " is by an author matching (case-insensitive) any of: "
        + String.join(", ", config.codeReview().reviewReplyAuthorsOrEmpty())
        + ". Leave replies to OTHER authors as drafts (do NOT post them); delete only posted ones."
        + kinds(personReplies)
        + THREADS;
  }

  private static String kinds(boolean people) {
    return " Each block's `Author:` line names its kind:"
        + " NEVER post a `reviewer` or `unknown` block,"
        + (people
            ? " post a `bot` or `person` block."
            : " NEVER post a `person` block, post a `bot` block.")
        + " What you do not post stays in the file;"
        + " delete the file only once nothing is left in it.";
  }
}
