package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.JobFaults;
import java.util.Optional;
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
  void carriedWorkBooksItsFaultAgainstTheRun() {
    Optional<String> cause = causeOfRun(() -> faults().carry(() -> faults().faulted("late")).run());

    assertThat(cause).contains("late");
  }
}
