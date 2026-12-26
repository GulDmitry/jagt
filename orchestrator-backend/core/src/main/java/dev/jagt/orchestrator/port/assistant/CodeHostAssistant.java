package dev.jagt.orchestrator.port.assistant;

import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.review.MergeRequestFacts;
import dev.jagt.orchestrator.task.review.ReviewFacts;

/** Reads a review request by URL on any code host. Every call is booked as it returns. */
public interface CodeHostAssistant {

  Billed<MergeRequestFacts> readMergeRequest(String mrUrl);

  /**
   * Checks state plus the threads of a review request still awaiting an answer; a slow, multi-call
   * read.
   */
  Billed<ReviewFacts> readReview(String mrUrl);
}
