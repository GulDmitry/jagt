package dev.jagt.orchestrator.job.codereview;

import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.codereview.request.LedgerEntry;
import dev.jagt.orchestrator.job.codereview.request.RequestLedger;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.CodeReviewSettings.Settings;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.PreShipRead;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.ThreadAuthors;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.round.RoundRelay;
import dev.jagt.orchestrator.service.round.RoundSource;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs;
import dev.jagt.orchestrator.service.worktree.change.WorktreeDiffs.DiffRead;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * A task's diff against its base, read once per distinct change while the session has handed back,
 * a request or none, each finding relayed to the session as a review round. A clean read relays
 * nothing. What it learns goes to the task's ledger as entries; a failed read is paid once per
 * change.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PreShipReview {

  private static final String TREE_LABEL = "the task's change before its ship";

  private static final String AUTHOR = ThreadAuthors.REVIEWER + ": ";

  private final StateService stateService;
  private final WorktreeDiffs changes;
  private final PreShipPanel panel;
  private final PreShipCoverage coverage;
  private final RoundRelay relay;

  public JobOutcome run(String model, Settings settings) {
    List<JobOutcome> outcomes = new ArrayList<>();
    stateService
        .tasks()
        .forEach((taskId, task) -> outcomes.add(run(taskId, task, model, settings)));
    return JobOutcome.settled(outcomes);
  }

  private JobOutcome run(String taskId, TaskState task, String model, Settings settings) {
    if (!PreShipRead.due(task)) {
      return JobOutcome.ran();
    }
    String tree = changes.reviewKey(task);
    RequestLedger held = panel.held(taskId);
    if (held.read(tree) || held.failed(tree)) {
      return JobOutcome.ran();
    }
    Optional<String> distrusted = panel.distrust(taskId);
    if (distrusted.isPresent()) {
      log.atDebug()
          .setMessage("pre-ship review held")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", OneLine.clipped(distrusted.get()))
          .addKeyValue("effect", "the tree is read once its git is trusted")
          .log();
      return JobOutcome.ran();
    }
    DiffRead read = changes.diffRead(task);
    if (!read.failure().isBlank()) {
      log.atWarn()
          .setMessage("pre-ship diff unreadable")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", read.failure())
          .addKeyValue("effect", "no review is launched; the tree is read again on the next tick")
          .log();
      return JobOutcome.ran();
    }
    String diff = read.text();
    List<LedgerEntry> entries =
        diff.isBlank()
            ? List.of(new LedgerEntry.Read(tree, LedgerEntry.Read.Coverage.SKIPPED))
            : read(taskId, tree, diff, task, model, settings);
    panel.record(taskId, task, entries);
    return failed(entries);
  }

  private static JobOutcome failed(List<LedgerEntry> entries) {
    return entries.stream()
        .filter(LedgerEntry.Failed.class::isInstance)
        .map(LedgerEntry.Failed.class::cast)
        .findFirst()
        .map(entry -> JobOutcome.faulted(entry.cause()))
        .orElseGet(JobOutcome::ran);
  }

  private List<LedgerEntry> read(
      String taskId, String tree, String diff, TaskState task, String model, Settings settings) {
    Judgement judged = panel.review(taskId, task, tree, diff, model, settings);
    if (!judged.failure().isBlank()) {
      log.atWarn()
          .setMessage("pre-ship review failed")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", judged.failure())
          .addKeyValue("effect", "the tree is read again when it changes")
          .log();
      return List.of(new LedgerEntry.Failed(tree, judged.failure()));
    }
    List<Finding> findings =
        judged.findings().stream().filter(finding -> !finding.is(Finding.Severity.NOISE)).toList();
    log.atInfo()
        .setMessage("pre-ship review read")
        .addKeyValue("task", taskId)
        .addKeyValue("key", tree)
        .addKeyValue("value", findings.size())
        .log();
    if (findings.isEmpty() || relayed(taskId, tree, findings)) {
      if (!findings.isEmpty()) {
        log.atInfo()
            .setMessage("pre-ship review relayed")
            .addKeyValue("task", taskId)
            .addKeyValue("value", findings.size())
            .log();
        coverage.raise(taskId, findings);
      }
      return List.of(new LedgerEntry.Read(tree, LedgerEntry.Read.Coverage.REVIEWED));
    }
    return List.of();
  }

  private boolean relayed(String taskId, String tree, List<Finding> findings) {
    ReviewFacts round =
        new ReviewFacts(
            new ReviewFacts.Request(true, false, false, false, 0),
            new ReviewFacts.Pipeline("", "", ""),
            new ReviewFacts.Discussion(
                findings.stream().map(finding -> AUTHOR + CodeReviewRound.text(finding)).toList(),
                List.of(),
                findings.stream().map(PreShipCoverage::key).toList(),
                0));
    SweepResult.Kind kind =
        relay
            .relay(taskId, RoundSource.TREE, TREE_LABEL, round, RoundIds.forTree(tree), "none")
            .kind();
    return kind == SweepResult.Kind.RELAYED || kind == SweepResult.Kind.UNCHANGED;
  }
}
