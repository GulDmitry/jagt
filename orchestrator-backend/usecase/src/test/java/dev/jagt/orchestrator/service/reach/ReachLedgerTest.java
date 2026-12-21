package dev.jagt.orchestrator.service.reach;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.reach.ReachLost;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReachLedgerTest {

  private final ReachLedger reach = new ReachLedger();

  @Test
  void oneDriverOnOneHostLostTwiceStandsOnce() {
    reach.lost(
        new ReachLost(
            "glab", "git.example.invalid", List.of("glab", "auth", "login"), "signed out"));
    reach.lost(
        new ReachLost(
            "glab", "git.example.invalid", List.of("glab", "auth", "login"), "signed out"));

    assertThat(reach.standing()).hasSize(1);
  }

  @Test
  void twoHostsOfOneDriverStandApartAndEndApart() {
    reach.lost(new ReachLost("glab", "a.example.invalid", List.of(), "unreachable"));
    reach.lost(new ReachLost("glab", "b.example.invalid", List.of(), "unreachable"));

    reach.reached("glab", "a.example.invalid");

    assertThat(reach.standing()).extracting(ReachLost::host).containsExactly("b.example.invalid");
  }

  @Test
  void markedLossStandsUntilReadReachesIt() {
    ReachLost lost = new ReachLost("notification", "team", List.of(), "team tells nothing");

    reach.marked(lost);

    assertThat(reach.standing()).containsExactly(lost);
  }

  @Test
  void twoProjectsLosingOneDriverOnOneHostStandApartAndEndApart() {
    reach.lost(
        new ReachLost("registry", "npm.example.invalid", List.of(), "token rejected")
            .withProject("alpha"));
    reach.lost(
        new ReachLost("registry", "npm.example.invalid", List.of(), "token rejected")
            .withProject("beta"));

    reach.reached("alpha", "registry", "npm.example.invalid");

    assertThat(reach.standing()).extracting(lost -> lost.scope().project()).containsExactly("beta");
  }

  @Test
  void markedLossLeavesWhenItsOwnConditionNoLongerStands() {
    reach.marked(
        new ReachLost("notification", "team", List.of(), "team tells nothing"), () -> false);

    assertThat(reach.standing()).isEmpty();
  }

  @Test
  void markedLossStandsWhileItsOwnConditionStands() {
    ReachLost lost = new ReachLost("notification", "team", List.of(), "team tells nothing");
    reach.marked(lost, () -> true);

    assertThat(reach.standing()).containsExactly(lost);
  }
}
