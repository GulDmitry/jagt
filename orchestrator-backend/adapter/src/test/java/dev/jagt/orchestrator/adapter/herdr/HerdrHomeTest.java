package dev.jagt.orchestrator.adapter.herdr;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.testing.FakeHost;
import org.junit.jupiter.api.Test;

class HerdrHomeTest {

  @Test
  void startsTheServerInTheExpandedHomeOfTheConfiguredTilde() {
    HerdrHome home =
        new HerdrHome(FakeHost.machine(), new HerdrProperties("/bin/herdr", "~/.config/herdr"));

    assertThat(home.argv("jagt", "server"))
        .containsExactly(
            "env",
            "XDG_CONFIG_HOME=" + FakeHost.machine().home().resolve(".config"),
            "/bin/herdr",
            "--session",
            "jagt",
            "server");
  }

  @Test
  void addsNoEnvironmentWhereNoHomeIsConfigured() {
    HerdrHome home = new HerdrHome(FakeHost.machine(), new HerdrProperties("/bin/herdr", ""));

    assertThat(home.argv("jagt", "server"))
        .containsExactly("/bin/herdr", "--session", "jagt", "server");
  }
}
