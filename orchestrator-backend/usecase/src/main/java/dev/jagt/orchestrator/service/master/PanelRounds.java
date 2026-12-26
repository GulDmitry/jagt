package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.List;

/** The read each role of a panel is asked: the shared quote, then its own scope of the round. */
final class PanelRounds {

  private PanelRounds() {}

  /** One round per role, quoting it only the diff its globs name. */
  static List<RoundReviewer.Round> of(
      String shared,
      String scope,
      String taskId,
      TaskState task,
      QuotedRound read,
      List<PanelRole> roles,
      String inheritedModel) {
    // Rules and format after the quote was tried 2026-10-18: same verdicts, $2.05 against $2.02
    // on the master eval.
    return roles.stream()
        .map(role ->
            new RoundReviewer.Round(
                roundFor(shared, scope, taskId, task, read, role),
                MasterPrompts.prompt(role),
                RoundSources.worktrees(task),
                role.modelOr(inheritedModel),
                RoundReviewer.Round.Reader.DECIDER,
                AssistantCallKind.MASTER_REVIEW))
        .toList();
  }

  private static String roundFor(
      String shared,
      String scope,
      String taskId,
      TaskState task,
      QuotedRound read,
      PanelRole role) {
    QuotedRound own = RoleDiffs.scoped(read, role);
    return shared
        + "\n\n"
        + scope
        + MasterPrompts.quote(taskId, task, own)
        + (own.equals(read) ? "" : RoleDiffs.SCOPED);
  }
}
