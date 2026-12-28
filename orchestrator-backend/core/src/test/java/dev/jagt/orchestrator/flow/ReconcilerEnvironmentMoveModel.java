package dev.jagt.orchestrator.flow;

import static dev.jagt.orchestrator.flow.RegionIds.DEPLOY;
import static dev.jagt.orchestrator.flow.RegionIds.REQUEST;

import dev.jagt.orchestrator.flow.ReconcilerFaultTableModel.Fault;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.DeployPhase;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.repo.RequestPhase;
import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.deploy.InfraRetry;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

interface ReconcilerEnvironmentMoveModel {

  Set<Pipeline> READ = EnumSet.of(Pipeline.RED, Pipeline.RUNNING, Pipeline.GREEN);

  int REPOS = 2;

  TaskMove LINKS_REQUESTS = new HostMove.RequestLinked(Map.of(), "u", false, false, true);

  Generation ON_THE_HEAD = new Generation(Generation.Kind.HEAD, "tip");

  Generation PUSHED_SINCE = new Generation(Generation.Kind.HEAD, "pushed");

  String label();

  ReconcilerWorldModel apply(
      ReconcilerStepsModel steps, ReconcilerRunModel run, ReconcilerWorldModel at);

  static List<ReconcilerEnvironmentMoveModel> realising(Fault fault, ReconcilerWorldModel at) {
    return fault.taken(at);
  }

  static List<ReconcilerEnvironmentMoveModel> hostFacts(ReconcilerWorldModel at) {
    List<ReconcilerEnvironmentMoveModel> moves = new ArrayList<>();
    if (at.status() == TaskStatus.DEPLOYED && at.chart().get(DEPLOY) == DeployPhase.NONE) {
      moves.add(new Session(new TaskMove.DeployStepped(new DeployStep.Opened(List.of()))));
    }
    if (at.chart().get(REQUEST) == RequestPhase.OPEN) {
      moves.add(new Session(new HostMove.ApprovalRead(ON_THE_HEAD, true)));
      moves.add(new Session(new HostMove.ApprovalRead(ON_THE_HEAD, false)));
    }
    return moves;
  }

  static List<ReconcilerEnvironmentMoveModel> session() {
    List<ReconcilerEnvironmentMoveModel> moves = new ArrayList<>();
    StatusSets.REPORTED.stream()
        .filter(status -> status != TaskStatus.CI_POLLING)
        .forEach(status -> moves.add(new Session(new TaskMove.Reported(status, false))));
    moves.add(new Ships());
    moves.add(new Session(new TaskMove.Reported(TaskStatus.REVIEW_PENDING, true)));
    moves.add(new Session(new TaskMove.Said(AgentReport.QUESTION)));
    moves.add(new Session(new TaskMove.Said(AgentReport.PLAIN)));
    moves.add(new Session(new TaskMove.TurnClosed()));
    return moves;
  }

  static List<ReconcilerEnvironmentMoveModel> red(ReconcilerWorldModel at) {
    List<ReconcilerEnvironmentMoveModel> moves = new ArrayList<>(said(at, Pipeline.RED));
    if (at.chart().get(REQUEST) == RequestPhase.OPEN && at.checks() == Pipeline.RED) {
      moves.add(
          new Session(new HostMove.InfraArmed(InfraRetry.armed(0, "api", "u", "j", "r", 1, 2))));
    }
    return moves;
  }

  /** Every round whose worst verdict is {@code said}, and each target reading it. */
  static List<ReconcilerEnvironmentMoveModel> said(ReconcilerWorldModel at, Pipeline said) {
    List<ReconcilerEnvironmentMoveModel> moves = new ArrayList<>();
    if (at.chart().get(REQUEST) == RequestPhase.OPEN) {
      READ.stream()
          .filter(other -> other.severity() >= said.severity())
          .forEach(other -> moves.add(new ChecksRound(said, other)));
    }
    if (at.status() == TaskStatus.DEPLOYED) {
      IntStream.range(0, REPOS).forEach(target -> moves.add(new DeploySays(target, said)));
    }
    return moves;
  }

  static List<ReconcilerEnvironmentMoveModel> unread(ReconcilerWorldModel at) {
    return at.chart().get(REQUEST) == RequestPhase.OPEN
        ? List.of(new Session(new HostMove.ChecksUnread(ON_THE_HEAD, new ChecksUnread(0, "down"))))
        : List.of();
  }

