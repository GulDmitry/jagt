package dev.jagt.orchestrator.job.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class JobFailuresSummaryTest {

  private final JobFailures failures =
      new JobFailures(LoggerFactory.getLogger(JobFailuresSummaryTest.class));
  private final JobFaultBook book = new JobFaultBook();

  @Test
  void keepsTheLastSummaryWhileTheNextRunHasNotSaidAnything() {
    JobFaultBook.Booking first = new JobFaultBook.Booking();
    failures.booked(first);
    book.during(first, () -> book.reported("3 stale"));

    failures.booked(new JobFaultBook.Booking());

    assertThat(failures.summary()).isEqualTo("3 stale");
  }

  @Test
  void showsTheSummaryOfTheNewerRunOnceItSaidOne() {
    JobFaultBook.Booking first = new JobFaultBook.Booking();
    failures.booked(first);
    book.during(first, () -> book.reported("3 stale"));
    JobFaultBook.Booking second = new JobFaultBook.Booking();
    failures.booked(second);

    book.during(second, () -> book.reported("1 stale"));

    assertThat(failures.summary()).isEqualTo("1 stale");
  }

  @Test
  void showsNoSummaryOfJobThatNeverReportedOne() {
    failures.booked(new JobFaultBook.Booking());

    assertThat(failures.summary()).isNull();
  }

  @Test
  void ignoresSummaryReportedOnThreadNoJobRunsOn() {
    book.reported("3 stale");

    assertThat(failures.summary()).isNull();
  }
}
