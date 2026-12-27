package dev.jagt.orchestrator.surface.board;

import static dev.jagt.orchestrator.surface.board.BoardApiWorldModel.boardApi;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.service.task.TaskViews;
import java.util.List;
import org.junit.jupiter.api.Test;

class BoardApiControllerExecuteTest {

  @Test
  void runsCommandTypedAloneWithNothingAfterIt() {
    BoardApiController api =
        boardApi(mock(TaskViews.class))
            .withCommands(List.of(new FakeDeclaredCommand("do", "start a task", false, 40)))
            .build();

    assertThat(api.execute("do", null, null).message()).isEqualTo("do report");
  }

  @Test
  void handsTheBodyOfPressToTheCommandItRuns() {
    GlobalCommand replies = mock(GlobalCommand.class);
    when(replies.id()).thenReturn("replies");
    when(replies.report()).thenReturn(true);
    when(replies.run("a1", "{\"21\":\"Done.\"}")).thenReturn("posted 1");
    BoardApiController api = boardApi(mock(TaskViews.class)).withCommands(List.of(replies)).build();

    assertThat(api.execute("replies", "a1", "{\"21\":\"Done.\"}").message()).isEqualTo("posted 1");
  }
}
