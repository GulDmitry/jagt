package dev.jagt.orchestrator;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class RoleModules {

  private static final String ROOT = SourceRoots.BASE_PACKAGE + ".";

  private static final List<String> ARBITER =
      Stream.of(
              "service.master.",
              "flow.Master",
              "flow.role.",
              "task.master.",
              "job.master.",
              "job.tracker.TicketPrefetchJob",
              "job.verdict.Master",
              "job.question.Master",
              "command.master.",
              "config.Master",
              "startup.role.Master",
              "surface.mcp.refusal.MasterToken",
              "eval.Master")
          .map(prefix -> ROOT + prefix)
          .toList();

  private static final Map<String, List<String>> CHECKERS =
      Map.of(
          "acceptance",
          Stream.of(
                  "eval.Acceptance",
                  "startup.role.Acceptance",
                  "task.acceptance.",
                  "job.checker.",
                  "service.scenario.",
                  "service.reach.CheckerReach",
                  "port.assistant.CheckerReader",
                  "protocol.read.RowStatusRead",
                  "command.builtin.ScenarioCommand",
                  "capability.ScenariosCapability",
                  "job.session.ScenarioEndingJob")
              .map(prefix -> ROOT + prefix)
              .toList(),
          "triage",
          List.of(ROOT + "job.triage."),
          "refine",
          List.of(ROOT + "job.refine."),
          "code-reviewer",
          Stream.of(
                  "job.codereview.",
                  "service.CodeReviewSettings",
                  "port.codehost.review.",
                  "startup.role.CodeReviewer")
              .map(prefix -> ROOT + prefix)
              .toList());

  private static final List<String> STOP_KIND =
      Stream.of(
              "task.stop.StopTriage",
              "task.stop.TaskStop",
              "flow.TaskReducer",
              "flow.StandingMoves",
              "flow.view.TaskView",
              "service.stop.TaskStops",
              "service.stop.StopEndings",
              "service.stop.StopLifts",
              "service.stop.StopDoors")
          .map(prefix -> ROOT + prefix)
          .toList();

  private static final List<String> CHECKER_KIND =
      Stream.of(
              "flow.Checkers",
              "flow.CheckerRegion",
              "flow.Composition",
              "flow.capability.Facts",
              "flow.capability.TaskAction",
              "task.turn.ActionOrigin",
              "task.turn.Step",
              "task.usage.AssistantCallKind",
              "flow.LoopBreaker",
              "service.OriginContext",
              "config.role.CaseBook",
              "startup.role.CaseCheck",
              "protocol.plan.PlanCriteria")
          .map(prefix -> ROOT + prefix)
          .toList();

  // The master's stand-in keeps its persisted keys, yml keys and file names under the role's own
  // id.
  private static final List<String> STAND_IN_KIND =
      Stream.of(
              "task.TaskState",
              "task.session.Work",
              "task.session.StoredWork",
              "task.StoredTask",
              "task.FinishedTask",
              "task.plan.Artifact",
              "port.host.Layout",
              "port.host.layout.",
              "protocol.debug.RecordTail",
              "service.WrittenConfig",
              "service.ConfigFile",
              "config.review.ArbiterConfig",
              "config.review.ReviewingConfig",
              "config.source.ConfigSource",
              "flow.Move",
              "flow.Turns",
              "flow.TaskChart",
              "flow.ChartConfigurations",
              "flow.Resolving",
              "flow.Applying",
              "flow.StandInMoves",
              "flow.Phases",
              "flow.Reconciler",
              "flow.StepPolicy",
              "flow.TaskMove",
              "flow.TaskEffect",
              "flow.session.StopHold",
              "service.CaseDoor",
              "service.project.RepositoryReading",
              "service.gate.ToolGate",
              "job.conflict.ConflictFinish")
          .map(prefix -> ROOT + prefix)
          .toList();

  private RoleModules() {}

  public static List<String> arbiter() {
    return ARBITER;
  }

  public static Map<String, List<String>> checkers() {
    return CHECKERS;
  }

  public static List<String> stopKind() {
    return STOP_KIND;
  }

  public static List<String> checkerKind() {
    return CHECKER_KIND;
  }

  public static List<String> standInKind() {
    return STAND_IN_KIND;
  }
}
