package dev.jagt.orchestrator.flow;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.InfraPhase;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.flow.role.MasterPhase;
import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.deploy.Conflict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.observe.ProjectName;
import dev.jagt.orchestrator.task.plan.PlanGate;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import org.jspecify.annotations.Nullable;

final class TaskReducerArbitraries {

  private TaskReducerArbitraries() {}

  static Arbitrary<TaskState> tasks() {
    Arbitrary<@Nullable Deployment> deployment =
        Arbitraries.of(
                new Deployment(
                    1_000,
                    List.of(
                        Deployment.Target.of("api", "dev")
                            .withConflict(Conflict.of(Deployment.Cause.MERGE, 1_000))),
                    0,
                    null),
                new Deployment(
                    1_000, List.of(Deployment.Target.of("api", "dev").withMerge("abc")), 1, "d1"))
            .injectNull(0.4);
    Arbitrary<@Nullable TaskStop> stop =
        Arbitraries.of(TaskStop.Trigger.class)
            .map(trigger -> new TaskStop(trigger, 1_000, "evidence"))
            .injectNull(0.5);
    Arbitrary<Turn> turn =
        Arbitraries.of("", "d")
            .map(digest -> new Turn("ship", 4, digest, 1_000, Map.of(), List.of()));
    Arbitrary<@Nullable GitTrust> trust =
        Arbitraries.of(
                GitTrust.of(Map.of("a", "1")),
                GitTrust.of(Map.of("a", "1")).withChanged("a changed"))
            .injectNull(0.3);
    Arbitrary<List<TaskRepo>> repos =
        Arbitraries.of(
            List.of(TaskRepo.of("api", "/wt")),
            List.of(new TaskRepo("api", "/wt", null, "https://host.example/1", true, null)),
            List.of(new TaskRepo("api", "/wt", null, "https://host.example/1", null, null)));
    Arbitrary<List<InfraRetry>> retries =
        Arbitraries.of(
            List.of(),
            List.of(
                InfraRetry.armed(
                    9_000,
                    "shop",
                    "https://host.invalid/p/1",
                    "unit-tests",
                    "runner_system_failure",
                    1,
                    3)),
            List.of(
                new InfraRetry(
                    8_000,
                    "shop",
                    "https://host.invalid/p/1",
                    "unit-tests",
                    "runner_system_failure",
                    true,
                    3,
                    3)));
    return Combinators.combine(
            Arbitraries.of(TaskStatus.class),
            deployment,
            stop,
            Arbitraries.of(PlanGate.class),
            Arbitraries.of(AgentReport.class),
            turn,
            trust,
            repos)
        .as((status, recorded, standing, gate, report, held, git, held2) ->
            TaskStateBuilder.of("api", "/wt", status)
                .repos(held2)
                .standing(sb -> sb.report(report))
                .gate(gb -> gb.planGate(gate).gitTrust(git))
                .work(wb -> wb.deployment(recorded).stop(standing).turn(held))
                .build())
        .flatMap(task -> retries.map(held -> task.withChecks(c -> c.withInfraRetries(held))));
  }

