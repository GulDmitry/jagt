package dev.jagt.orchestrator.command.host;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.ExitAfterAnswer;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.service.release.ReleaseSwitch;
import dev.jagt.orchestrator.service.release.Releases;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UpgradeCommandTest {

  private static final Releases.Kept KEPT = new Releases.Kept(Path.of("install"), "0.25.0");

  private final Releases releases = mock(Releases.class);
  private final HostMachine host = mock(HostMachine.class);
  private final ExitAfterAnswer exit = mock(ExitAfterAnswer.class);
  private final UpgradeCommand command =
      new UpgradeCommand(releases, new ReleaseSwitch(releases, host, exit));

  @Test
  void isOfferedWhileNewerReleaseIsKept() {
    when(releases.kept()).thenReturn(Optional.of(KEPT));

    assertThat(command.available()).isTrue();
  }

  @Test
  void isNotOfferedWhenNoNewerReleaseIsKept() {
    when(releases.kept()).thenReturn(Optional.empty());

    assertThat(command.available()).isFalse();
  }

  @Test
  void tellsTheHumanToRestartWhenTheLauncherDidNotStartJagt() {
    when(host.env("JAGT_LAUNCHER")).thenReturn(Optional.empty());
    when(releases.kept()).thenReturn(Optional.of(KEPT));
    when(releases.switchTo(Path.of("install"), "0.25.0"))
        .thenReturn(new Releases.Switched("0.25.0"));

    String reply = command.run("");

    assertThat(reply).isEqualTo("restart to run 0.25.0");
    verify(releases).switched("0.25.0");
    verify(exit, never()).afterAnswer(75);
  }

  @Test
  void exitsWithRunAgainCodeWhenTheLauncherStartedJagt() {
    when(host.env("JAGT_LAUNCHER")).thenReturn(Optional.of("1"));
    when(releases.kept()).thenReturn(Optional.of(KEPT));
    when(releases.switchTo(Path.of("install"), "0.25.0"))
        .thenReturn(new Releases.Switched("0.25.0"));

    String reply = command.run("");

    assertThat(reply).isEqualTo("restarting on 0.25.0");
    verify(exit).afterAnswer(75);
  }

  @Test
  void namesTheRefusalWhenTheSwitchIsRefused() {
    when(releases.kept()).thenReturn(Optional.of(KEPT));
    when(releases.switchTo(Path.of("install"), "0.25.0"))
        .thenReturn(new Releases.Refused(Releases.Refusal.MISMATCH));

    assertThatThrownBy(() -> command.run(""))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("upgrade to 0.25.0 refused: MISMATCH");
    verify(exit, never()).afterAnswer(75);
  }

  @Test
  void isRefusedWhenNothingNewerIsKept() {
    when(releases.kept()).thenReturn(Optional.empty());

    assertThatThrownBy(() -> command.run("")).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void isTheHumansAloneSinceItReplacesTheInstallTheArbiterRunsFrom() {
    assertThat(command.whyNotTheArbiter()).isPresent();
  }
}
