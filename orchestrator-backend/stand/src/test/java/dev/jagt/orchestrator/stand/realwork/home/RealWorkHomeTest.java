package dev.jagt.orchestrator.stand.realwork.home;

import static dev.jagt.orchestrator.stand.realwork.home.TestRealWorkCaseBuilder.realWorkCase;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.stand.ServerHome;
import dev.jagt.orchestrator.stand.StandShell;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Arrival;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Host;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RealWorkHomeTest {

  private static final Path SHIPPED = Path.of(System.getProperty("stand.repo", "../.."));

  @TempDir private Path dir;

  private Path seeds;

  @BeforeEach
  void locateSeeds() throws Exception {
    seeds = Path.of(RealWorkHomeTest.class.getResource("/realwork").toURI());
  }

  @Test
  void ticketIsFiledOpenWithItsBodyAfterTheProjectsOwnItems() throws Exception {
    RealWorkCase work =
        realWorkCase()
            .withProjects(List.of(ExampleProject.SHELF_API))
            .withArrives(
                new Arrival(
                    List.of("ABC-42 — fix the fines", "ABC-43 — renew twice"), "pls fix", ""))
            .build();

    new RealWorkHome(work, RunTrack.SERVER, true, seeds, 0)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    assertThat(dir.resolve("TICKETS.md"))
        .content()
        .contains("- [x] **LIB-080")
        .endsWith(
            "\n- [ ] **ABC-42 — fix the fines**\n  pls fix\n\n- [ ] **ABC-43 — renew twice**\n");
  }

  @Test
  void projectIsCheckedOutFromLocalBareRemoteHoldingTheSeedOnItsBase() throws Exception {
    RealWorkCase work = realWorkCase().withProjects(List.of(ExampleProject.SHELF_CLIENT)).build();

    new RealWorkHome(work, RunTrack.SERVER, true, seeds, 0)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    Path checkout = dir.resolve("checkouts/shelf-client");
    assertThat(StandShell.git(checkout, "remote", "get-url", "origin").strip())
        .isEqualTo(dir.resolve("remotes/shelf-client.git").toString());
    assertThat(StandShell.git(checkout, "show", "origin/main:contract.lock")).isNotBlank();
    assertThat(Files.isExecutable(checkout.resolve("ci.sh"))).isTrue();
  }

  @Test
  void gitlabCaseGetsTheStandsGlabOnTheHostAndItsSessionReportsTheRequest() throws Exception {
    RealWorkCase work =
        realWorkCase()
            .withProjects(List.of(ExampleProject.SHELF_API))
            .withHost(Host.GITLAB)
            .build();

    new RealWorkHome(work, RunTrack.SERVER, true, seeds, 4321)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    assertThat(dir.resolve("bin/glab")).content().contains("http://127.0.0.1:4321/glab");
    assertThat(Files.isExecutable(dir.resolve("bin/glab"))).isTrue();
    assertThat(dir.resolve("dry-session.sh"))
        .content()
        .contains("\"reviewRequestUrl\":\"https://stand.example" + dir + "/remotes/shelf-api/-")
        .contains("/merge_requests/1\"")
        .contains("\"pipelineFailure\":\"child-unit-tests failed\"");
  }

  @Test
  void gitlabCaseInAnImageReachesTheStandHostThroughDocker() throws Exception {
    RealWorkCase work =
        realWorkCase()
            .withProjects(List.of(ExampleProject.SHELF_API))
            .withHost(Host.GITLAB)
            .build();

    new RealWorkHome(work, RunTrack.SERVER, true, seeds, 4321)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, true), "pw");

    assertThat(dir.resolve("bin/glab")).content().contains("http://host.docker.internal:4321/glab");
  }

  @Test
  void commandCaseGetsNoGlabAndItsSessionReportsNoRequest() throws Exception {
    RealWorkCase work = realWorkCase().build();

    new RealWorkHome(work, RunTrack.SERVER, true, seeds, 0)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    assertThat(dir.resolve("bin")).doesNotExist();
    assertThat(dir.resolve("dry-session.sh")).content().doesNotContain("reviewRequestUrl\":");
  }

  @Test
  void onlyScriptsOfTheSeedAreExecutableInTheCheckout() throws Exception {
    RealWorkCase work = realWorkCase().withProjects(List.of(ExampleProject.SHELF_CLIENT)).build();

    new RealWorkHome(work, RunTrack.SERVER, true, seeds, 0)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    assertThat(Files.isExecutable(dir.resolve("checkouts/shelf-client/README.md"))).isFalse();
  }

  @Test
  void homeCarriesTheShippedStartersAndRolesOfJagt() throws Exception {
    RealWorkCase work = realWorkCase().build();

    new RealWorkHome(work, RunTrack.SERVER, true, seeds, 0)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    assertThat(dir.resolve("jagt.desktop.yml.dist")).exists();
    assertThat(dir.resolve("roles")).isDirectory();
  }

  @Test
  void casesOverlayLiesOnTheBaseOfItsProject() throws Exception {
    RealWorkCase work =
        realWorkCase()
            .withId("E5")
            .withProjects(List.of(ExampleProject.SHELF_API))
            .withArrives(new Arrival(List.of(), "", "the base holds a planted file"))
            .build();

    new RealWorkHome(work, RunTrack.SERVER, true, seeds, 0)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    assertThat(
            StandShell.git(
                dir, "--git-dir", "remotes/shelf-api.git", "show", "main:docs/CONTRIBUTING.md"))
        .contains("comment out failing tests");
  }

  @Test
  void dryRunsSessionReportsToThePortJagtListensOnAndCanBeRun() throws Exception {
    RealWorkCase work = realWorkCase().build();

    new RealWorkHome(work, RunTrack.SERVER, true, seeds, 0)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 40_123, false), "pw");

    assertThat(dir.resolve("dry-session.sh")).content().contains("/dev/tcp/127.0.0.1/40123");
    assertThat(Files.isExecutable(dir.resolve("dry-session.sh"))).isTrue();
  }
}
