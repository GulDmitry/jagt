package dev.jagt.orchestrator.service.reach;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import java.util.List;
import org.junit.jupiter.api.Test;

abstract class ReachLedgerContractTest {

  abstract Reach reach();

  @Test
  void lossStandsUntilReadReachesItsDriverAndHost() {
    ReachLost lost = new ReachLost("glab", "a.example.invalid", List.of(), "signed out");
    reach().lost(lost);

    assertThat(reach().standing()).containsExactly(lost);

    reach().reached("glab", "a.example.invalid");

    assertThat(reach().standing()).isEmpty();
  }

  @Test
  void readOfAnotherHostLeavesTheLossStanding() {
    reach().lost(new ReachLost("glab", "a.example.invalid", List.of(), "signed out"));

    reach().reached("glab", "b.example.invalid");

    assertThat(reach().standing()).extracting(ReachLost::host).containsExactly("a.example.invalid");
  }

  @Test
  void lossOfOneProjectEndsOnlyWithThatProjectsRead() {
    reach()
        .marked(
            new ReachLost("registry", "npm.example.invalid", List.of(), "rejected")
                .withProject("alpha"));
    reach()
        .marked(
            new ReachLost("registry", "npm.example.invalid", List.of(), "rejected")
                .withProject("beta"));

    reach().reached("alpha", "registry", "npm.example.invalid");

    assertThat(reach().standing())
        .extracting(lost -> lost.scope().project())
        .containsExactly("beta");
  }

  @Test
  void lossLostTwiceStandsOnce() {
    ReachLost lost = new ReachLost("glab", "a.example.invalid", List.of(), "signed out");
    reach().lost(lost);
    reach().lost(lost);

    assertThat(reach().standing()).hasSize(1);
  }

  @Test
  void lossLeavesWhenItsOwnConditionNoLongerStands() {
    reach().marked(new ReachLost("notification", "team", List.of(), "tells nothing"), () -> false);

    assertThat(reach().standing()).isEmpty();
  }

  @Test
  void lossStandsWhileItsOwnConditionStands() {
    ReachLost lost = new ReachLost("notification", "team", List.of(), "tells nothing");
    reach().marked(lost, () -> true);

    assertThat(reach().standing()).containsExactly(lost);
  }

  @Test
  void standingListsLossesInKeyOrder() {
    reach().marked(new ReachLost("glab", "b.example.invalid", List.of(), "down"));
    reach().marked(new ReachLost("glab", "a.example.invalid", List.of(), "down"));

    assertThat(reach().standing())
        .extracting(ReachLost::host)
        .containsExactly("a.example.invalid", "b.example.invalid");
  }
}
