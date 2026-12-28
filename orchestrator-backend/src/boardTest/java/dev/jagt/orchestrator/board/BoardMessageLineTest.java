package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestUnansweredQuestionTaskBuilder.unansweredQuestion;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.master.Master;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

class BoardMessageLineTest extends BoardPageContext {

  @Autowired
  BoardMessageLineTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @ParameterizedTest
  @ValueSource(strings = {"overview", "artifacts", "diff"})
  void theMessageLineUnderAnyTabTellsThatTasksSessionAndClears(String tab) {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("compiling"));
    when(getTyping().say("ABC-1", "use the fake clock")).thenReturn("Said to the agent.");
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=" + tab + "]").click();
    getPage().locator("#pane .dock .say input").fill("use the fake clock");
    getPage().locator("#pane .dock .say input").press("Enter");

    assertThat(getPage().locator("#toasts .toast")).hasText("Said to the agent.");
    assertThat(getPage().locator("#pane .dock .say input")).hasValue("");
    verify(getTyping()).say("ABC-1", "use the fake clock");
  }

  @Test
  @Tag("scenario:board-workspace/a-row-shows-what-its-agent-does")
  void theWorkingRowEndsItsSecondLineInTheSessionsLastScreenLineWithTheLineWholeInTheHover() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1"))
        .thenReturn(new Reading.Read<>("compiling\n> running tests\n\n"));
    openBoard();

    assertThat(getPage().locator("#tasks .row-facts .row-activity")).hasText("> running tests");
    assertThat(getPage().locator("#tasks .row-facts .row-activity"))
        .hasAttribute("data-tip", "> running tests");
  }

  @Test
  @Tag("scenario:board-workspace/a-row-shows-what-its-agent-does")
  void aRowWhoseAgentDoesNotWorkShowsNoScreenLine() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.PLAN_PENDING)
                .work(wb -> wb.master(Master.defaults().withLeft("approve the plan")))
                .build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("> running tests"));
    openBoard();

    assertThat(getPage().locator("#tasks .row-activity")).hasCount(0);
  }

  @Test
  void theWorkingSessionsLastNonBlankLinePeeksAboveTheMessageLine() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1"))
        .thenReturn(new Reading.Read<>("compiling\n> running tests\n\n  \n"));
    openBoard();

    assertThat(getPage().locator("#pane .dock .peek")).hasText("> running tests");
  }

  @Test
  void theOpenTasksPeekReadsItsScreenAgainEveryFiveSeconds(Page page) {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("compiling"));
    page.navigate("http://localhost:" + getPort() + "/");
    assertThat(page.locator("#pane .dock .peek")).hasText("compiling");
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("tests green"));

    getPages().runClockFor(5_000);

    assertThat(page.locator("#pane .dock .peek")).hasText("tests green");
  }

  @Test
  void theMessageLineIsDisabledAndSaysWhyWhenNoWindowHoldsTheSession() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Gone<>());
    openBoard();

    assertThat(getPage().locator("#pane .dock .say input")).isDisabled();
    assertThat(getPage().locator("#pane .dock .say input"))
        .hasAttribute("placeholder", "no window holds it");
    assertThat(getPage().locator("#pane .dock .say button").first()).isDisabled();
  }

  @Test
  @Tag("scenario:board-workspace/the-message-line-stands-under-the-question")
  void theMessageLineStandsUnderTheQuestionAndHoldsTheFocusWhenTheTaskNeedsInput() {
    getState()
        .putTask(
            "ABC-1",
            unansweredQuestion(alphaTask("ABC-1", TaskStatus.IN_PROGRESS), "which retry budget")
                .build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("waiting"));

    openBoard();

    assertThat(getPage().locator("#pane article .dock .say input")).isFocused();
    assertThat(getPage().locator("#pane .say")).hasCount(1);
    assertThat(getPage().locator("#pane > .dock")).hasCount(0);
  }

  @Test
  @Tag("scenario:board-workspace/options-stand-as-chips-under-the-question")
  void aChipFillsTheMessageLineWithItsAnswerAndSendsNothing() throws IOException {
    Path worktree = Files.createDirectories(BoardRootModel.ROOT.resolve("ABC-1-alpha"));
    Files.writeString(worktree.resolve("task_notes.md"), "option: 3\noption: 5\npick: 5\n");
    getState()
        .putTask(
            "ABC-1",
            unansweredQuestion(alphaTask("ABC-1", TaskStatus.IN_PROGRESS), "which retry budget")
                .build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("waiting"));
    openBoard();

    assertThat(getPage().locator("#pane .options button")).hasCount(2);
    assertThat(getPage().locator("#pane .options button.primary")).hasText("5");
    getPage().locator("#pane .options button:not(.primary)").click();

    assertThat(getPage().locator("#pane .dock .say input")).hasValue("3");
    verify(getTyping(), never()).say(anyString(), anyString());
  }

  @Test
  @Tag("scenario:board-workspace/a-commit-sha-shows-nine-characters")
  void aFullShaInTheQuestionShowsNineCharactersAndItsHoverHoldsItWhole() {
    String sha = "0123456789abcdef0123456789abcdef01234567";
    String question = "keep " + sha + " or drop it";
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.message(question).report(AgentReport.QUESTION))
                .build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("waiting"));

    openBoard();

    assertThat(getPage().locator("#pane article .detail span")).hasText("012345678");
    assertThat(getPage().locator("#pane article .detail span")).hasAttribute("data-tip", sha);
  }

  @Test
  void theSessionTabHasOneMessageLineOnly() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("compiling"));
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=session]").click();

    assertThat(getPage().locator("#pane .say")).hasCount(1);
    assertThat(getPage().locator("#pane .session .say")).hasCount(0);
  }
}
