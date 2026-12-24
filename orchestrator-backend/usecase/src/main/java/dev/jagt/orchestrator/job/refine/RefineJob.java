package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.refine.RefineSettings.Settings;
import dev.jagt.orchestrator.job.refine.proposal.ClassLedgerFailed;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Reads what the records say since its last run, and names the classes that recur. */
@Service
@RequiredArgsConstructor
@Slf4j
public class RefineJob implements BackgroundJob {

  private final RefineSettings settings;
  private final RefineRun run;
  private final RefineProposals proposals;
  private final RequestSettling settling;
  private final RequestProposer proposer;

  @Override
  public String id() {
    return "refine";
  }

  @Override
  public String describe() {
    return "collect what the records say since the last run, and name the classes that recur";
  }

  @Override
  public Duration every() {
    return Duration.ofHours(1);
  }

  @Override
  public void run() {
    Settings read = settings.load();
    if (!read.enabled()) {
      return;
    }
    try {
      boolean due = run.due(read);
      int collected = run.collect(read, proposals::record).size();
      log.atInfo().setMessage("refine collected").addKeyValue("value", collected).log();
      int settled = settling.settle(read);
      log.atInfo().setMessage("refine requests settled").addKeyValue("value", settled).log();
      int opened = due ? proposer.propose(read, proposals.due(read)) : 0;
      log.atInfo().setMessage("refine requests opened").addKeyValue("value", opened).log();
      int removed = due ? proposer.removeFixes(read, proposals.removals(read)) : 0;
      log.atInfo().setMessage("refine removals opened").addKeyValue("value", removed).log();
    } catch (ClassLedgerFailed failed) {
      log.atWarn()
          .setMessage("refine ledger unusable")
          .addKeyValue("cause", failed.toString())
          .addKeyValue("effect", "the cursors stay and the run is made again next tick")
          .log();
    }
  }
}
