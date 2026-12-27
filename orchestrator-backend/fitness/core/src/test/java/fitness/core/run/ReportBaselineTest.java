package fitness.core.run;

import static org.assertj.core.api.Assertions.assertThat;

import fitness.core.Direction;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.TestFitnessFunctionBuilder;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReportBaselineTest {

  @Test
  @Tag("scenario:fitness/a-baselined-row-swaps-an-item-at-an-equal-count")
  void aSwappedItemAtTheSameCountFailsNamingTheIntroducedAndTheResolvedItem() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder()
            .threshold(Direction.MAX, 2)
            .selector("baseline", Set.of("a.One", "b.Two"))
            .build();
    Report report = new Report(function, Measurement.of(List.of("a.One", "c.Three")));

    String failure = report.failure().orElseThrow();

    assertThat(failure).contains("introduced", "c.Three", "resolved", "b.Two");
  }

  @Test
  void anItemOutsideTheBaselineFailsEvenWhenTheCountHasRoom() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder()
            .threshold(Direction.MAX, 5)
            .selector("baseline", Set.of("a.One"))
            .build();
    Report report = new Report(function, Measurement.of(List.of("a.One", "b.Two")));

    String failure = report.failure().orElseThrow();

    assertThat(failure).contains("introduced", "b.Two").doesNotContain("resolved");
  }

  @Test
  void aBaselineItemNoLongerFoundFailsAskingToDeleteItsLine() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder()
            .threshold(Direction.MAX, 2)
            .selector("baseline", Set.of("a.One", "b.Two"))
            .build();
    Report report = new Report(function, Measurement.of(List.of("a.One")));

    String failure = report.failure().orElseThrow();

    assertThat(failure).contains("resolved", "b.Two", "delete").doesNotContain("introduced");
  }

  @Test
  void aMeasurementEqualToItsBaselinePasses() {
    FitnessFunction function =
        new TestFitnessFunctionBuilder()
            .threshold(Direction.MAX, 2)
            .selector("baseline", Set.of("a.One", "b.Two"))
            .build();
    Report report = new Report(function, Measurement.of(List.of("b.Two", "a.One")));

    assertThat(report.failure()).isEmpty();
  }
}
