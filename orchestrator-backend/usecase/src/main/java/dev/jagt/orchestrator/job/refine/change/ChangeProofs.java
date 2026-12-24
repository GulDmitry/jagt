package dev.jagt.orchestrator.job.refine.change;

import dev.jagt.orchestrator.job.refine.change.ReplayProof.Target;
import dev.jagt.orchestrator.job.refine.proposal.ClassedItem;
import dev.jagt.orchestrator.job.refine.proposal.Proposal;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.ChangeDraft;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.git.ReplayCheckouts;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A change for a cluster, written by a model as text and never outside the proposal's paths. A
 * check or a rule is kept only when the replay proves it on the newest task's head; a skill or a
 * brief has no replay and is proven by the role's eval cases.
 */
@Component
@RequiredArgsConstructor
public class ChangeProofs {

  private static final int DIFF_CHARS = 40_000;

  private static final List<String> REPLAYED = List.of("check", "rule");

  private static final String EVAL = "none: proven by the cases of roleEval -Prole=refine";

  private final Assistants assistants;
  private final ReplayCheckouts checkouts;
  private final ReplayProof proof;
  private final ChangePrompt prompt;

  /**
   * The failure names why no change is proven; the class then stays watching. A {@link
   * dev.jagt.orchestrator.port.PortFailure} or {@link java.io.UncheckedIOException} where git or
   * the command fails is the caller's to report.
   */
  public Answer<ProvenChange> of(
      String projectKey, ProjectConfig project, Proposal proposal, Replay replay) {
    if (!REPLAYED.contains(proposal.home())) {
      return written(proposal);
    }
    if (replay.command().isEmpty()) {
      return failed(TokenUsage.NONE, "refine.yml names no replay.command");
    }
    Optional<String> ref =
        proposal.cluster().items().stream()
            .sorted(Comparator.comparingLong(ClassedItem::at).reversed())
            .map(ClassedItem::ref)
            .filter(name -> !name.isBlank())
            .findFirst();
    if (ref.isEmpty()) {
      return failed(TokenUsage.NONE, "no item of the class names a commit to replay on");
    }
    return proven(
        new Target(projectKey, project, checkouts.baseOf(project, ref.get()), ref.get()),
        proposal,
        replay);
  }

  private Answer<ProvenChange> written(Proposal proposal) {
    Answer<ChangeDraft> asked = asked(proposal, "");
    if (asked.facts().isEmpty()) {
      return failed(asked.usage(), noChange(asked));
    }
    ChangeDraft draft = asked.facts().get();
    String refused = refused(draft, proposal.paths());
    if (!refused.isEmpty()) {
      return failed(asked.usage(), refused);
    }
    return new Answer<>(
        Optional.of(new ProvenChange(draft.rootCause(), draft.files(), EVAL)), asked.usage());
  }

  private Answer<ChangeDraft> asked(Proposal proposal, String diff) {
    return assistants.routing().proposeChange(proposal.cluster().key(), prompt.of(proposal, diff));
  }

  private static String noChange(Answer<ChangeDraft> asked) {
    return asked.failure().isBlank() ? "the model gave no change" : asked.failure();
  }

  private Answer<ProvenChange> proven(Target target, Proposal proposal, Replay replay) {
    String diff = checkouts.diff(target.project(), target.base(), target.ref(), DIFF_CHARS);
    Answer<ChangeDraft> asked = asked(proposal, diff);
    if (asked.facts().isEmpty()) {
      return failed(asked.usage(), noChange(asked));
    }
    ChangeDraft draft = asked.facts().get();
    String refused = refusedWithTest(draft, proposal.paths());
    if (!refused.isEmpty()) {
      return failed(asked.usage(), refused);
    }
    String unproven = proof.unproven(target, draft.files(), draft.test(), replay);
    if (!unproven.isEmpty()) {
      return failed(asked.usage(), unproven);
    }
    return new Answer<>(
        Optional.of(new ProvenChange(draft.rootCause(), draft.files(), ReplayProof.said(target))),
        asked.usage());
  }

  private static String refusedWithTest(ChangeDraft draft, List<String> paths) {
    String refused = refused(draft, paths);
    return refused.isEmpty() && !isClassName(draft.test())
        ? "the named test is not a class name"
        : refused;
  }

  private static String refused(ChangeDraft draft, List<String> paths) {
    if (draft.files().isEmpty() || draft.rootCause().isBlank()) {
      return "the change holds no file or no root cause";
    }
    return draft.files().keySet().stream()
        .filter(file -> !within(file, paths))
        .findFirst()
        .map(file -> file + " is outside the paths of the home")
        .orElse("");
  }

  private static boolean isClassName(String name) {
    return !name.isEmpty()
        && Character.isLetter(name.charAt(0))
        && name.chars().allMatch(letter -> Character.isLetterOrDigit(letter) || letter == '_');
  }

  private static boolean within(String file, List<String> paths) {
    Path normal = Path.of(file).normalize();
    if (normal.isAbsolute() || normal.startsWith("..") || normal.toString().isEmpty()) {
      return false;
    }
    String name = normal.toString().replace('\\', '/');
    return paths.stream()
        .anyMatch(path -> path.endsWith("/") ? name.startsWith(path) : name.equals(path));
  }

  private static Answer<ProvenChange> failed(TokenUsage usage, String cause) {
    return Answer.failed(usage, cause);
  }
}
