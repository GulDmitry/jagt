package dev.jagt.orchestrator.surface.board.task;

import static dev.jagt.orchestrator.surface.board.task.TestPaletteContextBuilder.paletteContext;
import static dev.jagt.orchestrator.surface.board.task.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.command.GlobalCommands;
import dev.jagt.orchestrator.command.builtin.DoCommand;
import dev.jagt.orchestrator.command.builtin.ResumeCommand;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;

/** One review-pending task behind a palette, a mocked launcher and a mocked command service. */
record DispatchWorldModel(
    CommandService commands,
    TaskLauncher launcher,
    GlobalCommands globals,
    PaletteContext palette) {

  static DispatchWorldModel over(Path root) {
    CommandService commands = mock(CommandService.class);
    TaskLauncher launcher = mock(TaskLauncher.class);
    GlobalCommands globals =
        new GlobalCommands(
            List.of(
                new DoCommand(launcher), new ResumeCommand(launcher, mock(PendingStarts.class))));
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    StateService state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.alias("a1").title("Widget layout is off"))
            .build());
    return new DispatchWorldModel(
        commands,
        launcher,
        globals,
        paletteContext().build(state, config, globals, mock(SessionScreens.class)));
  }
}
