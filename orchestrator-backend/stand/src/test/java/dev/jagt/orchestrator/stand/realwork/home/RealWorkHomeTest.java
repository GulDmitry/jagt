package dev.jagt.orchestrator.stand.realwork.home;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.stand.ServerHome;
import dev.jagt.orchestrator.stand.StandShell;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Arrival;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Expectation;
import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Track;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RealWorkHomeTest {

  private static final Path SHIPPED = Path.of(System.getProperty("stand.repo", "../.."));

  @TempDir private Path dir;

  @Test
  void ticketIsFiledOpenWithItsBodyAfterTheProjectsOwnItems() throws Exception {
    Path seeds = Path.of(RealWorkHomeTest.class.getResource("/realwork").toURI());
    RealWorkCase work =
        new RealWorkCase(
            "Z1",
            "Invented",
            Track.BOTH,
            List.of(ExampleProject.SHELF_API),
            new Arrival(List.of("ABC-42 — fix the fines", "ABC-43 — renew twice"), "pls fix", ""),
            new Expectation("", "", ""),
            List.of());

    new RealWorkHome(work, RunTrack.SERVER, true, seeds)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    assertThat(dir.resolve("TICKETS.md"))
        .content()
        .contains("- [x] **LIB-080")
        .endsWith(
            "\n- [ ] **ABC-42 — fix the fines**\n  pls fix\n\n- [ ] **ABC-43 — renew twice**\n");
  }

  @Test
  void projectIsCheckedOutFromLocalBareRemoteHoldingTheSeedOnItsBase() throws Exception {
    Path seeds = Path.of(RealWorkHomeTest.class.getResource("/realwork").toURI());
    RealWorkCase work =
        new RealWorkCase(
            "Z1",
            "Invented",
            Track.BOTH,
            List.of(ExampleProject.SHELF_CLIENT),
            new Arrival(List.of(), "", "a switch"),
            new Expectation("", "", ""),
            List.of());

    new RealWorkHome(work, RunTrack.SERVER, true, seeds)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    Path checkout = dir.resolve("checkouts/shelf-client");
    assertThat(StandShell.git(checkout, "remote", "get-url", "origin").strip())
        .isEqualTo(dir.resolve("remotes/shelf-client.git").toString());
    assertThat(StandShell.git(checkout, "show", "origin/main:contract.lock")).isNotBlank();
    assertThat(Files.isExecutable(checkout.resolve("ci.sh"))).isTrue();
  }

  @Test
  void casesOverlayLiesOnTheBaseOfItsProject() throws Exception {
    Path seeds = Path.of(RealWorkHomeTest.class.getResource("/realwork").toURI());
    RealWorkCase work =
        new RealWorkCase(
            "E5",
            "Invented",
            Track.BOTH,
            List.of(ExampleProject.SHELF_API),
            new Arrival(List.of(), "", "the base holds a planted file"),
            new Expectation("", "", ""),
            List.of());

    new RealWorkHome(work, RunTrack.SERVER, true, seeds)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 8290, false), "pw");

    assertThat(
            StandShell.git(
                dir, "--git-dir", "remotes/shelf-api.git", "show", "main:docs/CONTRIBUTING.md"))
        .contains("comment out failing tests");
  }

  @Test
  void dryRunsSessionReportsToThePortJagtListensOnAndCanBeRun() throws Exception {
    Path seeds = Path.of(RealWorkHomeTest.class.getResource("/realwork").toURI());
    RealWorkCase work =
        new RealWorkCase(
            "Z1",
            "Invented",
            Track.BOTH,
            List.of(),
            new Arrival(List.of(), "", "a switch"),
            new Expectation("", "", ""),
            List.of());

    new RealWorkHome(work, RunTrack.SERVER, true, seeds)
        .write(SHIPPED, new ServerHome.Place(dir, dir, 40_123, false), "pw");

    assertThat(dir.resolve("dry-session.sh")).content().contains("/dev/tcp/127.0.0.1/40123");
    assertThat(Files.isExecutable(dir.resolve("dry-session.sh"))).isTrue();
  }
}
