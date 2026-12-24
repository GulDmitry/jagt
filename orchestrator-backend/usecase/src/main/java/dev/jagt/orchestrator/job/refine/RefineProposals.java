package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedger;
import dev.jagt.orchestrator.job.refine.proposal.ClassedItem;
import dev.jagt.orchestrator.job.refine.proposal.Clusters;
import dev.jagt.orchestrator.job.refine.proposal.ItemClasses;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.job.refine.proposal.Removal;
import dev.jagt.orchestrator.job.refine.source.RefineItem;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Keeps each collected item under its class, and names the proposals the ledger makes due. */
@Component
@RequiredArgsConstructor
public class RefineProposals {

  private final ItemClasses classes;
  private final ClassLedger ledger;
  private final Clusters clusters;

  void record(List<RefineItem> items) {
    List<ClassedItem> classed = items.stream().map(classes::of).toList();
    ledger.append(classed);
  }

  List<Proposal> due(Settings settings) {
    return clusters
        .past(
            ledger.all(),
            ledger.events(),
            settings.threshold().requests(),
            settings.threshold().days())
        .stream()
        .flatMap(cluster -> Proposal.of(cluster, settings.homes()).stream())
        .limit(settings.maxProposals())
        .toList();
  }

  List<Removal> removals(Settings settings) {
    return clusters.unmatched(ledger.all(), ledger.events(), settings.unmatchedDays()).stream()
        .limit(settings.maxProposals())
        .toList();
  }
}
