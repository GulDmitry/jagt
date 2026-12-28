package dev.jagt.orchestrator.protocol;

import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.HashMap;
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
    Judgements judgements,
    @With Map<String, String> refused,
    @With Map<TaskStatus, Set<AgentReport>> allowed,
    @With List<String> reportTemplate,
    @With boolean jagtOpensRequest) {

  /** Nothing is known about the task yet, so the rules that need it say nothing. */
  public static final MessageContext NONE = new MessageContext(List.of(), false, List.of());

  public MessageContext {
    projectsOnTask = projectsOnTask == null ? List.of() : List.copyOf(projectsOnTask);
    configProjects = configProjects == null ? List.of() : List.copyOf(configProjects);
    judgements = judgements == null ? Judgements.NONE : judgements;
    refused = refused == null ? Map.of() : Map.copyOf(refused);
    allowed = allowed == null ? Map.of() : Map.copyOf(allowed);
    reportTemplate = reportTemplate == null ? List.of() : List.copyOf(reportTemplate);
  }

  public MessageContext(
      List<String> projectsOnTask, boolean planRequired, List<String> configProjects) {
    this(
        projectsOnTask,
        planRequired,
        configProjects,
        Judgements.NONE,
        Map.of(),
        Map.of(),
        List.of(),
        false);
  }

  public List<String> switchesOn() {
    return judgements.switchesOn();
  }

  public boolean firstReport() {
    return judgements.firstReport();
  }

  public Supplier<String> visualProblem() {
    return judgements.visualProblem();
  }

  public MessageContext withSwitchesOn(List<String> switchesOn) {
    return withJudgements(judgements.withSwitchesOn(switchesOn));
  }

  public MessageContext withFirstReport(boolean firstReport) {
    return withJudgements(judgements.withFirstReport(firstReport));
  }

  public MessageContext withVisualProblem(Supplier<String> visualProblem) {
    return withJudgements(judgements.withVisualProblem(visualProblem));
  }

  private MessageContext withJudgements(Judgements next) {
    return new MessageContext(
        projectsOnTask,
        planRequired,
        configProjects,
        next,
        refused,
        allowed,
        reportTemplate,
        jagtOpensRequest);
  }

  /** An empty {@code allowed} narrows nothing: no turn is open, or no case names its step. */
  public boolean allows(TaskStatus status, AgentReport kind) {
    return allowed.isEmpty() || allowed.getOrDefault(status, Set.of()).contains(kind);
  }

  /** Nothing here waits, so a report asking for a wait is refused. */
  public MessageContext refusingWaits() {
    return refusing(Map.of(OutcomeWords.WAIT, "jagt waits for nothing here"));
  }

  /** No project of the task reproduces, so a report of a reproduction is refused. */
  public MessageContext refusingReproduction() {
    String reason = "no project of this task has reproduce on";
    return refusing(Map.of(OutcomeWords.REPRODUCED, reason, OutcomeWords.NOT_REPRODUCIBLE, reason));
  }

  private MessageContext refusing(Map<String, String> more) {
    Map<String, String> all = new HashMap<>(refused);
    all.putAll(more);
    return withRefused(all);
  }

  /** The judgements a session's own report owes: the switches that are on, and the picture. */
  public record Judgements(
      @With List<String> switchesOn,
      @With boolean firstReport,
      @With Supplier<String> visualProblem) {

    public static final Judgements NONE = new Judgements(List.of(), false, () -> "");

    public Judgements {
      switchesOn = switchesOn == null ? List.of() : List.copyOf(switchesOn);
      visualProblem = visualProblem == null ? () -> "" : visualProblem;
    }
  }
}
