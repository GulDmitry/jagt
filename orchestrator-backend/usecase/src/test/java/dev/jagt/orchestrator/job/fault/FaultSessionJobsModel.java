package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.session.AliveFile;
import dev.jagt.orchestrator.job.session.AliveStamp;
import dev.jagt.orchestrator.job.session.ScenarioEndingJob;
import dev.jagt.orchestrator.job.session.SessionWakeJob;
import dev.jagt.orchestrator.job.session.held.HeldStartResume;
import dev.jagt.orchestrator.job.session.held.HeldStarts;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.service.SessionActivity;
import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.service.presence.SessionProbe;
import dev.jagt.orchestrator.service.presence.SessionWakes;
import dev.jagt.orchestrator.service.scenario.ScenarioWindows;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.stream.Stream;
import org.mockito.Mockito;

/** The jobs that watch a task's session, over collaborators no schedule scripts. */
final class FaultSessionJobsModel {

  private final ScenarioWindows windows =
      FaultUnscriptedModel.port(ScenarioWindows.class, "scenario windows");
  private final SessionProbe probe = FaultUnscriptedModel.port(SessionProbe.class, "probe");
  private final SessionWakes wakes = FaultUnscriptedModel.port(SessionWakes.class, "wakes");
  private final SessionActivity activity =
      FaultUnscriptedModel.port(SessionActivity.class, "activity");
  private final StepRelay relay = FaultUnscriptedModel.port(StepRelay.class, "step relay");

  private final PendingStarts starts = FaultUnscriptedModel.port(PendingStarts.class, "starts");
  private final StartGate gate = FaultUnscriptedModel.port(StartGate.class, "start gate");
  private final TaskLauncher launcher = FaultUnscriptedModel.port(TaskLauncher.class, "launcher");

  List<BackgroundJob> build(Path root, Clock clock) {
    return List.of(
        new AliveStamp(new AliveFile(new MarkerPaths(new Layout(root, null))), clock),
        new ScenarioEndingJob(windows, probe),
        new SessionWakeJob(wakes, activity, relay, new FakeJobFaults()),
        new HeldStarts(starts, gate, new HeldStartResume(launcher, starts, new FakeJobFaults())));
  }

  void close() {
    Stream.of(windows, probe, wakes, activity, relay, starts, gate, launcher)
        .forEach(Mockito.framework()::clearInlineMock);
  }
}
