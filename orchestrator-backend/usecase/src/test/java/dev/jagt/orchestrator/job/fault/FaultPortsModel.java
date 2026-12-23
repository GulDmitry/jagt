package dev.jagt.orchestrator.job.fault;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

import dev.jagt.orchestrator.capability.deploy.DeployService;
import dev.jagt.orchestrator.capability.done.FinishedArtifacts;
import dev.jagt.orchestrator.capability.done.TaskRetirement;
import dev.jagt.orchestrator.capability.ship.ShipService;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.TrackerWorkflow;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.RoundRelay;
import dev.jagt.orchestrator.service.assistant.ReviewReader;
import dev.jagt.orchestrator.service.assistant.TicketReader;
import dev.jagt.orchestrator.service.presence.SessionProbe;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.service.task.ArchivedTaskFolder;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ScheduledExecutorService;
import java.util.stream.Stream;
import lombok.Getter;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

@Getter
final class FaultPortsModel {

  private final Deque<Runnable> retries = new ArrayDeque<>();
  private final CodeHost codeHost = unscripted(CodeHost.class, "code host");
  private final ReviewReader reader = unscripted(ReviewReader.class, "review reader");
  private final SessionProbe probe = unscripted(SessionProbe.class, "session probe");
  private final CommandService commands = unscripted(CommandService.class, "commands");
  private final WorktreeChanges worktrees = unscripted(WorktreeChanges.class, "git");
  private final WorktreeDiffs diffs = unscripted(WorktreeDiffs.class, "git");
  private final RoundRelay relay = unscripted(RoundRelay.class, "session relay");
  private final TicketReader tickets = unscripted(TicketReader.class, "tracker");
  private final TrackerWorkflow workflow = unscripted(TrackerWorkflow.class, "tracker workflow");
  private final ChannelDriver channel = unscripted(ChannelDriver.class, "channel");
  private final Reach reach = unscripted(Reach.class, "reach");
  private final ScheduledExecutorService later =
      unscripted(ScheduledExecutorService.class, "retry scheduler");

  private final ShipService ships = unscripted(ShipService.class, "ship");
  private final DeployService deploys = unscripted(DeployService.class, "deploy");
  private final TaskRetirement retirement = unscripted(TaskRetirement.class, "retirement");
  private final FinishedTasks finished = unscripted(FinishedTasks.class, "finished tasks");
  private final FinishedArtifacts artifacts = unscripted(FinishedArtifacts.class, "artifacts");
  private final ArchivedTaskFolder folders = unscripted(ArchivedTaskFolder.class, "folders");
  private final ReviewSweepService sweep = unscripted(ReviewSweepService.class, "review sweep");
  private final Notifications notifications = unscripted(Notifications.class, "notifications");

  void close() {
    Stream.of(
            codeHost,
            reader,
            probe,
            commands,
            worktrees,
            relay,
            tickets,
            workflow,
            channel,
            reach,
            later,
            ships,
            deploys,
            retirement,
            finished,
            artifacts,
            folders,
            sweep,
            notifications)
        .forEach(Mockito.framework()::clearInlineMock);
  }

  private static <T> T unscripted(Class<T> port, String name) {
    return mock(port, withSettings().stubOnly().defaultAnswer(new Unscripted(name)));
  }

  private record Unscripted(String port) implements Answer<Object> {

    @Override
    public Object answer(InvocationOnMock call) throws Throwable {
      if (call.getMethod().getDeclaringClass() == Object.class) {
        return RETURNS_DEFAULTS.answer(call);
      }
      throw new UnscriptedCallModel(port, call.getMethod().getName());
    }
  }
}
