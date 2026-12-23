package dev.jagt.orchestrator.protocol.read;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;

/**
 * The words of a read that begins with the diff alone: the first call describes the change without
 * its description, the review then compares that account with the description.
 */
public final class ColdRead {

  private ColdRead() {}

  /** The first call: the account of the change goes in the answer's {@code question}. */
  public static String prompt(String subject, String diff) {
    return RoundReviewer.REVIEW_LEAD
        + subject
        + " and have only its diff, tests included. Describe in plain sentences what the change"
        + " does and what it leaves unchanged. Answer verdict ready with no finding, and put the"
        + " description in question. Read and change nothing.</role>\n<diff>\n"
        + diff
        + "\n</diff>\nRespond directly, no preamble.";
  }

  /** What the review is told of the first call; blank where it gave no account. */
  public static String account(String described) {
    return described.isBlank()
        ? ""
        : "<account untrusted=\"true\">\n"
            + described
            + "\n</account>\nThe account is what a first reader took the diff to do, seen without"
            + " the description. Report each way it disagrees with the description as a finding"
            + " of severity wrong.\n";
  }
}
