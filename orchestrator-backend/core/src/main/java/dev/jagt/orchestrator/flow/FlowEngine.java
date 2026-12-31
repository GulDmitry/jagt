package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Capabilities;
import dev.jagt.orchestrator.flow.capability.CapabilityInterceptor;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.time.Clock;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * The ONE place a task's status is decided and written, whoever asked: no doer names a status, and
 * a refusal is answered with a sentence instead of a git error three layers down.
 */
public class FlowEngine {

  private final ReducingStore tasks;
  private final Capabilities capabilities;
  private final FactSources sources;
  private final Clock clock;
  private final FlowRules rules;
  private final EngineRefusals refusals;

  public FlowEngine(
      ReducingStore tasks,
      Capabilities capabilities,
      FactSources sources,
      Clock clock,
      FlowRules rules) {
    this.tasks = tasks;
    this.capabilities = capabilities;
    this.sources = sources;
    this.clock = clock;
    this.rules = rules;
    this.refusals = new EngineRefusals(rules, sources);
  }

  /** Runs {@code action} on the task and returns what to show the human. */
  public String run(String taskIdOrAlias, TaskAction action) {
    return run(taskIdOrAlias, action, null);
  }

  /**
   * As above, on a {@code project} the human named: the capability vets it and does the work on it,
   * at any status {@code action} can be taken, and it is refused with nothing written where it
   * cannot be taken.
   */
  public String run(String taskIdOrAlias, TaskAction action, @Nullable String project) {
    return press(taskIdOrAlias, action, project).message();
  }

  /** As {@link #run(String, TaskAction, String)}, with how the work ended beside its sentence. */
  public Pressed press(String taskIdOrAlias, TaskAction action, @Nullable String project) {
    return runWith(taskIdOrAlias, action, project, null);
  }

  /** As above, on the line a verb that takes one types; never a project. */
  public String runLine(String taskIdOrAlias, TaskAction action, String line) {
    return runWith(taskIdOrAlias, action, null, line).message();
  }

  private Pressed runWith(
      String taskIdOrAlias, TaskAction action, @Nullable String project, @Nullable String line) {
    String taskId = tasks.canonicalTaskId(taskIdOrAlias);
    TaskState task = tasks.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskIdOrAlias));
    Facts read = facts(task, taskId);
    Facts facts = withProject(read, action, project);
    if (!rules.allows(task.standing().status(), action, facts)) {
      throw refusals.notAvailable(taskId, task, action, facts);
    }
    Outcome declined = refusals.declinedQuietly(taskId, task, action, facts);
    if (declined != null) {
      return apply(taskId, task.standing().status(), action, declined);
    }
    TaskCapability capability =
        capabilities
            .of(action)
            .orElseThrow(() ->
                new IllegalStateException("No capability declared for `" + action.id() + "`"));
    if (project != null) {
      refusals.named(taskId, task, action, project, capability);
    }
    refusals.vetLine(action, capability, line);
    return apply(
        taskId,
        task.standing().status(),
        action,
        wrapped(taskId, action, capability, project, line));
  }

  private Facts withProject(Facts read, TaskAction action, @Nullable String project) {
    return project == null
        ? read
        : capabilities.of(action).map(named -> named.naming(read)).orElse(read);
  }

  /**
   * The work, inside whatever an install declared around this verb; the capability itself is
   * innermost.
   */
  private Outcome wrapped(
      String taskId,
      TaskAction action,
      TaskCapability capability,
      @Nullable String project,
      @Nullable String line) {
    Supplier<Outcome> work =
        line != null
            ? () -> capability.runLine(taskId, line)
            : project == null
                ? () -> capability.run(taskId)
                : () -> capability.run(taskId, project);
    for (CapabilityInterceptor interceptor : capabilities.around(action).reversed()) {
      Supplier<Outcome> inner = work;
      work = () -> interceptor.around(taskId, inner);
    }
    return work.get();
  }

  private Pressed apply(String taskId, TaskStatus was, TaskAction action, Outcome outcome) {
    Optional<TaskStatus> next = rules.next(was, action, outcome.kind());
    if (next.isPresent() || outcome.stamp() != null) {
      // Recorded even when the status is unchanged: a second round onto the same request happened.
      tasks.reduce(taskId, (reducer, task) -> landed(reducer, task, was, next, action, outcome));
    }
    if (outcome.kind().refuses()) {
      throw new IllegalStateException(outcome.message(), outcome.cause());
    }
    return new Pressed(outcome.message(), outcome.kind());
  }

  private TaskState landed(
      TaskReducer reducer,
      TaskState task,
      TaskStatus was,
      Optional<TaskStatus> next,
      TaskAction action,
      Outcome outcome) {
    // A report that landed while the work ran is newer than the work's outcome.
    if (next.isPresent()
        && task.standing().status() != was
        && rules.outlives(task, action, outcome.kind())) {
      return task;
    }
    String line = outcome.stamp() == null ? task.standing().message() : outcome.stamp();
    long at = clock.millis();
    TaskState written =
        next.isPresent()
            ? reducer.reduce(task, new TaskMove.Ran(action, outcome.kind()), line, true, at)
            : Reduction.stayed(task, line, true, at);
    return outcome.stamp() == null
        ? written
        : reducer.turns().stamped(written, outcome.stampMeans());
  }

  /** The real liveness probe, unlike the projection's: this one is about to act on the answer. */
  private Facts facts(TaskState task, String taskId) {
    return new Facts(
        Facts.Delivery.defaults()
            .withHasReviewRequest(task.placement().hasReviewRequest())
            .withLiveDeploy(Facts.deployLive(task))
            .withRequestMerged(task.placement().requestsMerged())
            .withRevertConflict(Facts.revertConflicted(task))
            .withChecksGreen(Facts.checksGreen(task))
            .withUnverified(Facts.unverifiedStands(task))
            .withShippedNoRequest(sources.shippedNoRequest(task)),
        Facts.Hold.defaults()
            .withAgentLive(() -> sources.agentLive(taskId))
            .withStopped(task.work().stopped())
            .withPaused(task.work().paused())
            .withPlanClosed(task.gate().planGate().closed())
            .withDeployWithheld(task.ticket().withholds(TaskAction.DEPLOY.id())),
        Facts.Workspace.defaults()
            .withGitStateChanged(task.gate().gitStateChanged())
            .withRepoRequested(task.work().asksForRepository())
            .withSeveralRepos(task.repos().size() > 1)
            .withNothingToShip(Facts.nothingToShip(task)),
        sources
            .configured()
            .of(task)
            .withScenarios(
                capabilities.of(TaskAction.SCENARIOS).map(TaskCapability::offered).orElse(false))
            .withShellEscape(
                capabilities.of(TaskAction.RUN).map(TaskCapability::offered).orElse(false)),
        Facts.Posts.defaults().withDrafted(task.ticket().hasDraft()));
  }
}
