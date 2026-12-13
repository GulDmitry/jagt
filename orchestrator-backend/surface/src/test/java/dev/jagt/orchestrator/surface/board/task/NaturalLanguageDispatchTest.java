package dev.jagt.orchestrator.surface.board.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;
import static org.assertj.core.api.InstanceOfAssertFactories.type;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.command.GlobalCommands;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CommandAssistant;
import dev.jagt.orchestrator.port.assistant.CommandAssistant.CommandProposal;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class NaturalLanguageDispatchTest {

  @TempDir private Path root;

  private DispatchWorldModel world;

  @BeforeEach
  void setUp() {
    world = DispatchWorldModel.over(root);
  }

  @Test
  void answersWithTheCurrentVerbWhenTheProposalEchoedTheSpellingItWasRenamedFrom() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(
            new CommandProposal("review", "a1", "", "the human said review"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());
    when(world.commands().execute("ABC-1", TaskAction.SWEEP))
        .thenReturn("sweep ABC-1: checks success");

    String result = dispatch.interpret("what does the review say on a1");

    assertThat(result).isEqualTo("understood as `sweep ABC-1` — sweep ABC-1: checks success");
  }

  @Test
  void runsTheMappedActionThroughTheSameGateButtonUsesAndSaysWhatItUnderstood() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(
            new CommandProposal("ship", "a1", "", "the only task about layout"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());
    when(world.commands().execute("ABC-1", TaskAction.SHIP)).thenReturn("ship ABC-1: pushed");

    String result = dispatch.interpret("push the layout one for review");

    assertThat(result).isEqualTo("understood as `ship ABC-1` — ship ABC-1: pushed");
  }

  @Test
  void keepsTheInterpretationVisibleWhenTheGateRefusesWhatWasUnderstood() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(
            new CommandProposal("deploy", "a1", "", "asked to release it"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());
    when(world.commands().execute("ABC-1", TaskAction.DEPLOY))
        .thenThrow(
            new Refusal(
                Refusal.Code.NOT_AVAILABLE,
                "Deploy is not available for ABC-1 (it is REVIEW_PENDING)"));

    assertThatThrownBy(() -> dispatch.interpret("put the layout one live"))
        .asInstanceOf(type(Refusal.class))
        .satisfies(refused -> assertThat(refused.code()).isEqualTo(Refusal.Code.NOT_AVAILABLE))
        .extracting(Throwable::getMessage)
        .isEqualTo(
            "understood as `deploy ABC-1` — refused: Deploy is not available for ABC-1"
                + " (it is REVIEW_PENDING)");
  }

  @Test
  void refusesTaskTheModelInventedInsteadOfActingOnSomethingNear() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(new CommandProposal("ship", "ABC-99", "", "guessed"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());

    String result = dispatch.interpret("ship the other one");

    assertThat(result).contains("not which task");
    verifyNoInteractions(world.commands());
  }

  @Test
  void refusesGlobalCommandTheModelMayNotPropose() {
    GlobalCommand unproposable = mock(GlobalCommand.class);
    when(unproposable.id()).thenReturn("stats");
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(
            new FakeProposingCommandAssistant(new CommandProposal("stats", "", "", "")),
            world.palette(),
            world.commands(),
            new GlobalCommands(List.of(unproposable)));

    assertThat(dispatch.interpret("show me the numbers")).contains("unknown command 'stats'");
    verify(unproposable, never()).run(anyString());
  }

  @Test
  void refusesVerbThatIsNotInTheGrammar() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(new CommandProposal("rm-rf", "a1", "", ""));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());

    String result = dispatch.interpret("nuke it");

    assertThat(result).contains("unknown command 'rm-rf'");
    verifyNoInteractions(world.commands(), world.launcher());
  }

  @Test
  void reportsTheAmbiguityWhenTheModelCouldNotChooseRatherThanPickingOne() {
    CommandAssistant assistant =
        new FakeProposingCommandAssistant(
            new CommandProposal("none", "", "", "two tasks mention login"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());

    String result = dispatch.interpret("ship the login one");

    assertThat(result).contains("Not clear enough to act on: two tasks mention login");
    verifyNoInteractions(world.commands(), world.launcher());
  }

  @Test
  void saysSoWhenTheAssistantIsUnavailableInsteadOfFailingSilently() {
    CommandAssistant assistant = mock(CommandAssistant.class, _ -> Answer.unavailable());
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());

    assertThat(dispatch.interpret("do something")).contains("Could not reach the assistant");
    verifyNoInteractions(world.commands(), world.launcher());
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '"',
      value = {
        "\"   \"|Nothing to interpret.",
        "shipp|Unknown command 'shipp' — type `help` for the grammar, or say what you want in a"
            + " few words.",
        "prune all|jagt has no `prune`: cleaning up a merged branch is that one task's business,"
            + " and yours to do with git.",
        "prune|jagt has no `prune`: cleaning up a merged branch is that one task's business, and"
            + " yours to do with git."
      })
  void answersInputThatNeedsNoModelWithoutSpendingCall(String typed, String answer) {
    CommandAssistant assistant = mock(CommandAssistant.class, _ -> fail("the model was asked"));
    NaturalLanguageDispatch dispatch =
        new NaturalLanguageDispatch(assistant, world.palette(), world.commands(), world.globals());

    assertThat(dispatch.interpret(typed)).isEqualTo(answer);
    verifyNoInteractions(world.commands(), world.launcher());
  }
}
