package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import dev.jagt.orchestrator.flow.Pressed;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.port.terminal.WindowStream;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardSessionTabTest extends BoardPageContext {

  @Autowired
  BoardSessionTabTest(FakeBreakableJob breakable, StateService state) {
    super(breakable, state);
  }

  @Test
  void theSessionTabStreamsTheSessionsTerminalAndSendsLineToThatSession() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    WindowStream.WindowView view = mock(WindowStream.WindowView.class);
    when(getStreams().ofTask(eq("ABC-1"), anyInt(), anyInt(), any()))
        .thenAnswer(call -> {
          call.<WindowStream.OutputSink>getArgument(3).output("✗ two tests fail".getBytes(UTF_8));
          return new Reading.Read<>(view);
        });
    when(getTyping().say("ABC-1", "mock the storage")).thenReturn("Said to the agent.");
    openBoard();
    assertThat(getPage().locator("#pane article .alias")).hasText("a1");

    getPage().locator("#pane .tabs button[data-tab=session]").click();
    assertThat(getPage().locator("#pane .session .terminal")).containsText("✗ two tests fail");
    getPage().locator("#pane .say input").fill("mock the storage");
    getPage().locator("#pane .say input").press("Enter");

    assertThat(getPage().locator("#toasts .toast")).hasText("Said to the agent.");
    verify(getTyping()).say("ABC-1", "mock the storage");
  }

  @Test
  void whatIsTypedInTheSessionTabsTerminalReachesTheSession() {
    WindowStream.WindowView view = mock(WindowStream.WindowView.class);
    when(getStreams().ofTask(eq("ABC-1"), anyInt(), anyInt(), any()))
        .thenReturn(new Reading.Read<>(view));
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    openBoard();
    getPage().locator("#pane .tabs button[data-tab=session]").click();

    getPage().locator("#pane .session .terminal textarea").focus();
    getPage().keyboard().type("l");

    verify(view, timeout(5000)).type("l");
  }

  @Test
  void leavingTheSessionTabClosesTheLiveView() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    WindowStream.WindowView view = mock(WindowStream.WindowView.class);
    doReturn(new Reading.Read<>(view))
        .when(getStreams())
        .ofTask(eq("ABC-1"), anyInt(), anyInt(), any());
    openBoard();
    getPage().locator("#pane .tabs button[data-tab=session]").click();
    assertThat(getPage().locator("#pane .session .terminal")).isVisible();
    verify(view, never()).close();

    getPage().locator("#pane .tabs button[data-tab=overview]").click();

    verify(view, timeout(5000)).close();
  }

  @Test
  void theSessionTabSaysNoWindowHoldsTheSessionWhereTheStreamFindsNone() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getStreams().ofTask(eq("ABC-1"), anyInt(), anyInt(), any()))
        .thenReturn(new Reading.Gone<>());
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=session]").click();

    assertThat(getPage().locator("#pane .session")).containsText("no window holds this session");
  }

  @Test
  void theSessionTabStreamsTheLoginWindowAndSaysToIt() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getWindows().open()).thenReturn(List.of("login"));
    when(getStreams().ofTask(eq("ABC-1"), anyInt(), anyInt(), any()))
        .thenReturn(new Reading.Gone<>());
    WindowStream.WindowView view = mock(WindowStream.WindowView.class);
    when(getStreams().ofWindow(eq("login"), anyInt(), anyInt(), any()))
        .thenAnswer(call -> {
          call.<WindowStream.OutputSink>getArgument(3)
              .output("code ABCD-1234 at https://host.example.invalid/device".getBytes(UTF_8));
          return new Reading.Read<>(view);
        });
    when(getWindows().say("login", "y")).thenReturn("Said to login.");
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=session]").click();
    assertThat(getPage().locator("#pane .session")).containsText("no window holds this session");
    getPage().locator("#pane .session button[data-window=login]").click();
    assertThat(getPage().locator("#pane .session .terminal"))
        .containsText("code ABCD-1234 at https://host.example.invalid/device");
    getPage().locator("#pane .say input").fill("y");
    getPage().locator("#pane .say input").press("Enter");

    assertThat(getPage().locator("#toasts .toast")).hasText("Said to login.");
    verify(getWindows()).say("login", "y");
  }

  @Test
  void theTaskButtonBringsTheTasksOwnWindowBackAfterAnotherWindowWasPicked() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getWindows().open()).thenReturn(List.of("login"));
    when(getStreams().ofWindow(eq("login"), anyInt(), anyInt(), any()))
        .thenReturn(new Reading.Read<>(mock(WindowStream.WindowView.class)));
    openBoard();
    getPage().locator("#pane .tabs button[data-tab=session]").click();
    getPage().locator("#pane .session button[data-window=login]").click();
    assertThat(getPage().locator("#pane .session button[data-window=login]"))
        .hasAttribute("aria-pressed", "true");

    getPage().locator("#pane .session button[data-window='']").click();

    assertThat(getPage().locator("#pane .session button[data-window='']"))
        .hasAttribute("aria-pressed", "true");
    assertThat(getPage().locator("#pane .session button[data-window=login]"))
        .hasAttribute("aria-pressed", "false");
  }

  @Test
  void theSessionTabRunsTheLineThroughTheRunVerbInsteadOfSayingIt() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("compiling"));
    when(getCommands().executeLine("ABC-1", TaskAction.RUN, "ls -la"))
        .thenReturn("Run in the agent's window.");
    openBoard();

    getPage().locator("#pane .tabs button[data-tab=session]").click();
    getPage().locator("#pane .say input").fill("ls -la");
    getPage().locator("#pane .say button[data-run]").click();

    assertThat(getPage().locator("#toasts .toast")).hasText("Run in the agent's window.");
    verify(getCommands()).executeLine("ABC-1", TaskAction.RUN, "ls -la");
    verify(getTyping(), org.mockito.Mockito.never()).say("ABC-1", "ls -la");
  }

  @Test
  void theSessionTabReadsItsWindowsAgainEveryFiveSeconds(Page page) {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getScreens().screen("ABC-1")).thenReturn(new Reading.Read<>("compiling"));
    page.navigate("http://localhost:" + getPort() + "/");
    page.locator("#pane .tabs button[data-tab=session]").click();
    assertThat(page.locator("#pane .session")).isVisible();

    page.waitForRequest("**/api/windows", () -> getPages().runClockFor(5_000));
  }

  @Test
  void theSessionTabRefreshesTheLocalFilesAndTheToastNamesTheEnding() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());
    when(getCommands().press("ABC-1", TaskAction.REFRESH, null))
        .thenReturn(new Pressed("refresh ABC-1: finished, 1 file(s) copied", Outcome.Kind.OK));
    openBoard();
    assertThat(getPage().locator("#pane article .alias")).hasText("a1");
    assertThat(getPage().locator("#pane article .actions button[data-action=refresh]")).hasCount(0);

    getPage().locator("#pane .tabs button[data-tab=session]").click();
    getPage().locator("#pane .session button[data-action=refresh]").click();

    assertThat(getPage().locator("#toasts .toast"))
        .hasText("refresh ABC-1: finished, 1 file(s) copied");
    verify(getCommands()).press("ABC-1", TaskAction.REFRESH, null);
  }
}
