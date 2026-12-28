package dev.jagt.orchestrator.service.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.port.terminal.WindowInput;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.TestProjectConfigBuilder;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OpenedWindowsTest {

  private final TaskWindows taskWindows = mock(TaskWindows.class);
  private final WindowScreen windowScreen = mock(WindowScreen.class);
  private final WindowInput windowInput = mock(WindowInput.class);
  private final ConfigService config = mock(ConfigService.class);
  private final OpenedWindows windows =
      new OpenedWindows(taskWindows, windowScreen, windowInput, config);

  @Test
  void listsTheLoginAndTheScenariosWindowOfEachProjectThatAreOpen() {
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "alpha", TestProjectConfigBuilder.projectConfig().build(),
                        "beta", TestProjectConfigBuilder.projectConfig().build())));
    when(taskWindows.sessionName(any())).thenReturn("jagt");
    when(windowScreen.taskWindowState("jagt", "login"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));
    when(windowScreen.taskWindowState("jagt", "acceptance-alpha"))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.DEAD_SHELL));
    when(windowScreen.taskWindowState("jagt", "acceptance-beta")).thenReturn(new Reading.Gone<>());

    assertThat(windows.open()).containsExactlyInAnyOrder("login", "acceptance-alpha");
  }

  @Test
  void readsTheLoginScreenWithoutColourCodes() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(taskWindows.sessionName(any())).thenReturn("jagt");
    when(windowScreen.screenOf("jagt", "login"))
        .thenReturn(new Reading.Read<>("\u001b[1mcode ABCD-1234\u001b[0m  \n"));

    assertThat(windows.screen("login")).isEqualTo(new Reading.Read<>("code ABCD-1234"));
  }

  @Test
  void namesTheLoginWindowInTheSessionItIsIn() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(taskWindows.sessionName(any())).thenReturn("jagt");

    assertThat(windows.windowOf("login").session()).isEqualTo("jagt");
    assertThat(windows.windowOf("login").name()).isEqualTo("login");
  }

  @Test
  void namesNoWindowJagtDoesNotOpen() {
    when(config.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(() -> windows.windowOf("ABC-42"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void typesTheLineIntoTheLoginWindow() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(taskWindows.sessionName(any())).thenReturn("jagt");
    when(windowInput.nudgeTaskWindow("jagt", "login", "y")).thenReturn(true);

    assertThat(windows.say("login", "y")).isEqualTo("Said to login.");
  }

  @Test
  void typesTheRedirectUrlTheBrowserFailedToLoadIntoTheLoginWindowUnchanged() {
    String redirect = "http://localhost:43817/callback?code=a%2Fb&state=c-d";
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(taskWindows.sessionName(any())).thenReturn("jagt");
    when(windowInput.nudgeTaskWindow("jagt", "login", redirect)).thenReturn(true);

    String said = windows.say("login", redirect);

    assertThat(said).isEqualTo("Said to login.");
  }

  @Test
  void refusesWindowJagtDoesNotOpenAndTypesNothing() {
    when(config.load()).thenReturn(ConfigFile.defaults());

    assertThatThrownBy(() -> windows.say("ABC-42", "y"))
        .isInstanceOf(IllegalArgumentException.class);
    verify(windowInput, never()).nudgeTaskWindow(any(), any(), any());
  }

  @Test
  void refusesToSayToLoginWindowThatIsGone() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(taskWindows.sessionName(any())).thenReturn("jagt");
    when(windowInput.nudgeTaskWindow("jagt", "login", "y")).thenReturn(false);

    assertThatThrownBy(() -> windows.say("login", "y")).isInstanceOf(IllegalStateException.class);
  }
}
