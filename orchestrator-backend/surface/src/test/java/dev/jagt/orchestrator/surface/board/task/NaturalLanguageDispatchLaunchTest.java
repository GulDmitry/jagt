package dev.jagt.orchestrator.surface.board.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.CommandAssistant;
import dev.jagt.orchestrator.port.assistant.CommandAssistant.CommandProposal;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.task.launch.LaunchRequest;
import dev.jagt.orchestrator.task.launch.Launched;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NaturalLanguageDispatchLaunchTest {

  @TempDir private Path root;

  private DispatchWorldModel world;

  @BeforeEach
  void setUp() {
    world = DispatchWorldModel.over(root);
  }

  @Test
  void startsNewTaskWhenTheRequestIsDoAndCarriesTheTicketThrough() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(new CommandProposal("do", "", "ABC-42", "a new ticket"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());
    when(world.launcher().launch(LaunchRequest.of("ABC-42")))
        .thenReturn(Launched.created("ABC-42", "Task ABC-42 initialized"));

    String result = dispatch.interpret("pick up ABC-42");

    assertThat(result).isEqualTo("understood as `do ABC-42` — Task ABC-42 initialized");
  }

  @Test
  void opensTaskAsThePalettes() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(new CommandProposal("do", "", "ABC-42", "a new ticket"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());
    AtomicReference<ActionOrigin> openedBy = new AtomicReference<>();
    when(world.launcher().launch(LaunchRequest.of("ABC-42")))
        .thenAnswer(_ -> {
          openedBy.set(OriginContext.current());
          return Launched.created("ABC-42", "Task ABC-42 initialized");
        });

    dispatch.interpret("pick up ABC-42");

    assertThat(openedBy.get()).isEqualTo(ActionOrigin.PALETTE);
  }

  @Test
  void resumesReviewRequestWhenTheRequestIsUrlToOne() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(
            new CommandProposal("resume", "", "https://host/mr/42", "an existing merge request"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());
    when(world.launcher().resume("https://host/mr/42"))
        .thenReturn(Launched.created("PROJ-1", "Resumed PROJ-1"));

    assertThat(dispatch.interpret("take over this MR https://host/mr/42"))
        .isEqualTo("understood as `resume https://host/mr/42` — Resumed PROJ-1");
  }

  @Test
  void refusesToResumeWithoutUrlBecauseThereIsNothingToTakeOver() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(
            new CommandProposal("resume", "", "ABC-1", "no url given"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());

    assertThat(dispatch.interpret("resume that thing")).contains("no review-request URL was named");
    verifyNoInteractions(world.launcher());
  }

  @Test
  void asksForTheTicketWhenDoArrivesWithoutOne() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(
            new CommandProposal("do", "", "", "no ticket in the request"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());

    String result = dispatch.interpret("start a new task");

    assertThat(result).contains("no ticket was named");
    verifyNoInteractions(world.launcher());
  }
}
