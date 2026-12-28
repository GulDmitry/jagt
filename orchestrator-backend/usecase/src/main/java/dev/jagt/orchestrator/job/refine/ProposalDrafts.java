package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.change.ChangeProofs;
import dev.jagt.orchestrator.job.refine.change.ProvenChange;
import dev.jagt.orchestrator.job.refine.proposal.Cluster;
import dev.jagt.orchestrator.job.refine.proposal.DecisionRecords;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.job.refine.proposal.Removal;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What a proposal writes and says. The home {@code architecture} is a decision record draft written
 * from the ledger alone, never code, so it needs no replay; the other homes are a model's change.
 */
@Component
@RequiredArgsConstructor
public class ProposalDrafts {

  static final String ARCHITECTURE = "architecture";

  private static final String UNKNOWN = "unknown: no model has named it yet";

  private final ConfigService configService;
  private final ChangeProofs proofs;

  /** The failure names why no draft stands; the class then stays {@code watching}. */
  public Answer<Draft> of(Settings settings, Proposal proposal) {
    if (ARCHITECTURE.equals(proposal.home())) {
      return new Answer<>(Optional.of(architecture(proposal)), TokenUsage.NONE);
    }
    ProjectConfig project = configService.load().projects().get(settings.project());
    if (project == null) {
      return Answer.failed(TokenUsage.NONE, settings.project() + " is not a project of jagt.yml");
    }
    return proofs
        .of(settings.project(), project, proposal, settings.replay())
        .map(change -> code(proposal, change));
  }

  private static Draft architecture(Proposal proposal) {
    Cluster cluster = proposal.cluster();
    String title = "Refine: " + cluster.key() + " recurred after its fix";
    return new Draft(
        title,
        description(proposal, "none: a decision record draft is not code", UNKNOWN),
        Map.of(
            DecisionRecords.file(proposal.paths().getFirst(), "refine-" + cluster.key()),
            DecisionRecords.record(
                title,
                DecisionRecords.items(cluster),
                "\n## Root cause\n\nUnknown: no model has named it yet.\n")));
  }

  /** A decision record draft proposing the removal of the fix a request made; never code. */
  Draft removal(Removal removal, String folder, int days) {
    String title = "Refine: remove the fix of " + removal.key();
    String evidence =
        "Class: "
            + removal.key()
            + "\nFix: "
            + removal.request()
            + "\nUnmatched: no item of the class for "
            + days
            + " days\n";
    return new Draft(
        title,
        evidence + "\n" + DecisionRecords.SIGNATURE,
        Map.of(
            DecisionRecords.file(folder, "refine-remove-" + removal.key()),
            DecisionRecords.record(title, evidence, "")));
  }

  private static Draft code(Proposal proposal, ProvenChange change) {
    return new Draft(
        "Refine: a " + proposal.home() + " for " + proposal.cluster().key(),
        description(proposal, change.replay(), change.rootCause()),
        change.files());
  }

  private static String description(Proposal proposal, String replay, String rootCause) {
    Cluster cluster = proposal.cluster();
    return "Class: "
        + cluster.key()
        + "\nKind: "
        + cluster.kind()
        + "\nHome: "
        + proposal.home()
        + "\nRoot cause: "
        + rootCause
        + "\nReplay: "
        + replay
        + (cluster.rejection().isBlank() ? "" : "\nRejected before: " + cluster.rejection())
        + "\n\nItems:\n"
        + DecisionRecords.items(cluster)
        + "\n"
        + DecisionRecords.SIGNATURE;
  }

  /** {@code files} by path in the repository. */
  public record Draft(String title, String description, Map<String, String> files) {}
}
