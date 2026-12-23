package dev.jagt.orchestrator.job.fault;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.DeployStep;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.stop.RoundVerdicts;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

final class FaultAnswersModel {

  private final FaultSceneModel scene;
  private final FaultServicesModel services;
  private final FaultStandingModel standing;
  private final FaultReadAnswersModel reads;
  private final FlowRules rules = new FlowRules(new TaskChart(Composition.builtIn()));

  FaultAnswersModel(
      FaultSceneModel scene,
      FaultPortsModel ports,
      FaultServicesModel services,
      FaultStandingModel standing) {
    this.scene = scene;
    this.services = services;
    this.standing = standing;
    reads = new FaultReadAnswersModel(scene);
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
    doAnswer(_ -> false).when(ports.getNewToShip()).holds(any());
    doAnswer(_ -> reads.review()).when(ports.getReader()).read(anyString(), anyString());
    doAnswer(call -> reads.session(call.getArgument(1), call.getArgument(2)))
        .when(ports.getProbe())
        .read(anyString(), any(), anyLong(), anyLong());
    doAnswer(call -> pressed(call.getArgument(1)))
        .when(ports.getCommands())
        .execute(anyString(), any());
    doAnswer(call -> new Pressed(pressed(call.getArgument(1)), Outcome.Kind.OK))
        .when(ports.getCommands())
        .press(anyString(), any(), any());
    doAnswer(call ->
            relayed(
                call.getArgument(0), call.getArgument(3), call.getArgument(4), call.getArgument(5)))
        .when(ports.getRelay())
        .relay(anyString(), any(), anyString(), any(), any(), anyString());
    doAnswer(_ -> reads.ticket()).when(ports.getTickets()).read(anyString());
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
    doAnswer(_ -> shipped()).when(ports.getCapabilities().getShips()).ship(anyString());
    doAnswer(_ -> Outcome.ok(pressed(TaskAction.DEPLOY)))
        .when(ports.getCapabilities().getDeploys())
        .deploy(anyString());
    doAnswer(_ -> reads.composed())
        .when(ports.getCapabilities().getFinished())
        .compose(anyString());
    doAnswer(_ -> retired()).when(ports.getCapabilities().getRetirement()).retire(anyString());
    doAnswer(_ -> null).when(ports.getCapabilities().getFolders()).shelve(anyString(), any());
    doAnswer(call -> notified(call.getArgument(0)))
        .when(ports.getCapabilities().getNotifications())
        .send(any());
  }

  private String pressed(TaskAction action) {
    String name = scene.deploy().takePressName();
    scene
        .trace()
        .tellings()
        .tell(
            action.id()
                + " "
                + name
                + " on the arrival at "
                + standing.task().standing().status()
                + " since "
                + standing.task().standing().statusSince());
    scene.trace().add(scene.trace().stamp("master-deploy") + " pressed " + action.id());
    if (action != TaskAction.DEPLOY) {
      return "pressed";
    }
    deployPressed(name);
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

  private SweepResult relayed(String taskId, ReviewFacts facts, RoundIds ids, String said) {
    RoundVerdicts.Relay verdict = services.current().verdicts().round(taskId, facts, ids, said);
    SweepResult.Kind kind =
        switch (verdict) {
          case RELAY -> SweepResult.Kind.RELAYED;
          case UNCHANGED -> SweepResult.Kind.UNCHANGED;
          case ASKING -> SweepResult.Kind.PENDING;
          case STOPPED -> SweepResult.Kind.STOPPED;
        };
    if (kind == SweepResult.Kind.RELAYED) {
      scene.trace().add("relayed " + said);
      relayedToTheSession();
    }
    return new SweepResult(kind, verdict.name());
  }

  private void relayedToTheSession() {
    if (standing.task().standing().report().asks()) {
      scene.trace().breach("S2 jagt relayed a round where the human holds the turn");
    }
  }

  private void deployPressed(String name) {
    TaskState task = standing.task();
    boolean resumed = !"pressed".equals(name);
    if (!resumed
        && !rules.allows(task.standing().status(), TaskAction.DEPLOY, Facts.projected(task))) {
      scene
          .trace()
          .breach("S3 deploy pressed where the chart offers none at " + task.standing().status());
    }
  }

  private Outcome shipped() {
    scene.trace().add(scene.trace().stamp("ship") + " pressed");
    return Outcome.ok("shipped");
  }

  private String retired() {
    scene.trace().add(scene.trace().stamp("done") + " retired");
    return "done";
  }

  private @Nullable Void notified(Notification sent) {
    scene.trace().add(scene.trace().stamp("your-move") + " tapped " + sent.title());
    return null;
  }

  private void deployStepped(DeployStep step) {
    long now = scene.clock().millis();
    services
        .current()
        .state()
        .reduce(
            scene.task().id(), (reducer, task) -> reducer.deploys().deployStepped(task, step, now));
  }

  private @Nullable Void posted(ChannelMessage message) {
    FaultTraceModel trace = scene.trace();
    if (scene.outside().takePostFailure()) {
      trace.add(trace.stamp("channel") + " refused " + message.point());
      throw new PortFailure("the channel answered 500");
    }
    trace.tellings().tell(message.point() + " posted for " + message.text());
    trace.add(trace.stamp("channel") + " posted " + message.point());
    return null;
  }
}
