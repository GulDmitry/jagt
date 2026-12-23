package dev.jagt.orchestrator.protocol;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import lombok.With;

/**
 * What a rule may ask about the world besides the message itself. Passed in rather than looked up:
 * the rules stay where nothing reads state, and whoever can answer supplies the answer.
 */
public record MessageContext(
    List<String> projectsOnTask,
    boolean planRequired,
    List<String> configProjects,
    @With List<String> switchesOn,
    @With boolean firstReport,
    @With Supplier<String> visualProblem,
    @With boolean waitsRefused,
    @With Map<TaskStatus, Set<AgentReport>> allowed) {

  /** Nothing is known about the task yet, so the rules that need it say nothing. */
  public static final MessageContext NONE = new MessageContext(List.of(), false, List.of());

  public MessageContext {
    projectsOnTask = projectsOnTask == null ? List.of() : List.copyOf(projectsOnTask);
    configProjects = configProjects == null ? List.of() : List.copyOf(configProjects);
    switchesOn = switchesOn == null ? List.of() : List.copyOf(switchesOn);
    visualProblem = visualProblem == null ? () -> "" : visualProblem;
    allowed = allowed == null ? Map.of() : Map.copyOf(allowed);
  }

  public MessageContext(
      List<String> projectsOnTask, boolean planRequired, List<String> configProjects) {
    this(projectsOnTask, planRequired, configProjects, List.of(), false, () -> "", false, Map.of());
  }

  /** An empty {@code allowed} narrows nothing: no turn is open, or no case names its step. */
  public boolean allows(TaskStatus status, AgentReport kind) {
    return allowed.isEmpty() || allowed.getOrDefault(status, Set.of()).contains(kind);
  }

  /** Nothing here waits, so a report asking for a wait is refused. */
  public MessageContext refusingWaits() {
    return withWaitsRefused(true);
  }
}
