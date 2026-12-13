package dev.jagt.orchestrator.job.scheduler;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.port.assistant.AssistantUnavailable;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.terminal.WindowsUnreadable;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** One run of a {@link BackgroundJob}: whether the board admits it, and its body with its books. */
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

  void run(BackgroundJob job, JobRun run) {
    try {
      JobFaultBook.Booking booking = new JobFaultBook.Booking();
      run.failures().booked(booking);
      faults.during(booking, () -> body(job));
      run.failures().recovered(job.id());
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
    } catch (Processes.Stopped _) {
      log.atInfo()
          .setMessage("job stopped with jagt")
          .addKeyValue("job", job.id())
          .addKeyValue("effect", "nothing written, the next start asks again")
          .log();
    }
  }

  private void body(BackgroundJob job) {
    if (job instanceof TaskJob taskJob) {
      taskJob.runOn(stateService.tasks());
    } else {
      job.run();
    }
  }
}
