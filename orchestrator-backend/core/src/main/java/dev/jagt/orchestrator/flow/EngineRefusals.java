package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.flow.session.Silence;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;

/** The gates a press passes before its work runs, each answering a refusal with a sentence. */
@RequiredArgsConstructor
final class EngineRefusals {

  private final FlowRules rules;
  private final FactSources sources;

  void vetLine(TaskAction action, TaskCapability capability, @Nullable String line) {
    if (line != null) {
      if (!action.takesLine()) {
        throw Refusal.byState(action.id() + " takes no line");
      }
      capability.vetLine(line);
    }
  }

  @Nullable Outcome declinedQuietly(String taskId, TaskState task, TaskAction action, Facts facts) {
    Facts pressed = pressed(facts, taskId);
    ActionOrigin by = sources.pressedBy();
    if (rules.allows(task.standing().status(), action, pressed, by)) {
      return null;
    }
    Decline decline =
        rules
            .declined(task.standing().status(), action, pressed, by)
            .orElseThrow(() -> notAvailable(taskId, task, action, facts));
    if (decline.quiet()) {
      return Outcome.nothing(action.id() + " " + taskId + ": " + decline.why());
    }
    throw Refusal.byState(action.id() + " " + taskId + " refused: " + decline.why());
  }

  Refusal notAvailable(String taskId, TaskState task, TaskAction action, Facts facts) {
    return new Refusal(
        Refusal.Code.NOT_AVAILABLE,
        action.label()
            + " is not available for "
            + taskId
            + " (it is "
            + task.standing().status()
            + " — "
            + Move.forTask(
                    rules,
                    task.standing().status(),
                    facts,
                    dev.jagt.orchestrator.flow.view.RoundState.of(task.standing().report(), false),
                    Silence.silent(task))
                .hint()
            + ")");
  }

  /** The facts a press alone reads, each read at most once and only by the gate that asks. */
  private Facts pressed(Facts read, String taskId) {
    return read.withDelivery(read.delivery().withMergedNow(sources.mergedNow(taskId)))
        .withWorkspace(
            read.workspace()
                .withDistrust(sources.distrust(taskId))
                .withFindingsOpen(sources.findingsOpen(taskId)));
  }

  void named(
      String taskId, TaskState task, TaskAction action, String project, TaskCapability capability) {
    if (!action.takesProject()) {
      throw Refusal.byState(action.id() + " takes no project");
    }
    if (rules.next(task.standing().status(), action, Outcome.Kind.RELAYED).isEmpty()) {
      throw new Refusal(
          Refusal.Code.NOT_AVAILABLE,
          action.label()
              + " cannot name a project for "
              + taskId
              + " (it is "
              + task.standing().status()
              + ")");
    }
    capability.vet(taskId, task, project);
  }
}
