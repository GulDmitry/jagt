package dev.jagt.orchestrator.job.scheduler;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.ScheduledJob;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import dev.jagt.orchestrator.service.turn.TaskMovedOn;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** One run of a {@link ScheduledJob}: whether the board admits it, and its body with its books. */
@Component
@RequiredArgsConstructor
@Slf4j
public class JobExecution {

  private final BoardStop boardStop;
  private final JobFaultBook faults;
  private final StateService stateService;

  boolean admitted() {
    return !boardStop.stopped();
  }

  void run(ScheduledJob job, JobRun run) {
    try {
      JobFaultBook.Booking booking = new JobFaultBook.Booking();
      run.failures().booked(booking);
      AtomicReference<JobOutcome> outcome = new AtomicReference<>(JobOutcome.ran());
      faults.during(booking, () -> outcome.set(body(job)));
      settle(job, run, booking, outcome.get());
    } catch (WindowsUnreadable unreadable) {
      log.atDebug()
          .setMessage("job skipped")
          .addKeyValue("job", job.id())
          .addKeyValue("cause", Causes.of(unreadable))
          .addKeyValue("effect", "the next run asks again")
          .log();
    } catch (AssistantUnavailable open) {
      log.atDebug()
          .setMessage("job skipped")
          .addKeyValue("job", job.id())
          .addKeyValue("cause", open.lastCause())
          .addKeyValue("effect", "the next run asks again")
          .log();
    } catch (TaskMovedOn moved) {
      log.atInfo()
          .setMessage("job dropped")
          .addKeyValue("job", job.id())
          .addKeyValue("cause", Causes.of(moved))
          .addKeyValue("effect", "the task is gone or moved on, the next run reads it as it is")
          .log();
    } catch (Processes.Stopped _) {
      log.atInfo()
          .setMessage("job stopped with jagt")
          .addKeyValue("job", job.id())
          .addKeyValue("effect", "nothing written, the next start asks again")
          .log();
    }
  }

  private JobOutcome body(ScheduledJob job) {
    return job.runOn(stateService.tasks());
  }

  private void settle(
      ScheduledJob job, JobRun run, JobFaultBook.Booking booking, @Nullable JobOutcome outcome) {
    switch (outcome) {
      case null -> settle(job, run, booking, JobOutcome.faulted("the run returned no outcome"));
      case JobOutcome.Ran _ -> {
        ran(job);
        run.failures().recovered(job.id());
      }
      case JobOutcome.Faulted faulted -> {
        booking.book(faulted.cause());
        run.failures().faulted(job.id(), faulted.cause());
      }
      case JobOutcome.Gone gone -> {
        dropped(job, gone.what());
        run.failures().recovered(job.id());
      }
      case JobOutcome.Skipped skipped -> {
        skipped(job, skipped.why());
        run.failures().recovered(job.id());
      }
    }
  }

  private void ran(ScheduledJob job) {
    log.atDebug().setMessage("job ran").addKeyValue("job", job.id()).log();
  }

  private void skipped(ScheduledJob job, String cause) {
    log.atDebug()
        .setMessage("job skipped")
        .addKeyValue("job", job.id())
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "the next run asks again")
        .log();
  }

  private void dropped(ScheduledJob job, String cause) {
    log.atInfo()
        .setMessage("job dropped")
        .addKeyValue("job", job.id())
        .addKeyValue("cause", cause)
        .addKeyValue("effect", "the task is gone or moved on, the next run reads it as it is")
        .log();
  }
}
