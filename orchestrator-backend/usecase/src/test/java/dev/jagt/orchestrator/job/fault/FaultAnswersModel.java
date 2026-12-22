package dev.jagt.orchestrator.job.fault;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

final class FaultAnswersModel {

  private final FaultSceneModel scene;
  private final FaultServicesModel services;
  private final FaultStandingModel standing;

  FaultAnswersModel(
      FaultSceneModel scene,
      FaultPortsModel ports,
      FaultServicesModel services,
      FaultStandingModel standing) {
    this.scene = scene;
    this.services = services;
    this.standing = standing;
    scripted(ports);
  }

  private void scripted(FaultPortsModel ports) {
    doAnswer(_ -> new Answer<>(Optional.empty(), TokenUsage.NONE))
        .when(ports.getCodeHost())
        .requestFingerprint(anyString(), anyString());
    doAnswer(_ -> new Answer<>(Optional.of(OpenThreads.NONE), TokenUsage.NONE))
        .when(ports.getCodeHost())
        .openThreads(anyString(), anyString());
    doAnswer(_ -> scene.deploy().tip()).when(ports.getWorktrees()).pushedTips(any());
    doAnswer(_ -> false).when(ports.getWorktrees()).anythingNewToShip(any());
    doAnswer(_ -> review()).when(ports.getReader()).read(anyString(), anyString());
    doAnswer(call -> session(call.getArgument(1), call.getArgument(2)))
        .when(ports.getProbe())
        .read(anyString(), any(), anyLong(), anyLong());
    doAnswer(call -> pressed(call.getArgument(1)))
        .when(ports.getCommands())
        .execute(anyString(), any());
    doAnswer(call -> new Pressed(pressed(call.getArgument(1)), Outcome.Kind.OK))
        .when(ports.getCommands())
        .press(anyString(), any(), any());
    doAnswer(
            call -> {
              scene.trace().add("relayed " + call.getArgument(4));
              return new SweepResult(SweepResult.Kind.RELAYED, "relayed");
            })
        .when(ports.getRelay())
        .relay(anyString(), any(), anyString(), any(), anyString(), anyString());
    doAnswer(_ -> ticket()).when(ports.getTickets()).read(anyString());
    doAnswer(_ -> null).when(ports.getTickets()).charge(anyString(), any());
    doAnswer(_ -> true).when(ports.getWorkflow()).isItemKey(anyString());
    doAnswer(_ -> false).when(ports.getWorkflow()).closesWork(any());
    doAnswer(_ -> "fake").when(ports.getChannel()).kind();
    doAnswer(call -> posted(call.getArgument(1))).when(ports.getChannel()).deliver(any(), any());
    doAnswer(_ -> null).when(ports.getReach()).reached(anyString(), anyString());
    doAnswer(_ -> null).when(ports.getReach()).marked(any());
    doAnswer(_ -> List.of()).when(ports.getReach()).standing();
    doAnswer(
            call -> {
              ports.getRetries().add(call.getArgument(0));
              return null;
            })
        .when(ports.getLater())
        .schedule(any(Runnable.class), anyLong(), any());
  }

  private Answer<ReviewFacts> review() {
    if (scene.checks().isBroken(scene.clock().millis())) {
      throw new AssistantUnavailable("the provider failed three times running");
    }
    if (!scene.checks().isReadable()) {
      return Answer.failed(TokenUsage.NONE, "the host answered 502");
    }
    return new Answer<>(
        Optional.of(
            new ReviewFacts(
                new ReviewFacts.Request(true, false, false, false, 0),
                new ReviewFacts.Pipeline(scene.checks().nextPipeline(), "", ""),
                new ReviewFacts.Discussion(List.of(), List.of(), List.of(), 0))),
        TokenUsage.NONE);
  }

  private SessionSign.Read session(TaskState task, long staleMs) {
    FaultWindowModel window = scene.window();
    if (window.takeUnreadable()) {
      throw new WindowsUnreadable("tmux answered nothing");
    }
    long now = scene.clock().millis();
    long seen = window.quietSince() == 0 ? now : window.quietSince();
    return new SessionSign.Read(
        window.state(), seen, seen, task.standing().lastActiveAt(), staleMs, null);
  }

  private String pressed(TaskAction action) {
    scene
        .trace()
        .tell(
            action.id()
                + " "
                + scene.deploy().takePressName()
                + " on the arrival at "
                + standing.task().standing().statusSince());
    scene.trace().add(scene.trace().stamp("master-deploy") + " pressed " + action.id());
    if (action != TaskAction.DEPLOY) {
      return "pressed";
    }
    FaultDeployModel deploy = scene.deploy();
    List<Deployment.Target> targets =
        Stream.of(scene.task().project(), "lib")
            .map(repo -> Deployment.Target.of(repo, "main"))
            .toList();
    deployStepped(new DeployStep.Opened(deploy.isPartial() ? targets : targets.subList(0, 1)));
    if (deploy.isPartial()) {
      deploy.completePartial();
      deployStepped(new DeployStep.Merged(scene.task().project(), deploy.tip()));
      throw new PortFailure("deploy " + scene.task().id() + " stopped part way: lib not merged");
    }
    deployStepped(new DeployStep.Merged(scene.task().project(), deploy.tip()));
    deployStepped(new DeployStep.Green());
    deploy.markDeployed();
    return "pressed";
  }

  private void deployStepped(DeployStep step) {
    long now = scene.clock().millis();
    services
        .current()
        .state()
        .reduce(
            scene.task().id(), (reducer, task) -> reducer.deploys().deployStepped(task, step, now));
  }

  private Answer<TicketFacts> ticket() {
    if (!scene.outside().isTrackerReachable()) {
      return Answer.failed(TokenUsage.NONE, "the tracker answered 503");
    }
    return new Answer<>(
        Optional.of(
            new TicketFacts(
                true,
                scene.task().id(),
                "a task",
                "ABC",
                List.of(),
                "http://tracker/ABC-1",
                new TicketFacts.Tracked("In Progress", "", ""))),
        TokenUsage.NONE);
  }

  private @Nullable Void posted(ChannelMessage message) {
    FaultTraceModel trace = scene.trace();
    if (scene.outside().takePostFailure()) {
      trace.add(trace.stamp("channel") + " refused " + message.point());
      throw new PortFailure("the channel answered 500");
    }
    trace.tell(message.point() + " posted for " + message.text());
    trace.add(trace.stamp("channel") + " posted " + message.point());
    return null;
  }
}
