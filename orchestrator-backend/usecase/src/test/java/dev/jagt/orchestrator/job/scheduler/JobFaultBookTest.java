package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.PortFailure;
import org.junit.jupiter.api.Test;

class JobFaultBookTest {

  private final JobFaultBook book = new JobFaultBook();

  @Test
  void booksNothingOnThreadNoJobRunsOn() {
    JobFaultBook.Booking booking = new JobFaultBook.Booking();

    book.isolated(
        "ABC-42",
        "skipped",
        () -> {
          throw new PortFailure("host down");
        });

    assertThat(booking.cause()).isNull();
  }

  @Test
  void booksTheFirstCauseOfTheRunAndKeepsIt() {
    JobFaultBook.Booking booking = new JobFaultBook.Booking();
    Runnable hostDown =
        () -> {
          throw new PortFailure("host down");
        };
    Runnable diskFull =
        () -> {
          throw new PortFailure("disk full");
        };

    book.during(
        booking,
        () -> {
          book.isolated("ABC-42", "skipped", hostDown);
          book.isolated("ABC-43", "skipped", diskFull);
        });

    assertThat(booking.cause()).isEqualTo("host down");
  }

  @Test
  void booksFailureAfterNestedWorkEndedAgainstTheRunItInterrupted() {
    JobFaultBook.Booking outer = new JobFaultBook.Booking();
    JobFaultBook.Booking inner = new JobFaultBook.Booking();

    book.during(
        outer,
        () -> {
          book.during(inner, () -> {});
          book.isolated(
              "ABC-42",
              "skipped",
              () -> {
                throw new PortFailure("host down");
              });
        });

    assertThat(outer.cause()).isEqualTo("host down");
    assertThat(inner.cause()).isNull();
  }

  @Test
  void booksNothingOnceTheRunEnded() {
    JobFaultBook.Booking booking = new JobFaultBook.Booking();
    book.during(booking, () -> {});

    book.isolated(
        "ABC-42",
        "skipped",
        () -> {
          throw new PortFailure("host down");
        });

    assertThat(booking.cause()).isNull();
  }

  @Test
  void booksCarriedWorkAgainstTheRunThatCarriedItEvenOnceTheRunEnded() {
    JobFaultBook.Booking booking = new JobFaultBook.Booking();
    Runnable[] carried = new Runnable[1];
    book.during(
        booking,
        () ->
            carried[0] =
                book.carry(
                    "sweep of ABC-42",
                    "the next tick asks again",
                    () -> {
                      throw new PortFailure("sweep failed");
                    }));

    carried[0].run();

    assertThat(booking.cause()).isEqualTo("sweep failed");
  }
}
