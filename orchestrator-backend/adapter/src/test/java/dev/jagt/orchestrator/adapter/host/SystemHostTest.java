package dev.jagt.orchestrator.adapter.host;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SystemHostTest {

  @Test
  void seesShellOnPathAndNoSuchBinary() {
    SystemHost host = new SystemHost();

    assertThat(host.onPath("sh")).isTrue();
    assertThat(host.onPath("jagt-no-such-binary")).isFalse();
  }

  @Test
  void handsBackTheBareNameOfBinaryNothingHas() {
    assertThat(new SystemHost().resolve("jagt-no-such-binary")).isEqualTo("jagt-no-such-binary");
  }

  @Test
  void readsAnEnvironmentVariableTheProcessHasAndNotOneItLacks() {
    SystemHost host = new SystemHost();

    assertThat(host.env("PATH")).isPresent();
    assertThat(host.env("JAGT_NO_SUCH_VARIABLE")).isEmpty();
  }

  @Test
  void knowsTheUsersHomeAndTheOperatingSystem() {
    SystemHost host = new SystemHost();

    assertThat(host.home()).isAbsolute();
    assertThat(host.osName()).isNotBlank();
  }

  @Test
  void worksInTheDirectoryTheProcessWasStartedIn() {
    assertThat(new SystemHost().workingDir()).isEqualTo(Path.of(System.getProperty("user.dir")));
  }

  @Test
  void keepsTemporaryFilesWhereTheMachineKeepsThem() {
    assertThat(new SystemHost().temp()).isEqualTo(Path.of(System.getProperty("java.io.tmpdir")));
  }

  @Test
  void looksForApplicationsInTheSystemApplicationsDirectory() {
    assertThat(new SystemHost().applicationDirs()).contains(Path.of("/Applications"));
  }
}
