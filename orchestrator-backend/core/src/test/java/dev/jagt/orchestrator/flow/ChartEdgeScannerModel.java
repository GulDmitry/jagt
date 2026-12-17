package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.Phases.Delivery;
import dev.jagt.orchestrator.flow.Phases.Gates;
import dev.jagt.orchestrator.flow.Phases.Progress;
import dev.jagt.orchestrator.flow.Phases.Watchers;
import dev.jagt.orchestrator.flow.deploy.ApprovalPhase;
import dev.jagt.orchestrator.flow.deploy.ChecksPhase;
import dev.jagt.orchestrator.flow.deploy.DeployPhase;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.repo.GitPhase;
import dev.jagt.orchestrator.flow.repo.RepoPhase;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.flow.session.SessionPhase;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.flow.session.TurnKind;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class ChartEdgeScannerModel {

  private final TaskChart chart;
  private final List<ChartEdgeModel> lifecycleEdges;

  ChartEdgeScannerModel(TaskChart chart) {
    this.chart = chart;
    this.lifecycleEdges = scanLifecycle();
  }

  List<ChartEdgeModel> lifecycleEdges() {
    return lifecycleEdges;
  }

  Phases phasesAt(ChartEdgeModel edge) {
    if (ChartEdgeModel.ALWAYS.equals(edge.label())) {
      return new Phases(
          new Progress(
              edge.from(),
              StopKind.NONE,
              PlanGate.OPEN,
              AgentReport.PLAIN,
              TurnKind.CLOSED,
              SessionPhase.IDLE),
          new Delivery(
              edge.to() == TaskStatus.DEPLOYED ? DeployPhase.LANDING : DeployPhase.NONE,
              GitPhase.UNREAD,
              RepoPhase.NONE,
              RequestPhase.OPEN),
          new Gates(
              ChecksPhase.READ,
              edge.to() == TaskStatus.APPROVED ? ApprovalPhase.APPROVED : ApprovalPhase.UNREAD,
              InfraPhase.NONE),
          new Watchers(Map.of(), Map.of(), MasterPhase.STANDS_IN, false));
    }
    return "acceptance round declined".equals(edge.label())
        ? new Phases(
            new Progress(
                edge.from(),
                StopKind.NONE,
                PlanGate.OPEN,
                AgentReport.PLAIN,
                TurnKind.OPEN,
                SessionPhase.NONE),
            new Delivery(DeployPhase.NONE, GitPhase.UNREAD, RepoPhase.NONE, RequestPhase.NONE),
            new Gates(ChecksPhase.NONE, ApprovalPhase.UNREAD, InfraPhase.NONE),
            new Watchers(
                Map.of("acceptance", CheckerPhase.ROUND_OPEN),
                Map.of(),
                MasterPhase.STANDS_IN,
                false))
        : Phases.at(edge.from());
  }

  private static Set<TaskStatus> statusesOf(Map<String, String> sets, String name) {
    String text = sets.get(name);
    if (text == null) {
      return EnumSet.of(TaskStatus.valueOf(name.substring("lifecycle_".length())));
    }
    if (ChartEdgeModel.ALL.equals(text)) {
      return EnumSet.allOf(TaskStatus.class);
    }
    Set<TaskStatus> listed =
        Arrays.stream(text.replace("all but ", "").split(", "))
            .map(TaskStatus::valueOf)
            .collect(Collectors.toCollection(() -> EnumSet.noneOf(TaskStatus.class)));
    return text.startsWith("all but ") ? EnumSet.complementOf(EnumSet.copyOf(listed)) : listed;
  }

  private List<ChartEdgeModel> scanLifecycle() {
    String region = chart.chart().render().split("    --\n", 0)[0];
    Map<String, String> sets = new HashMap<>();
    Matcher alias = Pattern.compile("state \"(.+)\" as (lifecycle_from_\\d+)").matcher(region);
    while (alias.find()) {
      sets.put(alias.group(2), alias.group(1));
    }
    List<ChartEdgeModel> edges = new ArrayList<>();
    Matcher arrow = Pattern.compile("(lifecycle_\\S+) --> (lifecycle_\\S+) : (.+)").matcher(region);
    while (arrow.find()) {
      boolean loop = arrow.group(1).equals(arrow.group(2));
      for (TaskStatus from : statusesOf(sets, arrow.group(1))) {
        TaskStatus to = loop ? from : statusesOf(sets, arrow.group(2)).iterator().next();
        edges.add(new ChartEdgeModel(from, arrow.group(3), to));
      }
    }
    return edges.stream().distinct().toList();
  }
}
