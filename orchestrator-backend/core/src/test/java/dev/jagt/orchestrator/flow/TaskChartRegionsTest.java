package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import dev.jagt.statechart.Macrostep;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TaskChartRegionsTest {

  private final TaskChart taskChart = new TaskChart(Composition.builtIn());

  static Stream<Arguments> deployEdges() {
    DeployStep.Opened opened = new DeployStep.Opened(List.of(Deployment.Target.of("api", "dev")));
    DeployStep.Conflicted conflicted = new DeployStep.Conflicted("api", Deployment.Cause.MERGE);
    DeployStep.Seen seen = new DeployStep.Seen(new Conflict.Progress(1, 0, "d"));
    return Stream.of(
        arguments("NONE", opened, "LANDING", List.of(new TaskEffect.Deploys(opened))),
        arguments("CHECK_ASKED", opened, "LANDING", List.of(new TaskEffect.Deploys(opened))),
        arguments(
            "LANDING",
            new DeployStep.Merged("api", "a1"),
            "LANDING",
            List.of(new TaskEffect.Deploys(new DeployStep.Merged("api", "a1")))),
        arguments(
            "HANDED",
            new DeployStep.Fixed("api", "a1"),
            "LANDING",
            List.of(new TaskEffect.Deploys(new DeployStep.Fixed("api", "a1")))),
        arguments(
            "LANDING",
            new DeployStep.Pushed("api", 5),
            "LANDING",
            List.of(new TaskEffect.Deploys(new DeployStep.Pushed("api", 5)))),
        arguments(
            "HANDED",
            new DeployStep.Blocked("api"),
            "LANDING",
            List.of(new TaskEffect.Deploys(new DeployStep.Blocked("api")))),
        arguments("NONE", new DeployStep.Merged("api", "a1"), "NONE", List.of()),
        arguments("REVERTING", new DeployStep.Pushed("api", 5), "REVERTING", List.of()),
        arguments("CHECK_ASKED", new DeployStep.Blocked("api"), "CHECK_ASKED", List.of()),
        arguments("NONE", conflicted, "HANDED", List.of(new TaskEffect.Deploys(conflicted))),
        arguments("REVERTING", conflicted, "HANDED", List.of(new TaskEffect.Deploys(conflicted))),
        arguments(
            "LANDING",
            new DeployStep.Reverted("api", "b2"),
            "REVERTING",
            List.of(new TaskEffect.Deploys(new DeployStep.Reverted("api", "b2")))),
        arguments(
            "HANDED",
            new DeployStep.Reverted("api", "b2"),
            "REVERTING",
            List.of(new TaskEffect.Deploys(new DeployStep.Reverted("api", "b2")))),
        arguments(
            "HANDED",
            new DeployStep.Discarded("api"),
            "LANDING",
            List.of(new TaskEffect.Deploys(new DeployStep.Discarded("api")))),
        arguments("LANDING", new DeployStep.Discarded("api"), "LANDING", List.of()),
        arguments("HANDED", seen, "HANDED", List.of(new TaskEffect.Deploys(seen))),
        arguments(
            "HANDED",
            new DeployStep.Told("red"),
            "HANDED",
            List.of(new TaskEffect.Deploys(new DeployStep.Told("red")))),
        arguments(
            "HANDED",
            new DeployStep.Held(9),
            "HANDED",
            List.of(new TaskEffect.Deploys(new DeployStep.Held(9)))),
        arguments("LANDING", seen, "LANDING", List.of()),
        arguments(
            "LANDING",
            new DeployStep.Asked("dg"),
            "CHECK_ASKED",
            List.of(new TaskEffect.Deploys(new DeployStep.Asked("dg")))),
        arguments("HANDED", new DeployStep.Asked("dg"), "HANDED", List.of()),
        arguments(
            "CHECK_ASKED",
            new DeployStep.Bare(List.of("api")),
            "CHECK_ASKED",
            List.of(new TaskEffect.Deploys(new DeployStep.Bare(List.of("api"))))),
        arguments(
            "LANDING",
            new DeployStep.ReadOn("x"),
            "LANDING",
            List.of(new TaskEffect.Deploys(new DeployStep.ReadOn("x")))),
        arguments("HANDED", new DeployStep.ReadOn("x"), "HANDED", List.of()));
  }

  @ParameterizedTest
  @MethodSource("deployEdges")
  void movesTheDeployRegionOnlyAlongTheStepsItsPhaseTakes(
      String from, DeployStep step, String to, List<TaskEffect> effects) {
    Map<String, String> plain = new HashMap<>(taskChart.chart().initial().toPlain());
    plain.put("deploy", from);

    Macrostep<TaskEffect> stepped =
        taskChart
            .chart()
            .step(
                taskChart.chart().configuration(plain),
                new ChartFacts(false, Map.of(), Facts.defaults(), ChartFacts.PROJECTED),
                new TaskMove.DeployStepped(step));

    assertThat(stepped.configuration().toPlain()).containsEntry("deploy", to);
    assertThat(stepped.effects()).isEqualTo(effects);
  }

  static Stream<Arguments> infraEdges() {
    InfraRetry first = new InfraRetry(1, "shop", "p", "j", "r", false, 1, 3);
    InfraRetry last = new InfraRetry(1, "shop", "p", "j", "r", true, 3, 3);
    return Stream.of(
        arguments(
            "SENT",
            new HostMove.RequestLinked(Map.of(), "u", true, false, false),
            "NONE",
            List.of(new TaskEffect.ResetsInfra())),
        arguments(
            "SPENT",
            new HostMove.RequestLinked(Map.of(), "u", false, true, false),
            "NONE",
            List.of(new TaskEffect.ResetsInfra())),
        arguments(
            "NONE",
            new HostMove.InfraArmed(first),
            "ARMED",
            List.of(new TaskEffect.ArmsInfra(first))),
        arguments(
            "SENT",
            new HostMove.InfraCleared(true, InfraPhase.NONE),
            "NONE",
            List.of(new TaskEffect.ClearsInfra(true))),
        arguments(
            "SENT",
            new HostMove.InfraCleared(false, InfraPhase.SENT),
            "SENT",
            List.of(new TaskEffect.ClearsInfra(false))),
        arguments(
            "ARMED",
            new HostMove.InfraCleared(false, InfraPhase.SPENT),
            "SPENT",
            List.of(new TaskEffect.ClearsInfra(false))),
        arguments(
            "ARMED",
            new HostMove.InfraCleared(false, InfraPhase.NONE),
            "NONE",
            List.of(new TaskEffect.ClearsInfra(false))),
        arguments(
            "ARMED",
            new HostMove.InfraCleared(false, InfraPhase.SENT),
            "SENT",
            List.of(new TaskEffect.ClearsInfra(false))),
        arguments(
            "NONE",
            new HostMove.InfraSent(first),
            "SENT",
            List.of(new TaskEffect.SendsInfra(first))),
        arguments(
            "ARMED",
            new HostMove.InfraSent(last),
            "SPENT",
            List.of(new TaskEffect.SendsInfra(last))),
        arguments(
            "ARMED",
            new HostMove.HeadSeen(
                new Generation(Generation.Kind.HEAD, ""), "t", true, false, InfraPhase.SENT),
            "SENT",
            List.of(new TaskEffect.DisarmsInfra())),
        arguments(
            "ARMED",
            new HostMove.HeadSeen(
                new Generation(Generation.Kind.HEAD, ""), "t", true, false, InfraPhase.SPENT),
            "SPENT",
            List.of(new TaskEffect.DisarmsInfra())),
        arguments(
            "ARMED",
            new HostMove.HeadSeen(
                new Generation(Generation.Kind.HEAD, ""), "t", true, false, InfraPhase.NONE),
            "NONE",
            List.of(new TaskEffect.DisarmsInfra())),
        arguments(
            "ARMED",
            new HostMove.HeadSeen(
                new Generation(Generation.Kind.HEAD, ""), "t", false, false, InfraPhase.SENT),
            "ARMED",
            List.of()));
  }

  @ParameterizedTest
  @MethodSource("infraEdges")
  void movesTheInfraRegionOnlyAlongTheMovesItsPhaseTakes(
      String from, TaskMove move, String to, List<TaskEffect> effects) {
    Map<String, String> plain = new HashMap<>(taskChart.chart().initial().toPlain());
    plain.put("infra", from);

    Macrostep<TaskEffect> stepped =
        taskChart
            .chart()
            .step(
                taskChart.chart().configuration(plain),
                new ChartFacts(false, Map.of(), Facts.defaults(), ChartFacts.PROJECTED),
                move);

    assertThat(stepped.configuration().toPlain()).containsEntry("infra", to);
    assertThat(stepped.effects()).containsAll(effects);
  }

  static Stream<Arguments> sessionEdges() {
    SessionSign.Read running =
        new SessionSign.Read(Session.Window.State.RUNNING, 0, 0, 0, 0, null, null);
    SessionSign.Read dead =
        new SessionSign.Read(Session.Window.State.DEAD_SHELL, 0, 0, 0, 0, null, null);
    return Stream.of(
        arguments("NONE", new SessionSign.WorkStarted(), "WORKING"),
        arguments("QUIET", new SessionSign.Called(), "WORKING"),
        arguments("IDLE", new SessionSign.ToolUsed(), "WORKING"),
        arguments("IDLE", new SessionSign.Reported(), "IDLE"),
        arguments("QUIET", new SessionSign.LogNamed("l"), "QUIET"),
        arguments("WORKING", running, "QUIET"),
        arguments("IDLE", running, "QUIET"),
        arguments("FAILED", running, "FAILED"),
        arguments("GONE", running, "GONE"),
        arguments("WORKING", dead, "GONE"),
        arguments("WORKING", new SessionSign.Ended("e"), "GONE"),
        arguments("GONE", new SessionSign.Restarted("r"), "IDLE"),
        arguments("WORKING", new SessionSign.TurnEnded("l"), "IDLE"),
        arguments("WORKING", new SessionSign.TurnFailed("c"), "FAILED"),
        arguments("FAILED", new SessionSign.TurnFailed("c"), "FAILED"));
  }

  @ParameterizedTest
  @MethodSource("sessionEdges")
  void movesTheSessionRegionOnlyAlongTheSignsItsPhaseTakes(
      String from, SessionSign sign, String to) {
    Map<String, String> plain = new HashMap<>(taskChart.chart().initial().toPlain());
    plain.put("session", from);

    Macrostep<TaskEffect> stepped =
        taskChart
            .chart()
            .step(
                taskChart.chart().configuration(plain),
                new ChartFacts(false, Map.of(), Facts.defaults(), ChartFacts.PROJECTED),
                new TaskMove.Signed(new Generation(Generation.Kind.SESSION_START, "0"), sign));

    assertThat(stepped.configuration().toPlain()).containsEntry("session", to);
    assertThat(stepped.effects()).contains(new TaskEffect.Signs(sign));
  }

  static Stream<Arguments> acceptanceEdges() {
    return Stream.of(
        arguments(
            "DEPLOYED",
            "NONE",
            new TaskMove.Relayed("accept", "d", "a"),
            CheckerPhase.NONE,
            "READING",
            new TaskEffect.OpensCheckerRead("acceptance", "accept")),
        arguments(
            "IN_PROGRESS",
            "NONE",
            new TaskMove.Relayed("accept", "d", "a"),
            CheckerPhase.NONE,
            "NONE",
            new TaskEffect.OpensTurn("accept", "d", "a")),
        arguments(
            "DEPLOYED",
            "READING",
            new TaskMove.TurnClosed(),
            CheckerPhase.ROUND_OPEN,
            "ROUND_OPEN",
            new TaskEffect.ClosesCheckerRead("acceptance")),
        arguments(
            "DEPLOYED",
            "READING",
            new TaskMove.TurnClosed(),
            CheckerPhase.PASSED,
            "PASSED",
            new TaskEffect.ClosesCheckerRead("acceptance")),
        arguments(
            "DEPLOYED",
            "READING",
            new TaskMove.TurnClosed(),
            CheckerPhase.NONE,
            "NONE",
            new TaskEffect.ClosesCheckerRead("acceptance")),
        arguments(
            "DEPLOYED",
            "READING",
            new TaskMove.Checked.ReadEnded("acceptance", true),
            CheckerPhase.NONE,
            "NONE",
            new TaskEffect.ClosesCheckerRead("acceptance")),
        arguments(
            "DEPLOYED",
            "READING",
            new TaskMove.Checked.ReadEnded("acceptance", true),
            CheckerPhase.NONE,
            "NONE",
            new TaskEffect.ClosesTurn()),
        arguments(
            "DEPLOYED",
            "READING",
            new TaskMove.Ran(TaskAction.REVERT, Outcome.Kind.OK),
            CheckerPhase.PASSED,
            "PASSED",
            new TaskEffect.ClosesCheckerRead("acceptance")),
        arguments(
            "DEPLOYED",
            "NONE",
            new TaskMove.Checked.Passed("acceptance", "s1", true),
            CheckerPhase.NONE,
            "PASSED",
            new TaskEffect.PassesChecker("acceptance", "s1")),
        arguments(
            "DEPLOYED",
            "READING",
            new TaskMove.Checked.Passed("acceptance", "s1", true),
            CheckerPhase.NONE,
            "READING",
            new TaskEffect.PassesChecker("acceptance", "s1")),
        arguments(
            "DEPLOYED",
            "ROUND_OPEN",
            new TaskMove.Checked.Passed("acceptance", "s1", false),
            CheckerPhase.NONE,
            "ROUND_OPEN",
            new TaskEffect.PassesChecker("acceptance", "s1")),
        arguments(
            "DEPLOYED",
            "NONE",
            new TaskMove.Checked.RoundSent("acceptance", "d", "r", true),
            CheckerPhase.NONE,
            "ROUND_OPEN",
            new TaskEffect.SendsCheckerRound("acceptance", "d", "r")),
        arguments(
            "DEPLOYED",
            "READING",
            new TaskMove.Checked.RoundSent("acceptance", "d", "r", true),
            CheckerPhase.NONE,
            "READING",
            new TaskEffect.SendsCheckerRound("acceptance", "d", "r")),
        arguments(
            "DEPLOYED",
            "PASSED",
            new TaskMove.Checked.RoundSent("acceptance", "d", "r", false),
            CheckerPhase.NONE,
            "PASSED",
            new TaskEffect.SendsCheckerRound("acceptance", "d", "r")));
  }

  @ParameterizedTest
  @MethodSource("acceptanceEdges")
  void movesTheAcceptanceRegionOnlyAlongTheMovesItsPhaseTakes(
      String lifecycle,
      String from,
      TaskMove move,
      CheckerPhase beneath,
      String to,
      TaskEffect effect) {
    Map<String, String> plain = new HashMap<>(taskChart.chart().initial().toPlain());
    plain.put("lifecycle", lifecycle);
    plain.put("acceptance", from);

    Macrostep<TaskEffect> stepped =
        taskChart
            .chart()
            .step(
                taskChart.chart().configuration(plain),
                new ChartFacts(
                    false, Map.of("acceptance", beneath), Facts.defaults(), ChartFacts.PROJECTED),
                move);

    assertThat(stepped.configuration().toPlain()).containsEntry("acceptance", to);
    assertThat(stepped.effects()).contains(effect);
  }

  static Stream<Arguments> regionEdges() {
    TaskStop checksStop = new TaskStop(TaskStop.Trigger.CHECKS, 1, "e");
    Turn closed = Turn.none();
    TaskRepo merged = new TaskRepo("p", "/w", null, "u", true, null);
    return Stream.of(
        arguments(
            "report",
            "QUESTION",
            "IN_PROGRESS",
            new TaskMove.Verified(true),
            "PLAIN",
            List.of(new TaskEffect.Reports(AgentReport.PLAIN))),
        arguments(
            "report",
            "QUESTION",
            "REVERTED",
            new TaskMove.Said(AgentReport.WAIT),
            "PLAIN",
            List.of(new TaskEffect.Reports(AgentReport.PLAIN))),
        arguments(
            "report", "QUESTION", "IN_PROGRESS", new TaskMove.RepoUnasked(), "QUESTION", List.of()),
        arguments("report", "WAIT", "IN_PROGRESS", new TaskMove.RepoUnasked(), "WAIT", List.of()),
        arguments(
            "report",
            "QUESTION",
            "IN_PROGRESS",
            new TaskMove.Said(AgentReport.WAIT),
            "WAIT",
            List.of(new TaskEffect.Reports(AgentReport.WAIT))),
        arguments(
            "report", "QUESTION", "REVERTED", new TaskMove.RepoUnasked(), "QUESTION", List.of()),
        arguments(
            "git",
            "UNREAD",
            "IN_PROGRESS",
            new TaskMove.GitTrusted(GitTrust.of(Map.of())),
            "TRUSTED",
            List.of(new TaskEffect.TrustsGit(GitTrust.of(Map.of())))),
        arguments(
            "git",
            "TRUSTED",
            "IN_PROGRESS",
            new TaskMove.GitRepoJoined(GitTrust.of(Map.of())),
            "TRUSTED",
            List.of(new TaskEffect.JoinsGit(GitTrust.of(Map.of())))),
        arguments(
            "repo",
            "NONE",
            "IN_PROGRESS",
            new TaskMove.RepoAsked("p"),
            "ASKED",
            List.of(new TaskEffect.AsksRepo("p"))),
        arguments(
            "checks",
            "NONE",
            "IN_PROGRESS",
            new HostMove.ChecksUnread(
                new Generation(Generation.Kind.HEAD, ""), new ChecksUnread(1L, "c")),
            "UNREAD",
            List.of(new TaskEffect.FailsToReadChecks(new ChecksUnread(1L, "c")))),
        arguments(
            "repo",
            "ASKED",
            "IN_PROGRESS",
            new TaskMove.RepoAsked("p"),
            "ASKED",
            List.of(new TaskEffect.AsksRepo("p"))),
        arguments(
            "request",
            "NONE",
            "IN_PROGRESS",
            new HostMove.RequestLinked(Map.of(), "u", false, false, false),
            "NONE",
            List.of(new TaskEffect.LinksRequests(Map.of(), "u", false))),
        arguments(
            "request",
            "MERGED",
            "IN_PROGRESS",
            new TaskMove.RepoAttached(merged),
            "MERGED",
            List.of()),
        arguments(
            "checks",
            "NONE",
            "IN_PROGRESS",
            new HostMove.ChecksRead(
                new Generation(Generation.Kind.HEAD, ""), "ok", "t", false, List.of()),
            "STALE",
            List.of(new TaskEffect.ReadsChecks("ok", "t"))),
        arguments(
            "checks",
            "NONE",
            "IN_PROGRESS",
            new HostMove.HeadSeen(
                new Generation(Generation.Kind.HEAD, ""), "t", false, false, InfraPhase.NONE),
            "NONE",
            List.of(new TaskEffect.SeesHead("t"))),
        arguments(
            "checks",
            "STALE",
            "IN_PROGRESS",
            new HostMove.HeadSeen(
                new Generation(Generation.Kind.HEAD, ""), "t", false, false, InfraPhase.NONE),
            "READ",
            List.of(new TaskEffect.SeesHead("t"))),
        arguments(
            "approval",
            "UNREAD",
            "IN_PROGRESS",
            new HostMove.ApprovalRead(new Generation(Generation.Kind.HEAD, ""), false),
            "WITHHELD",
            List.of(new TaskEffect.ReadsApproval(false))),
        arguments(
            "stop",
            "NONE",
            "IN_PROGRESS",
            new TaskMove.StopSet(checksStop),
            "HOST_READ",
            List.of(new TaskEffect.Stops(checksStop))),
        arguments(
            "turn",
            "OPEN",
            "IN_PROGRESS",
            new TaskMove.TurnRestored(closed),
            "CLOSED",
            List.of(new TaskEffect.RestoresTurn(closed))));
  }

  @ParameterizedTest
  @MethodSource("regionEdges")
  void movesRegionOnlyAlongTheMovesItsPhaseTakes(
      String region,
      String from,
      String lifecycle,
      TaskMove move,
      String to,
      List<TaskEffect> effects) {
    Map<String, String> plain = new HashMap<>(taskChart.chart().initial().toPlain());
    plain.put("lifecycle", lifecycle);
    plain.put(region, from);

    Macrostep<TaskEffect> stepped =
        taskChart
            .chart()
            .step(
                taskChart.chart().configuration(plain),
                new ChartFacts(false, Map.of(), Facts.defaults(), ChartFacts.PROJECTED),
                move);

    assertThat(stepped.configuration().toPlain()).containsEntry(region, to);
    assertThat(stepped.effects()).containsAll(effects);
  }
}
