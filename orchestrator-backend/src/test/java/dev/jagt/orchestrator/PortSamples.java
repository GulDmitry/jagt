package dev.jagt.orchestrator;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.flow.source.CurrentOrigin;
import dev.jagt.orchestrator.flow.source.MergedRefresh;
import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.GitDistrust;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.agent.SessionLog;
import dev.jagt.orchestrator.port.agent.SubscriptionUsage;
import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.agent.role.AgentLaunch;
import dev.jagt.orchestrator.port.agent.role.AgentProvisioning;
import dev.jagt.orchestrator.port.agent.role.AgentScreen;
import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.agent.role.AgentWords;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Press;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.task.RoleResults;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

final class PortSamples {

  static final Map<Class<?>, IntFunction<Object>> SAMPLES =
      Map.ofEntries(
          Map.entry(AgentRuntime.class, variant -> (AgentRuntime) () -> "v" + variant),
          Map.entry(AgentLaunch.class, variant -> (AgentLaunch) (_, _) -> "v" + variant),
          Map.entry(AgentProvisioning.class, _ -> (AgentProvisioning) _ -> {}),
          Map.entry(
              AgentFiles.class,
              variant -> (AgentFiles) worktree -> worktree.resolve("v" + variant)),
          Map.entry(
              SubscriptionUsage.class,
              _ -> (SubscriptionUsage) () -> new SubscriptionUsage.NoSubscription()),
          Map.entry(Reach.class, _ -> mock(Reach.class)),
          Map.entry(Clock.class, _ -> mock(Clock.class)),
          Map.entry(AgentWords.class, _ -> new AgentWords() {}),
          Map.entry(AgentScreen.class, _ -> new AgentScreen() {}),
          Map.entry(
              AgentTranscript.class,
              variant -> (AgentTranscript) _ -> new Reading.Read<>(variant + 1L)),
          Map.entry(
              SessionLog.class, _ -> (SessionLog) (_, from, _) -> SessionLog.Spent.nothing(from)),
          Map.entry(
              GitDistrust.class, variant -> (GitDistrust) _ -> new Reading.Read<>("v" + variant)),
          Map.entry(
              AgentPresence.class,
              variant -> (AgentPresence) _ -> new Reading.Read<>(variant == 0)),
          Map.entry(MergedRefresh.class, variant -> (MergedRefresh) _ -> variant == 0),
          Map.entry(
              CurrentOrigin.class,
              variant ->
                  (CurrentOrigin) () -> variant == 0 ? ActionOrigin.BOARD : ActionOrigin.MASTER),
          Map.entry(HostMachine.class, _ -> mock(HostMachine.class)),
          Map.entry(RoleResults.class, _ -> (RoleResults) (_, _) -> List.of()),
          Map.entry(
              Press.class, variant -> variant == 0 ? Press.NONE : new Press.Move("v" + variant)));

  private PortSamples() {}
}
