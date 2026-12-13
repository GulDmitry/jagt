package dev.jagt.orchestrator.command.host;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.service.stop.board.BoardStop;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RunCommand implements GlobalCommand {

  private final JobScheduler jobs;
  private final BoardStop boardStop;

  @Override
  public String id() {
    return "run";
  }

  @Override
  public int rank() {
    return 190;
  }

  @Override
  public String hint() {
    return "run an unattended job now instead of at its next tick";
  }

  @Override
  public List<String> usage() {
    return List.of("run <job>");
  }

  @Override
  public String run(String tail) {
    String id = tail.strip();
    if (id.isEmpty()) {
      throw new IllegalArgumentException("usage: run <job> — `jobs` lists them");
    }
    if (boardStop.stopped()) {
      return "the board is stopped: " + id + " does not run until the stop is lifted";
    }
    jobs.runNow(id);
    return id + " runs within a second; `jobs` shows when it ran";
  }
}
