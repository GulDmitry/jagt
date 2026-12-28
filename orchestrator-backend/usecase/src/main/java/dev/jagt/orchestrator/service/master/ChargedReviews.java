package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.assistant.RoundReader;
import dev.jagt.orchestrator.service.gate.GateRefusals;
import dev.jagt.orchestrator.service.git.TrustedGitState;
import dev.jagt.orchestrator.service.reach.SessionReach;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * One Master read, its spend charged to the task it read for, made only while its git is trusted,
 * reaching what the session may write.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ChargedReviews {

  private final RoundReader rounds;
  private final UsageTracker usage;
  private final TrustedGitState trusted;
  private final SessionReach reach;
  private final GateRefusals refusals;

  /** Why git must not run for the task, parked on it; empty where it may. */
  public Optional<String> distrust(String taskId) {
    return trusted.distrust(taskId);
  }

  public Judgement review(String taskId, RoundReviewer.Round round) {
    Optional<String> distrusted = distrust(taskId);
    if (distrusted.isPresent()) {
      return Judgement.failed(distrusted.get());
    }
    var read = rounds.read(round.reaching(reach.beside()));
    usage.chargeTask(taskId, read.usage());
    refusals.readGate(taskId, read.refusals());
    log.atInfo()
        .setMessage("master call charged")
        .addKeyValue("task", taskId)
        .addKeyValue("kind", round.kind())
        .log();
    return read.facts().orElse(Judgement.failed("the review answered nothing"));
  }

  public boolean loadsMcpServer() {
    return rounds.loadsMcpServer();
  }
}
