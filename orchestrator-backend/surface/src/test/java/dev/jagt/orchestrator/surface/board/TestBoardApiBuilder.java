package dev.jagt.orchestrator.surface.board;

import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.command.GlobalCommands;
import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobFaultBook;
import dev.jagt.orchestrator.job.JobScheduler;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.service.role.HeaderChips;
import dev.jagt.orchestrator.service.role.model.ModelRoles;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import java.util.List;
import lombok.With;
import org.springframework.scheduling.TaskScheduler;

@With
public record TestBoardApiBuilder(
    TaskViews taskViews,
    TaskEventStream stream,
    List<GlobalCommand> commands,
    List<BackgroundJob> jobs,
    ReachLedger reach,
    List<HeaderChips> chips) {

  public static TestBoardApiBuilder boardApi(TaskViews taskViews) {
    return new TestBoardApiBuilder(
        taskViews, mock(TaskEventStream.class), List.of(), List.of(), new ReachLedger(), List.of());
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
                new JobScheduler.Catalog(jobs, List.of(), new JobFaultBook()),
                mock(TaskScheduler.class),
                new FakeClock(),
                mock(StateService.class),
                idleStop),
            reach,
            new FakeClock(),
            chips,
            new ModelRoles(List.of())));
  }
}
