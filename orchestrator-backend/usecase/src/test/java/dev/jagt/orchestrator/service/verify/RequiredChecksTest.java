package dev.jagt.orchestrator.service.verify;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RequiredChecksTest {

  @Test
  void namesTheRequiredChecksTheOutputLacks() {
    List<String> lacking =
        RequiredChecks.withoutOutput(List.of("e2e", "lint", "unit"), "lint ok\nunit ok");

    assertThat(lacking).containsExactly("e2e");
  }

  @Test
  void namesNoCheckWhereTheOutputHoldsEveryOne() {
    List<String> lacking = RequiredChecks.withoutOutput(List.of("e2e", "lint"), "lint e2e");

    assertThat(lacking).isEmpty();
  }

  @Test
  void namesTheRequiredChecksTheTaskStillListsUnverified() {
    List<String> notRun =
        RequiredChecks.notRun(List.of("e2e", "lint"), List.of("e2e", "sonar", "perf"));

    assertThat(notRun).containsExactly("e2e");
  }

  @Test
  void namesNoCheckWhereNoRequiredOneIsUnverified() {
    List<String> notRun = RequiredChecks.notRun(List.of("lint"), List.of("e2e"));

    assertThat(notRun).isEmpty();
  }

  @Test
  void quotesEachCheckNameInBackticks() {
    String named = RequiredChecks.named(List.of("e2e", "lint"));

    assertThat(named).isEqualTo("`e2e`, `lint`");
  }
}
