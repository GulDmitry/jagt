package dev.jagt.orchestrator.stand.realwork.home;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.stand.ServerHome;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class TrackStarterAutoReviewTest {

  private static final Path SHIPPED = Path.of(System.getProperty("stand.repo", "../.."));
  private static final ServerHome.Place PLACE =
      new ServerHome.Place(Path.of("/outside"), Path.of("/home/run"), 8290, false);

  @Test
  @Tag("scenario:stand-engines/a-dry-gitlab-case-turns-auto-review-on-in-its-starter")
  void dryDesktopGitlabRunTurnsAutoReviewOn() throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.desktop.yml.dist"));

    String yml =
        new TrackStarter(RunTrack.DESKTOP, List.of(ExampleProject.SHELF_API), Host.GITLAB, true)
            .jagtYml(dist, PLACE);

    assertThat(yml).contains("autoReview:\n    enabled: true");
  }

  @Test
  void dryDesktopCommandRunKeepsAutoReviewOff() throws Exception {
    String dist = Files.readString(SHIPPED.resolve("jagt.desktop.yml.dist"));

    String yml =
        new TrackStarter(RunTrack.DESKTOP, List.of(ExampleProject.SHELF_API), Host.COMMAND, true)
            .jagtYml(dist, PLACE);

    assertThat(yml).contains("autoReview:\n    enabled: false");
  }
}
