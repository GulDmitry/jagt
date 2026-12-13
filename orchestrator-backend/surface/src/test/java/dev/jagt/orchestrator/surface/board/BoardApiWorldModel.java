package dev.jagt.orchestrator.surface.board;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.command.GlobalCommands;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.scheduler.JobExecution;
import dev.jagt.orchestrator.job.scheduler.JobFaultBook;
import dev.jagt.orchestrator.job.scheduler.JobRunner;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.role.HeaderChips;
import dev.jagt.orchestrator.service.role.model.ModelRoles;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.TaskScheduler;

public final class BoardApiWorldModel {

  private final TaskViews taskViews;
  private final TaskEventStream stream;
  private final List<GlobalCommand> commands;
  private final List<BackgroundJob> jobs;
  private final ReachLedger reach;
  private final List<HeaderChips> chips;

  private BoardApiWorldModel(
      TaskViews taskViews,
      TaskEventStream stream,
      List<GlobalCommand> commands,
      List<BackgroundJob> jobs,
      ReachLedger reach,
      List<HeaderChips> chips) {
    this.taskViews = taskViews;
    this.stream = stream;
    this.commands = commands;
    this.jobs = jobs;
    this.reach = reach;
    this.chips = chips;
  }

  public static BoardApiWorldModel boardApi(TaskViews taskViews) {
    return new BoardApiWorldModel(
        taskViews, mock(TaskEventStream.class), List.of(), List.of(), new ReachLedger(), List.of());
  }

  public BoardApiWorldModel withStream(TaskEventStream stream) {
    return new BoardApiWorldModel(taskViews, stream, commands, jobs, reach, chips);
  }

  public BoardApiWorldModel withCommands(List<GlobalCommand> commands) {
    return new BoardApiWorldModel(taskViews, stream, commands, jobs, reach, chips);
  }

  public BoardApiWorldModel withJobs(List<BackgroundJob> jobs) {
    return new BoardApiWorldModel(taskViews, stream, commands, jobs, reach, chips);
  }

  public BoardApiWorldModel withReach(ReachLedger reach) {
    return new BoardApiWorldModel(taskViews, stream, commands, jobs, reach, chips);
  }

  public BoardApiWorldModel withChips(List<HeaderChips> chips) {
    return new BoardApiWorldModel(taskViews, stream, commands, jobs, reach, chips);
  }

  public BoardApiController build() {
    BoardStop idleStop =
        new BoardStop(
            new OrchestratorPaths(
                    OrchestratorProperties.defaults()
                        .withRoot("/state")
                        .withStateFile("/state/state.json"),
                    FakeHost.machine())
                .markerPaths(),
            new FakeClock());
    return new BoardApiController(
        taskViews,
        stream,
        new GlobalCommands(commands),
        new HeaderState(
            new JobScheduler(
                new JobScheduler.Catalog(jobs, List.of()),
                mock(TaskScheduler.class),
                new JobRunner(
                    new FakeClock(),
                    new JobExecution(idleStop, new JobFaultBook(), mock(StateService.class)),
                    mock(ApplicationEventPublisher.class))),
            reach,
            new FakeClock(),
            chips,
            new ModelRoles(List.of())));
  }
}
