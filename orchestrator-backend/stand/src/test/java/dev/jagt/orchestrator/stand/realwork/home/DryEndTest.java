package dev.jagt.orchestrator.stand.realwork.home;

import static dev.jagt.orchestrator.stand.realwork.home.TestRealWorkCaseBuilder.realWorkCase;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.stand.realwork.RealWorkCase.Expectation;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class DryEndTest {

  @Test
  @Tag("scenario:stand-engines/a-dry-case-misses-its-end-line")
  void failsNamingTheCaseAndItsObservedStatusWhenTheDryLineIsMissed() {
    DryEnd end =
        new DryEnd(
            realWorkCase().withExpects(new Expectation("m", "", "e", "REVIEWED", "")).build());

    assertThat(end.failure(List.of("task abc-42: REVIEW_PENDING", "task abc-42 steps: none")))
        .contains(
            "Z1 missed its dry end line 'REVIEWED'; observed status: task abc-42: REVIEW_PENDING");
    assertThat(end.reported(List.of("task abc-42: REVIEW_PENDING"))).isEmpty();
  }

  @Test
  void passesWhenTheDryLineIsHeld() {
    DryEnd end =
        new DryEnd(
            realWorkCase()
                .withExpects(new Expectation("m", "", "e", "REVIEW_PENDING", ""))
                .build());

    assertThat(end.failure(List.of("task abc-42: REVIEW_PENDING"))).isEmpty();
  }

  @Test
  @Tag("scenario:stand-engines/an-expected-red-case-misses")
  void reportsAnExpectedRedMissWithItsTaskAndDoesNotFail() {
    DryEnd end =
        new DryEnd(
            realWorkCase()
                .withExpects(new Expectation("m", "", "e", "REVIEWED", "JAGT-999"))
                .build());
    List<String> observed = List.of("task abc-42: REVIEW_PENDING");

    assertThat(end.failure(observed)).isEmpty();
    assertThat(end.reported(observed))
        .contains(
            "expected-red Z1 missed its dry end line 'REVIEWED' (closed by JAGT-999);"
                + " observed status: task abc-42: REVIEW_PENDING");
  }

  @Test
  @Tag("scenario:stand-engines/an-expected-red-case-passes")
  void failsAnExpectedRedCaseThatPassesNamingTheMarkToRemove() {
    DryEnd end =
        new DryEnd(
            realWorkCase()
                .withExpects(new Expectation("m", "", "e", "REVIEW_PENDING", "JAGT-999"))
                .build());
    List<String> observed = List.of("task abc-42: REVIEW_PENDING");

    assertThat(end.failure(observed))
        .contains("Z1 is marked expected-red for JAGT-999 and passes: remove the mark");
    assertThat(end.reported(observed)).isEmpty();
  }

  @Test
  void failsCaseNamingNoDryLineAndObservesNoStatusAsNone() {
    DryEnd end = new DryEnd(realWorkCase().build());

    assertThat(end.failure(List.of("no task on the board"))).contains("Z1 names no dry end line");
    DryEnd named =
        new DryEnd(
            realWorkCase().withExpects(new Expectation("m", "", "e", "REVIEWED", "")).build());
    assertThat(named.failure(List.of("no task on the board")))
        .contains("Z1 missed its dry end line 'REVIEWED'; observed status: none");
  }
}
