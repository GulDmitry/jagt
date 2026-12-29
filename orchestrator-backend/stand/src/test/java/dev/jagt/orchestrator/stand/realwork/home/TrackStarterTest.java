package dev.jagt.orchestrator.stand.realwork.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.stand.ServerHome;
import dev.jagt.orchestrator.stand.StandFailure;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class TrackStarterTest {

  private static final Path SHIPPED = Path.of(System.getProperty("stand.repo", "../.."));
  private static final ServerHome.Place PLACE =
      new ServerHome.Place(Path.of("/outside"), Path.of("/home/run"), 8290, false);

  @Test
  void serverStarterClonesEachProjectFromItsLocalRemoteBehindItsOwnCommands() throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.server.yml.dist"));

    String yml =
        new TrackStarter(
                RunTrack.SERVER,
                List.of(ExampleProject.SHELF_API, ExampleProject.SHELF_CLIENT),
                Host.COMMAND,
                false)
            .jagtYml(dist, PLACE);

    assertThat(yml)
        .contains("    shelf-api:\n      url: /home/run/remotes/shelf-api.git\n")
        .contains("    shelf-client:\n      url: /home/run/remotes/shelf-client.git\n")
        .contains(
            "      codeHost: command\n      pipelineCommand: [\"./ci.sh\", \"state\", \"{sha}\"]")
        .containsOnlyOnce("setupCommand: [\"./scripts/reset-db.sh\"]")
        .doesNotContain("my-project");
  }

  @Test
  void serverStarterTakesOpenItemsFromTheHomesTrackerFile() throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.server.yml.dist"));

    String yml =
        new TrackStarter(RunTrack.SERVER, List.of(ExampleProject.SHELF_API), Host.COMMAND, false)
            .jagtYml(dist, PLACE);

    assertThat(yml)
        .contains("  tracker:\n    mode: take\n    workflow: file\n")
        .contains("    file: \"/home/run/TICKETS.md\"\n    startStatus: open\n")
        .contains("passwordHash: ${file:/home/run/password-hash}");
  }

  @Test
  void serverStarterKeepsTheLinuxPlatformWhenTheRunIsInAnImage() throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.server.yml.dist"));

    String yml =
        new TrackStarter(RunTrack.SERVER, List.of(ExampleProject.SHELF_API), Host.COMMAND, false)
            .jagtYml(
                dist, new ServerHome.Place(Path.of("/outside"), Path.of("/home/run"), 8290, true));

    assertThat(yml).contains("  platform: linux");
  }

  @Test
  void desktopStarterWorksEachProjectsCheckoutOnTmuxFromTheHomesTrackerFile() throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.desktop.yml.dist"));

    String yml =
        new TrackStarter(RunTrack.DESKTOP, List.of(ExampleProject.SHELF_API), Host.COMMAND, false)
            .jagtYml(dist, PLACE);

    assertThat(yml)
        .contains("    shelf-api:\n      path: /home/run/checkouts/shelf-api\n")
        .contains("  multiplexer: tmux\n")
        .contains("    mode: take\n    workflow: file\n")
        .contains("    file: \"/home/run/TICKETS.md\"\n")
        .contains("    startStatus: open\n")
        .contains("    mode: password\n    passwordHash: \"${file:/home/run/password-hash}\"\n");
  }

  @Test
  void liveRunKeepsTheStartersAgentAndRoles() throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.server.yml.dist"));

    String yml =
        new TrackStarter(RunTrack.SERVER, List.of(ExampleProject.SHELF_API), Host.COMMAND, false)
            .jagtYml(dist, PLACE);

    assertThat(yml)
        .contains("    master:\n      mode: act")
        .contains("    acceptance:\n      enabled: true")
        .doesNotContain("dry-session.sh");
  }

  @Test
  void dryServerRunPutsTheScriptedSessionForTheAgentAndTurnsEveryModelRoleOff() throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.server.yml.dist"));

    String yml =
        new TrackStarter(RunTrack.SERVER, List.of(ExampleProject.SHELF_API), Host.COMMAND, true)
            .jagtYml(dist, PLACE);

    assertThat(yml)
        .contains("  claude:\n    command: \"/home/run/dry-session.sh\"\n")
        .contains("    master:\n      mode: \"off\"")
        .contains("    acceptance:\n      enabled: false")
        .contains("    code-reviewer:\n      enabled: false");
  }

  @Test
  void dryDesktopRunPutsTheScriptedSessionForTheAgentAndTurnsEveryModelRoleOff() throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.desktop.yml.dist"));

    String yml =
        new TrackStarter(RunTrack.DESKTOP, List.of(ExampleProject.SHELF_API), Host.COMMAND, true)
            .jagtYml(dist, PLACE);

    assertThat(yml)
        .contains("    command: \"/home/run/dry-session.sh\"\n")
        .contains("    master:\n      mode: \"off\"\n      mine:")
        .containsOnlyOnce("    master:")
        .containsPattern("    code-reviewer:.*\\n      enabled: false")
        .contains("  startupChecks: false\n");
  }

  @Test
  void gitlabCaseReadsItsProjectThroughGlabOnTheStandsHostInsteadOfTheProjectsCommands()
      throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.server.yml.dist"));

    String yml =
        new TrackStarter(RunTrack.SERVER, List.of(ExampleProject.SHELF_API), Host.GITLAB, true)
            .jagtYml(dist, PLACE);

    assertThat(yml)
        .contains("      url: file:///home/run/remotes/shelf-api.git\n")
        .contains("      codeHost: gitlab\n      codeHostName: stand.example\n")
        .doesNotContain("pipelineCommand");
  }

  @Test
  void starterThatLostLineAnEditNeedsFailsNamingTheStarter() {
    TrackStarter starter = new TrackStarter(RunTrack.SERVER, List.of(), Host.COMMAND, false);

    assertThatThrownBy(() -> starter.jagtYml("orchestrator: {}\n", PLACE))
        .isInstanceOf(StandFailure.class)
        .hasMessageStartingWith("jagt.server.yml.dist no longer holds");
  }
}
