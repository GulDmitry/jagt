package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.assistant.TicketReader;
import dev.jagt.orchestrator.service.presence.SessionProbe;
import dev.jagt.orchestrator.service.round.RoundRelay;
import dev.jagt.orchestrator.service.worktree.change.NewToShip;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.testing.FakeCodeHost;
import dev.jagt.orchestrator.testing.FakeReach;
import dev.jagt.orchestrator.testing.FakeTrackerWorkflow;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ScheduledExecutorService;
import java.util.stream.Stream;
import lombok.Getter;
import org.mockito.Mockito;

@Getter
final class FaultPortsModel {

  private final FaultCapabilitiesModel capabilities = new FaultCapabilitiesModel();
  private final FaultVerbsModel verbs = new FaultVerbsModel();
  private final FaultServedJobsModel served = new FaultServedJobsModel();
  private final Deque<Runnable> retries = new ArrayDeque<>();
  private final CodeHost codeHost = new FakeCodeHost();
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
  private final TrackerWorkflow workflow = new FakeTrackerWorkflow("To Do", "Done");
  private final FaultChannelModel channel = new FaultChannelModel();
  private final Reach reach = new FakeReach();
  private final ScheduledExecutorService later =
      FaultUnscriptedModel.port(ScheduledExecutorService.class, "retry scheduler");

  void close() {
    Stream.of(reader, probe, commands, worktrees, newToShip, relay, tickets, later)
        .forEach(Mockito.framework()::clearInlineMock);
    capabilities.close();
    verbs.close();
    served.close();
  }
}
