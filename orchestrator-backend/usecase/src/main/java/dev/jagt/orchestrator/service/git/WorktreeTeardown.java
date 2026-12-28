package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.service.OneLine;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Ends what a repository's own commands began in a worktree; a failure never stops a removal. */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorktreeTeardown {

  private final WorktreeCommand commands;

  void run(Teardown teardown, Path worktree) {
    if (teardown.command().isEmpty() || !Files.isDirectory(worktree)) {
      return;
    }
    WorktreeCommand.Outcome outcome =
        commands.run(worktree, teardown.limit(), teardown.command(), teardown.task());
    if (outcome.failure() != null) {
      log.atWarn()
          .setMessage("worktree teardown failed")
          .addKeyValue("project", teardown.project())
          .addKeyValue("task", teardown.task())
          .addKeyValue("cmd", String.join(" ", outcome.command()))
          .addKeyValue("cause", OneLine.clipped(outcome.failure()))
          .addKeyValue("effect", "removal goes on")
          .log();
    }
  }
}
