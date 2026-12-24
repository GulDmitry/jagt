package dev.jagt.orchestrator.job.refine.proposal;

import java.time.Instant;
import java.util.stream.Collectors;

/** The text of a proposal's decision record draft and of its request. */
public final class DecisionRecords {

  public static final String SIGNATURE =
      "Opened by the refine role of jagt; it merges nothing. Review before merging.";

  private DecisionRecords() {}

  /** The path of a draft named {@code name} under {@code folder}. */
  public static String file(String folder, String name) {
    return (folder.endsWith("/") ? folder : folder + "/") + name + ".md";
  }

  public static String record(String title, String evidence, String cause) {
    return "# "
        + title
        + "\n\n## Status\n\nProposed by jagt's refine role; a human decides it.\n\n## Evidence\n\n"
        + evidence
        + cause
        + "\n## Decision\n\nOpen.\n";
  }

  /** One line per item, each ending in a newline. */
  public static String items(Cluster cluster) {
    return cluster.items().stream()
        .map(DecisionRecords::line)
        .collect(Collectors.joining("\n", "", "\n"));
  }

  private static String line(ClassedItem item) {
    String task = item.task().isBlank() ? "no task" : item.task();
    return "- " + Instant.ofEpochMilli(item.at()) + ", " + task + ": " + item.subject();
  }
}
