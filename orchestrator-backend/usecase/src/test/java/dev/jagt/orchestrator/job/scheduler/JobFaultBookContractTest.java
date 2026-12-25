package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.PortFailure;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

abstract class JobFaultBookContractTest {

  abstract JobFaults faults();

  abstract Optional<String> causeOfRun(Runnable run);

  @Test
  void faultHandledDuringTheRunIsItsCause() {
    Optional<String> cause = causeOfRun(() -> faults().faulted("disk full"));

    assertThat(cause).contains("disk full");
  }

  @Test
  void firstFaultOfTheRunStays() {
    Optional<String> cause =
        causeOfRun(() -> {
          faults().faulted("disk full");
          faults().faulted("timeout");
        });

    assertThat(cause).contains("disk full");
  }

  @Test
  void runWithNoFaultHasNoCause() {
    assertThat(causeOfRun(() -> {})).isEmpty();
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void isolatedItemsFailureIsTheRunsCauseAndTheNextItemStillRuns() {
    List<String> ran = new ArrayList<>();

    Optional<String> cause =
        causeOfRun(() -> {
          faults()
              .isolated(
                  "ABC-42",
                  "skipped",
                  () -> {
                    throw new PortFailure("host down");
                  });
          faults().isolated("ABC-43", "skipped", () -> ran.add("ABC-43"));
        });

    assertThat(cause).contains("host down");
    assertThat(ran).containsExactly("ABC-43");
  }

  @Test
  void carriedWorkBooksItsFaultAgainstTheRun() {
    Optional<String> cause = causeOfRun(() -> faults().carry(() -> faults().faulted("late")).run());

    assertThat(cause).contains("late");
  }
}
