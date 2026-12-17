package dev.jagt.orchestrator.startup;

import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The machine itself, checked before anything can drive it: a status nothing can reach is one no
 * task will hold.
 */
@Component
@RequiredArgsConstructor
public class FlowCheck implements StartupCheck {

  private final FlowRules rules;

  /** No live task holds either, so nothing needs to lead there. */
  private static final Set<TaskStatus> WITHOUT_A_WAY_IN =
      EnumSet.of(TaskStatus.NEW, TaskStatus.DONE);

  @Override
  public List<Problem> problems() {
    return java.util.stream.Stream.concat(unreachableStatuses(), verbsNoRuleMentions())
        .map(text -> new Problem(FlowRules.class.getSimpleName(), text))
        .toList();
  }

  private java.util.stream.Stream<String> unreachableStatuses() {
    return java.util.Arrays.stream(TaskStatus.values())
        .filter(status -> !WITHOUT_A_WAY_IN.contains(status))
        .filter(status ->
            !rules.targets().contains(status)
                && !ReportLandings.reportable(status)
                && !rules.redirects().contains(status)
                && java.util.Arrays.stream(TaskStatus.values())
                    .noneMatch(from -> ReportLandings.ticks(from, status)))
        .map(status ->
            "flow: nothing can put a task into "
                + status
                + " — no action, report or tick leads there");
  }

  /** A missing rule looks exactly like a rule that says no. */
  private static java.util.stream.Stream<String> verbsNoRuleMentions() {
    return java.util.Arrays.stream(TaskAction.values())
        .filter(action -> !FlowRules.mentions(action))
        .map(
            action -> "flow: `" + action.id() + "` has no rule, so it can never be offered or run");
  }
}
