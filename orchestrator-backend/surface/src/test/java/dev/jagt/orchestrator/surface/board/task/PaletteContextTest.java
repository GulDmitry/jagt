package dev.jagt.orchestrator.surface.board.task;

import static dev.jagt.orchestrator.surface.board.task.TestPaletteContextBuilder.paletteContext;
import static dev.jagt.orchestrator.surface.board.task.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.command.GlobalCommands;
import dev.jagt.orchestrator.command.builtin.DoCommand;
import dev.jagt.orchestrator.command.builtin.ResumeCommand;
import dev.jagt.orchestrator.port.assistant.CommandAssistant;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TaskLauncher;
import dev.jagt.orchestrator.service.launch.pending.PendingStarts;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PaletteContextTest {

  private final ConfigService config = mock(ConfigService.class);
  private final SessionScreens screens = mock(SessionScreens.class);
  private final TaskLauncher launcher = mock(TaskLauncher.class);
  private final GlobalCommands globals =
      new GlobalCommands(
          List.of(new DoCommand(launcher), new ResumeCommand(launcher, mock(PendingStarts.class))));

  @TempDir private Path root;

  private StateService state;

  @BeforeEach
  void setUp() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    state = stateService().withRoot(root).build();
  }

  @Test
  void tellsTheModelOnlyAboutRealTasksAndTheirLegalActions() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.alias("a1").title("Widget layout is off"))
            .build());
    CommandAssistant.Menu menu = paletteContext().build(state, config, globals, screens).menu();

    assertThat(menu.prompt())
        .contains("id=ABC-1", "alias=a1", "status=REVIEW_PENDING", "Widget layout is off")
        .contains("legal=ship")
        .contains("- deploy:", "- revert:", "- do:", "- resume:");
  }

  @Test
  void namesTaskWithoutAnAliasByItsIdAlone() {
    state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING).build());
    PaletteContext board = paletteContext().build(state, config, globals, screens);

    CommandAssistant.Menu menu = board.menu();

    assertThat(menu.tasks()).containsExactly("ABC-1");
  }

  @Test
  void resolvesProposedAliasToTheTaskItNames() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.alias("a1"))
            .build());
    PaletteContext board = new PaletteContext(state, mock(TaskViews.class), globals);

    assertThat(board.existingTask(" a1 ")).isEqualTo("ABC-1");
  }

  @Test
  void refusesBlankProposal() {
    PaletteContext board = new PaletteContext(state, mock(TaskViews.class), globals);

    assertThat(board.existingTask("  ")).isNull();
  }

  @Test
  void refusesProposedTaskThatDoesNotExist() {
    PaletteContext board = new PaletteContext(state, mock(TaskViews.class), globals);

    assertThat(board.existingTask("ABC-99")).isNull();
  }

  @Test
  void offersTheModelOnlyTheWordsItMayAnswerWith() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.REVIEW_PENDING)
            .ticket(tb -> tb.alias("a1").title("Widget layout is off"))
            .build());
    CommandAssistant.Menu menu = paletteContext().build(state, config, globals, screens).menu();

    assertThat(menu.tasks()).containsExactly("ABC-1", "a1");
    assertThat(menu.commands()).contains("ship", "deploy", "do", "resume").doesNotContain("none");
  }

  @Test
  void leavesOutGlobalCommandTheModelMayNotPropose() {
    GlobalCommand unproposable = mock(GlobalCommand.class);
    when(unproposable.id()).thenReturn("stats");
    GlobalCommands withStats =
        new GlobalCommands(
            List.of(
                unproposable,
                new DoCommand(launcher),
                new ResumeCommand(launcher, mock(PendingStarts.class))));

    CommandAssistant.Menu menu = paletteContext().build(state, config, withStats, screens).menu();

    assertThat(menu.commands()).contains("do", "resume").doesNotContain("stats");
  }

  @Test
  void saysOnlyTheProposableCommandsApplyWhenNoTaskIsRegistered() {
    CommandAssistant.Menu menu = paletteContext().build(state, config, globals, screens).menu();

    assertThat(menu.prompt())
        .contains("NONE, so only `do`, `resume` or `none` can apply")
        .contains("- do: start a NEW task", "- resume: take over an EXISTING review request");
  }
}
