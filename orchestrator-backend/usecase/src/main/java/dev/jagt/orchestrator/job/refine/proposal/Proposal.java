package dev.jagt.orchestrator.job.refine.proposal;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A cluster, the home that would have stopped it and the paths a change there may write. */
public record Proposal(Cluster cluster, String home, List<String> paths) {

  /** In this order, the first home the {@code homes} mapping has a row for. */
  private static final List<String> ORDER = List.of("check", "rule", "skill", "brief");

  /** A class that recurred after its fix was accepted: a decision record draft, never code. */
  private static final List<String> RECURRED = List.of("architecture");

  /** Empty where the mapping has no row for any home: a class with no home gets no proposal. */
  public static Optional<Proposal> of(Cluster cluster, Map<String, List<String>> homes) {
    return (cluster.recurred() ? RECURRED : ORDER)
        .stream()
            .map(home -> new Proposal(cluster, home, homes.getOrDefault(home, List.of())))
            .filter(proposal -> !proposal.paths().isEmpty())
            .findFirst();
  }
}
