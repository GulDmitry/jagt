package dev.jagt.orchestrator.adapter.herdr;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.testing.FakeHost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HerdrHomeTest {

  @Test
  @Tag("scenario:session-host/the-server-reads-the-config-jagt-ships")
  void startsTheServerOnTheShippedConfigInTheExpandedHomeOfTheConfiguredTilde() {
    HerdrHome home =
        new HerdrHome(FakeHost.machine(), new HerdrProperties("/bin/herdr", "~/.config/herdr"));

    assertThat(home.argv("jagt", "server"))
        .containsExactly(
            "env",
            "XDG_CONFIG_HOME=" + FakeHost.machine().home().resolve(".config"),
            "HERDR_CONFIG_PATH="
                + FakeHost.machine().home().resolve(".config/herdr/jagt-config.toml"),
            "/bin/herdr",
            "--session",
            "jagt",
            "server");
  }

  @Test
  @Tag("scenario:session-host/the-server-reads-the-config-jagt-ships")
  void pointsTheServerAtTheShippedConfigWhereNoHomeIsConfigured() {
    HerdrHome home = new HerdrHome(FakeHost.machine(), new HerdrProperties("/bin/herdr", ""));

    assertThat(home.argv("jagt", "server"))
        .containsExactly(
            "env",
            "HERDR_CONFIG_PATH="
                + FakeHost.machine().home().resolve(".config/herdr/jagt-config.toml"),
            "/bin/herdr",
            "--session",
            "jagt",
            "server");
  }

  @Test
  @Tag("scenario:session-host/the-server-reads-the-config-jagt-ships")
  void pointsTheViewerAtTheShippedConfigToo() {
    HerdrHome home = new HerdrHome(FakeHost.machine(), new HerdrProperties("/bin/herdr", ""));

    assertThat(home.attachCommand("jagt"))
        .containsExactly(
            "env",
            "HERDR_CONFIG_PATH="
                + FakeHost.machine().home().resolve(".config/herdr/jagt-config.toml"),
            "/bin/herdr",
            "session",
            "attach",
            "jagt");
  }

  @Test
  @Tag("scenario:session-host/the-server-reads-the-config-jagt-ships")
  void writesTheShippedSidebarRowsAndLeavesTheUsersOwnConfigUntouched(@TempDir Path folder)
      throws IOException {
    Path herdr = Files.createDirectories(folder.resolve("herdr"));
    Files.writeString(herdr.resolve("config.toml"), "theme = \"mine\"\n");
    HerdrHome home =
        new HerdrHome(FakeHost.machine(), new HerdrProperties("/bin/herdr", herdr.toString()));

    home.writeConfig();

    assertThat(herdr.resolve("jagt-config.toml"))
        .content()
        .contains("[ui.sidebar.agents]", "\"tab\"", "\"state_icon\"", "\"state_text\"")
        .contains("[ui.sidebar.spaces]");
    assertThat(herdr.resolve("config.toml")).hasContent("theme = \"mine\"\n");
  }

  @Test
  @Tag("scenario:session-host/the-shipped-config-names-the-tokens")
  void shippedAgentRowShowsTheStatusAndMoveTokens(@TempDir Path folder) throws IOException {
    Path herdr = Files.createDirectories(folder.resolve("herdr"));
    HerdrHome home =
        new HerdrHome(FakeHost.machine(), new HerdrProperties("/bin/herdr", herdr.toString()));

    home.writeConfig();

    assertThat(herdr.resolve("jagt-config.toml"))
        .content()
        .contains("[\"$jagt_status\", \"$jagt_move\"]");
  }
}
