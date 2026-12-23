package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.job.checker.rows.FlowRows;
import dev.jagt.orchestrator.port.worktree.FlowRunner;
import dev.jagt.orchestrator.port.worktree.FlowRunner.FlowResult;
import dev.jagt.orchestrator.service.role.RoleSettings;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Runs the scripted flows an acceptance read asked for and folds each result into its verdict. */
@Slf4j
@RequiredArgsConstructor
public class CheckerFlows {

  private final FlowRunner runner;
  private final RoleDefinition role;
  private final RoleSettings settings;

  public AcceptanceVerdict run(
      AcceptanceVerdict verdict, Path worktree, AcceptanceVerdict.Flows ask) {
    if (ask.ids().isEmpty()) {
      return verdict;
    }
    List<FlowResult> results =
        settings.load().allows(ask.environment())
            ? runner.run(role.id(), worktree, ask.ids(), ask.environment())
            : ask.ids().stream()
                .map(flow ->
                    FlowResult.defaults()
                        .withFlow(flow)
                        .withReason(
                            ask.environment() + " is not an environment of " + settings.file()))
                .toList();
    AcceptanceVerdict merged = FlowRows.merge(verdict, ask, results);
    write(worktree.resolve(role.id() + "-report.md"), merged);
    return merged;
  }

  private void write(Path file, AcceptanceVerdict verdict) {
    try {
      AtomicFiles.write(file, verdict.report(role.id()));
    } catch (IOException unwritten) {
      log.atWarn()
          .setMessage("acceptance report not written")
          .addKeyValue("file", file)
          .addKeyValue("cause", unwritten.toString())
          .log();
    }
  }
}
