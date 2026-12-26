package dev.jagt.orchestrator.job.scheduler;

import dev.jagt.orchestrator.port.JobFaults;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.Causes;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Books each handled failure against the run it happened in, for {@link JobScheduler} to report.
 */
@Component
@Slf4j
public class JobFaultBook implements JobFaults {

  // A singleton bean: its one instance holds the one ThreadLocal.
  @SuppressWarnings("ThreadLocalUsage")
  private final ThreadLocal<Booking> running = new ThreadLocal<>();

  void during(Booking booking, Runnable work) {
    Booking previous = running.get();
    running.set(booking);
    try {
      work.run();
    } finally {
      if (previous == null) {
        running.remove();
      } else {
        running.set(previous);
      }
    }
  }

  private void book(String cause) {
    Booking booking = running.get();
    if (booking != null) {
      booking.book(cause);
    }
  }

  @Override
  public void isolated(String subject, String effect, Runnable work) {
    try {
      work.run();
    } catch (PortFailure failed) {
      String cause = Causes.of(failed);
      book(cause);
      log.atWarn()
          .setMessage("job item failed")
          .addKeyValue("ref", subject)
          .addKeyValue("cause", cause)
          .addKeyValue("effect", effect)
          .log();
    }
  }

  @Override
  public void reported(String summary) {
    Booking booking = running.get();
    if (booking != null) {
      booking.report(summary);
    }
  }

  @Override
  public Runnable carry(String subject, String effect, Runnable work) {
    Booking booking = running.get();
    Runnable isolated = () -> isolated(subject, effect, work);
    return booking == null ? isolated : () -> during(booking, isolated);
  }

  /** The first handled failure of one run, and what it said of itself. */
  static final class Booking {
    private @Nullable String cause;
    private @Nullable String summary;

    synchronized void book(String failure) {
      if (cause == null) {
        cause = failure;
      }
    }

    synchronized void report(String said) {
      summary = said;
    }

    synchronized @Nullable String summary() {
      return summary;
    }

    synchronized @Nullable String cause() {
      return cause;
    }
  }
}
