package dev.jagt.orchestrator.command.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.terminal.CommandWindows;
import dev.jagt.orchestrator.port.terminal.TaskWindows;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import java.util.List;
import org.junit.jupiter.api.Test;

class LoginCommandTest {

  private final ReachLedger reach = new ReachLedger();
  private final TaskWindows sessions = mock(TaskWindows.class);
  private final CommandWindows commands = mock(CommandWindows.class);
  private final ConfigService config = mock(ConfigService.class);
  private final LoginCommand login = new LoginCommand(reach, sessions, commands, config);

  @Test
  void opensTheFixAsTheProcessOfWindowOfItsOwn() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(sessions.sessionName(any())).thenReturn("jagt");
    reach.lost(
        new ReachLost(
            "glab",
            "git.example.invalid",
            List.of("glab", "auth", "login", "--hostname", "git.example.invalid"),
            "glab not logged in"));

    login.run("");

    verify(commands)
        .openCommandWindow(
            "jagt",
            "jagt",
            "login",
            List.of("glab", "auth", "login", "--hostname", "git.example.invalid"));
  }

  @Test
  void bringsTheLoginWindowToTheFrontForTheHumanWhoAskedForIt() {
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(sessions.sessionName(any())).thenReturn("jagt");
    reach.lost(
        new ReachLost("glab", "git.example.invalid", List.of("glab", "auth", "login"), "no login"));

    login.run("");

    verify(sessions).focusTaskWindow("jagt", "jagt", "login");
  }

  @Test
  void opensNothingWhereTheLostReachHasNoCommandToFixIt() {
    reach.lost(new ReachLost("glab", "git.example.invalid", List.of(), "glab is not installed"));

    assertThatThrownBy(() -> login.run("")).isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(sessions, commands);
  }

  @Test
  void opensNothingWhereNoReachIsLost() {
    assertThatThrownBy(() -> login.run("")).isInstanceOf(IllegalArgumentException.class);
    assertThat(reach.standing()).isEmpty();
    verifyNoInteractions(sessions, commands);
  }
}