  static List<ReconcilerEnvironmentMoveModel> late(ReconcilerWorldModel at) {
    return at.chart().get(REQUEST) == RequestPhase.OPEN
        ? Stream.<TaskMove.Observed>of(
                new HostMove.ChecksRead(
                    ON_THE_HEAD, Pipeline.GREEN, new PushedTips("a1b2"), true, List.of()),
                new HostMove.ChecksRead(
                    ON_THE_HEAD, Pipeline.RED, new PushedTips("a1b2"), true, List.of()),
                new HostMove.ApprovalRead(ON_THE_HEAD, true),
                new HostMove.ChecksUnread(ON_THE_HEAD, new ChecksUnread(0, "down")))
            .<ReconcilerEnvironmentMoveModel>map(LateRead::new)
            .toList()
        : List.of();
  }

  final class Session implements ReconcilerEnvironmentMoveModel {

    private final TaskMove move;

    Session(TaskMove move) {
      this.move = move;
    }

    @Override
    public String label() {
      return move.toString();
    }

    @Override
    public ReconcilerWorldModel apply(
        ReconcilerStepsModel steps, ReconcilerRunModel run, ReconcilerWorldModel at) {
      return steps.stepped(run, at, move, ActionOrigin.MCP);
    }
  }

  record Ships() implements ReconcilerEnvironmentMoveModel {

    @Override
    public String label() {
      return "reported CI_POLLING with every request";
    }

    @Override
    public ReconcilerWorldModel apply(
        ReconcilerStepsModel steps, ReconcilerRunModel run, ReconcilerWorldModel at) {
      ReconcilerWorldModel linked = steps.stepped(run, at, LINKS_REQUESTS, ActionOrigin.MCP);
      return steps.stepped(
          run, linked, new TaskMove.Reported(TaskStatus.CI_POLLING, false), ActionOrigin.MCP);
    }
  }

  final class Press implements ReconcilerEnvironmentMoveModel {

    private final TaskMove move;
    private final ActionOrigin origin;

    Press(TaskMove move, ActionOrigin origin) {
      this.move = move;
      this.origin = origin;
    }

    @Override
    public String label() {
      return "press " + move;
    }

    @Override
    public ReconcilerWorldModel apply(
        ReconcilerStepsModel steps, ReconcilerRunModel run, ReconcilerWorldModel at) {
      ReconcilerWorldModel shipped =
          move.equals(new TaskMove.Ran(TaskAction.SHIP, Outcome.Kind.OK))
              ? steps.stepped(run, at, LINKS_REQUESTS, origin)
              : at;
      ReconcilerWorldModel pressed = steps.stepped(run, shipped, move, origin);
      boolean deploys =
          move instanceof TaskMove.Ran ran
              && ran.action() == TaskAction.DEPLOY
              && StatusSets.WAITING_DEPLOY.contains(at.status())
              && pressed.status() != at.status();
      if (deploys && !ReconcilerStepsModel.green(at)) {
        run.violation(at, "S3 a deploy while a request is unready", label());
      }
      return pressed;
    }
  }

  record ChecksRound(Pipeline first, Pipeline second) implements ReconcilerEnvironmentMoveModel {

    @Override
    public String label() {
      return "round reads " + first + " and " + second;
    }

    @Override
    public ReconcilerWorldModel apply(
        ReconcilerStepsModel steps, ReconcilerRunModel run, ReconcilerWorldModel at) {
      Pipeline worst = ReconcilerWorldModel.worst(Stream.of(first, second));
      return steps
          .stepped(
              run,
              at,
              new HostMove.ChecksRead(
                  ON_THE_HEAD, Pipeline.of(word(worst)), new PushedTips("a1b2"), true, List.of()),
              ActionOrigin.CODE_HOST)
          .withChecks(worst);
    }

    static String word(Pipeline said) {
      return switch (said) {
        case RED -> "failed";
        case GREEN -> "success";
        default -> "running";
      };
    }
  }

  record LateRead(TaskMove.Observed read) implements ReconcilerEnvironmentMoveModel {

    @Override
    public String label() {
      return "late " + read;
    }

    @Override
    public ReconcilerWorldModel apply(
        ReconcilerStepsModel steps, ReconcilerRunModel run, ReconcilerWorldModel at) {
      ReconcilerWorldModel landed =
          read.readAt().landingOn(null, PUSHED_SINCE).isPresent()
              ? at
              : steps.stepped(run, at, read, ActionOrigin.CODE_HOST);
      if (!landed.equals(at)) {
        run.violation(at, "S6 a read moved a newer state: " + read, label());
      }
      return landed;
    }
  }

  record DeploySays(int target, Pipeline said) implements ReconcilerEnvironmentMoveModel {

    @Override
    public String label() {
      return "deploy target " + target + " read " + said;
    }

    @Override
    public ReconcilerWorldModel apply(
        ReconcilerStepsModel steps, ReconcilerRunModel run, ReconcilerWorldModel at) {
      return at.withTarget(target, said);
    }
  }
}