  static Arbitrary<List<TaskMove>> moves() {
    Arbitrary<TaskStatus> status = Arbitraries.of(TaskStatus.class);
    Arbitrary<Boolean> flag = Arbitraries.of(true, false);
    Arbitrary<TaskStop> stop =
        Arbitraries.of(TaskStop.Trigger.class)
            .map(trigger -> new TaskStop(trigger, 1_000, "evidence"));
    Arbitrary<TaskMove> move =
        Arbitraries.oneOf(
            Arbitraries.of(TaskAction.class)
                .flatMap(action ->
                    Arbitraries.of(Outcome.Kind.class)
                        .map(outcome -> new TaskMove.Ran(action, outcome))),
            status.flatMap(to -> flag.map(owed -> new TaskMove.Reported(to, owed))),
            flag.map(TaskMove.Verified::new),
            stop.map(TaskMove.StopSet::new),
            Arbitraries.just(new TaskMove.Lifted()),
            Arbitraries.of(TaskStop.Trigger.Ends.class).map(TaskMove.StopEnded::new),
            flag.map(TaskMove.PlanAsked::new),
            Arbitraries.just(new TaskMove.PlanApproved()),
            flag.map(TaskMove.NoPlanDeclared::new),
            Arbitraries.just(new TaskMove.Autoplanned()),
            Arbitraries.of(AgentReport.class).map(TaskMove.Said::new),
            Arbitraries.of(AgentReport.class).map(TaskMove.Stamped::new),
            Arbitraries.just(new TaskMove.Relayed("ship", "d", "a")),
            Arbitraries.of("accept", "decline", "again")
                .map(step -> new TaskMove.Relayed(step, "d1", "a")),
            flag.map(holds -> new TaskMove.Checked.ReadEnded("acceptance", holds)),
            Arbitraries.of(
                    new MasterNote.Left("deploy x"),
                    new MasterNote.Took(),
                    new MasterNote.Unanswered("u"),
                    new MasterNote.Sealed("s", 4),
                    new MasterNote.Handed("replan", true))
                .map(note -> new TaskMove.MasterNoted(note, MasterPhase.LEFT)),
            Arbitraries.just(new TaskMove.Checked.Passed("acceptance", "api@abc", false)),
            Arbitraries.just(new TaskMove.Checked.RoundSent("acceptance", "d1", "- row", false)),
            Arbitraries.just(new TaskMove.TurnClosed()),
            Arbitraries.just(new TaskMove.GitTrusted(GitTrust.of(Map.of("b", "2")))),
            Arbitraries.just(new TaskMove.GitChanged("b changed")),
            Arbitraries.just(new TaskMove.TrustNarrowed(Set.of("a"))),
            Arbitraries.just(new TaskMove.RepoAsked("registry")),
            Arbitraries.just(new TaskMove.RepoUnasked()),
            Arbitraries.of("a1", "a2")
                .map(tip ->
                    new HostMove.HeadSeen(
                        new Generation(Generation.Kind.HEAD, ""),
                        new PushedTips(tip),
                        true,
                        false,
                        InfraPhase.NONE)),
            Arbitraries.of("a1", "a2")
                .map(tip ->
                    new HostMove.ChecksRead(
                        new Generation(Generation.Kind.HEAD, ""),
                        Pipeline.RED,
                        new PushedTips(tip),
                        false,
                        List.of())),
            Arbitraries.just(
                new HostMove.InfraArmed(
                    InfraRetry.armed(
                        9_000,
                        "shop",
                        "https://host.invalid/p/1",
                        "unit-tests",
                        "runner_system_failure",
                        1,
                        3))),
            flag.map(all -> new HostMove.InfraCleared(all, InfraPhase.NONE)),
            Arbitraries.just(
                new HostMove.InfraSent(
                    new InfraRetry(
                        9_500,
                        "shop",
                        "https://host.invalid/p/1",
                        "unit-tests",
                        "runner_system_failure",
                        true,
                        1,
                        3))),
            Arbitraries.just(
                new HostMove.ChecksUnread(
                    new Generation(Generation.Kind.HEAD, ""), new ChecksUnread(500, "no listing"))),
            flag.map(approved ->
                new HostMove.ApprovalRead(new Generation(Generation.Kind.HEAD, ""), approved)),
            flag.map(owed ->
                new HostMove.RequestLinked(
                    Map.of("api", "https://host.example/2"),
                    "https://host.example/2",
                    owed,
                    false,
                    false)),
            flag.map(merged ->
                new HostMove.MergedByGit(
                    new Generation(Generation.Kind.ROUND, ""),
                    new ProjectName("api"),
                    merged,
                    false)),
            Arbitraries.just(
                new HostMove.MergedByHost(
                    new Generation(Generation.Kind.ROUND, ""), new ProjectName("api"), false)),
            Arbitraries.just(new TaskMove.RepoAttached(TaskRepo.of("registry", "/wt-registry"))),
            Arbitraries.just(
                new TaskMove.RepoLeft("api", RequestPhase.NONE, HostMove.ConflictDrop.NONE)),
            Arbitraries.just(new TaskMove.GitRepoJoined(GitTrust.of(Map.of("c", "3")))),
            Arbitraries.of("", "d")
                .map(digest ->
                    new TaskMove.TurnRestored(
                        new Turn("ship", 2, digest, 500, Map.of(), List.of()))));
    return move.list().ofMaxSize(50);
  }
}
