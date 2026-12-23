package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.RoundRelay;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.assistant.TicketReader;
import dev.jagt.orchestrator.service.presence.SessionProbe;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ScheduledExecutorService;
import java.util.stream.Stream;
import lombok.Getter;
import org.mockito.Mockito;

@Getter
final class FaultPortsModel {

  private final FaultCapabilitiesModel capabilities = new FaultCapabilitiesModel();
  private final Deque<Runnable> retries = new ArrayDeque<>();
  private final CodeHost codeHost = FaultUnscriptedModel.port(CodeHost.class, "code host");
  private final ReviewReader reader =
      FaultUnscriptedModel.port(ReviewReader.class, "review reader");
  private final SessionProbe probe = FaultUnscriptedModel.port(SessionProbe.class, "session probe");
  private final CommandService commands =
      FaultUnscriptedModel.port(CommandService.class, "commands");
  private final WorktreeChanges worktrees = FaultUnscriptedModel.port(WorktreeChanges.class, "git");
  private final NewToShip newToShip = FaultUnscriptedModel.port(NewToShip.class, "git");
  private final WorktreeDiffs diffs = FaultUnscriptedModel.port(WorktreeDiffs.class, "git");
  private final RoundRelay relay = FaultUnscriptedModel.port(RoundRelay.class, "session relay");
  private final TicketReader tickets = FaultUnscriptedModel.port(TicketReader.class, "tracker");
  private final TrackerWorkflow workflow =
      FaultUnscriptedModel.port(TrackerWorkflow.class, "tracker workflow");
  private final ChannelDriver channel = FaultUnscriptedModel.port(ChannelDriver.class, "channel");
  private final Reach reach = FaultUnscriptedModel.port(Reach.class, "reach");
  private final ScheduledExecutorService later =
      FaultUnscriptedModel.port(ScheduledExecutorService.class, "retry scheduler");

  void close() {
    Stream.of(
            codeHost, reader, probe, commands, worktrees, newToShip, relay, tickets, workflow,
            channel, reach, later)
        .forEach(Mockito.framework()::clearInlineMock);
    capabilities.close();
  }
}
