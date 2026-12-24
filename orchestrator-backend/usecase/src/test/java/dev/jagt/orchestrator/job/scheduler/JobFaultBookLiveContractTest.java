package dev.jagt.orchestrator.job.scheduler;

import dev.jagt.orchestrator.job.scheduler.JobFaultBook.Booking;
import dev.jagt.orchestrator.port.JobFaults;
import java.util.Optional;

class JobFaultBookLiveContractTest extends JobFaultBookContractTest {

  private final JobFaultBook book = new JobFaultBook();

  @Override
  JobFaults faults() {
    return book;
  }

  @Override
  Optional<String> causeOfRun(Runnable run) {
    Booking booking = new Booking();
    book.during(booking, run);
    return Optional.ofNullable(booking.cause());
  }
}
