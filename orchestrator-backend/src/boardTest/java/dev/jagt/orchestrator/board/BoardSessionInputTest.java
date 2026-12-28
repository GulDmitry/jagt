package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static dev.jagt.orchestrator.board.TestReplyDraftBuilder.replyDraft;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowStream;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardSessionInputTest extends BoardPageContext {

  @Autowired
  BoardSessionInputTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void blankLineAtTheSessionTabIsNeverSaidWhileTheNextLineIs() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("compiling"));
    when(getTyping().say("ABC-1", "go")).thenReturn("Said to the agent.");
    openBoard();

    getPage().locator("#pane .dock .say input").fill("   ");
    getPage().locator("#pane .dock .say input").press("Enter");
    getPage().locator("#pane .dock .say input").fill("go");
    getPage().locator("#pane .dock .say input").press("Enter");

    assertThat(getPage().locator("#toasts .toast")).hasText("Said to the agent.");
    verify(getTyping(), never()).say("ABC-1", "");
  }

  @Test
  void keyButtonOnTheSessionTabPressesThatKeyInTheSession() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    WindowStream.WindowView view = mock(WindowStream.WindowView.class);
    when(getStreams().ofTask(eq("ABC-1"), anyInt(), anyInt(), any()))
        .thenReturn(new Reading.Read<>(view));
    when(getTyping().press("ABC-1", WindowInput.Key.ENTER)).thenReturn("Pressed Enter.");
    openBoard();
    getPage().locator("#pane .tabs button[data-tab=session]").click();

    getPage().locator("#pane .keys button[data-press=ENTER]").click();

    verify(getTyping(), timeout(5000)).press("ABC-1", WindowInput.Key.ENTER);
  }

  @Test
  void blankLineAtAnOpenRoundIsNeverSaidWhileTheNextLineIs() throws IOException {
    replyDraft(BoardRootModel.ROOT)
        .withKey("ABC-5")
        .withText("## thread 1\nFIXED - Renamed it.\n")
        .build();
    putReviewTask("ABC-5");
    when(getTyping().say("a5", "go")).thenReturn("Said to the agent.");
    openLiveBoard();
    ask(getPage(), "replies a5");

    getPage().locator("#say").fill("  ");
    getPage().locator("#say").press("Enter");
    getPage().locator("#say").fill("go");
    getPage().locator("#say").press("Enter");

    assertThat(getPage().locator("#said")).isVisible();
    verify(getTyping(), never()).say(eq("a5"), eq(""));
  }

  @Test
  void verbTypedForTaskThatCannotTakeItSendsNothing() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openLiveBoard();

    getPage()
        .waitForRequest(
            request -> "POST".equals(request.method()), () -> ask(getPage(), "revert a1"));

    assertThat(getPage().locator("#tasks .row .alias")).hasText("a1");
    verifyNoInteractions(getCommands());
  }
}
