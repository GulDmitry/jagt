package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.assistant.RoundReviewer;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterRight;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Each role the brief names reads the round on its own, and what they said is stored as the round's
 * verdict.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PanelReview {

  static final String HUMAN_UNREAD = "what the human typed to the session could not be read";

  private final ChargedReviews reviews;
  private final MasterBriefs briefs;
  private final RoundSources sources;
  private final MasterReview stored;
  private final RoleYields yields;

  private static MasterVerdictFile.Skipped skipped(PanelRole role, boolean yielded) {
    return new MasterVerdictFile.Skipped(
        role.name(),
        yielded
            ? "the " + role.unless() + " role reads it"
            : "no changed path matches " + String.join(", ", role.applies()));
  }

  private static String roundFor(
      String shared,
      String scope,
      String taskId,
      TaskState task,
      QuotedRound read,
      PanelRole role) {
    QuotedRound own = RoleDiffs.scoped(read, role);
    return shared
        + "\n\n"
        + scope
        + MasterPrompts.quote(taskId, task, own)
        + (own.equals(read) ? "" : RoleDiffs.SCOPED);
  }

  /**
   * Writes the round's review file; unwritten where the brief could not be read, and nothing was
   * asked.
   */
  public Writing review(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    Optional<String> masters = briefs.master(taskId, config);
    if (masters.isEmpty()) {
      return new Writing.Unwritten("the Master brief could not be read");
    }
    String inputs = sources.fingerprints().inputs(taskId, task).orElse("");
    if (sources.fingerprints().carried(taskId, task, inputs)) {
      return new Writing.Written();
    }
    Optional<String> diffRead = sources.quotes().ownDiff(task);
    log.atInfo()
        .setMessage("master review asked")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("trigger", sources.fingerprints().trigger(task, inputs))
        .addKeyValue("fingerprint", sources.fingerprints().fingerprint(task, inputs))
        .log();
    String brief = masters.get();
    List<PanelRole> named = RoleTable.roles(brief, briefs.author());
    Optional<List<String>> changed =
        named.stream().allMatch(role -> role.applies().isEmpty())
            ? Optional.empty()
            : sources.quotes().paths(task);
    List<PanelRole> applying =
        named.stream()
            .filter(role -> role.reads(changed) && !yields.yields(role.unless(), task))
            .toList();
    // A round no role reads would pass unread.
    List<PanelRole> roles = applying.isEmpty() ? named : applying;
    String shared =
        MasterPrompts.shared(
            brief, briefs.author(), config.may(MasterRight.ANSWER), sources.ticket().now());
    String scope = sources.scope().of(task);
    Map<String, String> heads = sources.quotes().heads(task);
    Optional<QuotedRound> read = sources.quotes().round(taskId, task);
    List<Judgement> judgements = new ArrayList<>();
    if (read.isEmpty()) {
      roles.forEach(_ -> judgements.add(Judgement.failed(HUMAN_UNREAD)));
    } else {
      // Rules and format after the quote was tried 2026-10-18: same verdicts, $2.05 against $2.02
      // on the master eval.
      List<RoundReviewer.Round> rounds =
          roles.stream()
              .map(role ->
                  new RoundReviewer.Round(
                      roundFor(shared, scope, taskId, task, read.get(), role),
                      MasterPrompts.prompt(role),
                      RoundSources.worktrees(task),
                      role.modelOr(config.modelOrInherited()),
                      RoundReviewer.Round.Reader.DECIDER,
                      AssistantCallKind.MASTER_REVIEW))
              .toList();
      try {
        judgements.addAll(RoleReads.ask(reviews, taskId, rounds));
      } catch (InterruptedException _) {
        Thread.currentThread().interrupt();
        return new Writing.Unwritten("the read was interrupted");
      }
    }
    List<RoleRead> reads = MasterVerdictFile.reads(roles, judgements);
    boolean allRead = judgements.stream().allMatch(judgement -> judgement.failure().isBlank());
    StoredReview review = StoredReview.of(task, allRead ? diffRead.orElse("") : "", inputs, reads);
    if (allRead) {
      sources.reviewed().reviewed(task, heads);
    }
    return stored.write(
        taskId,
        task,
        review,
        MasterVerdictFile.of(
            taskId,
            reads,
            named.stream()
                .filter(role -> !roles.contains(role))
                .map(role -> skipped(role, yields.yields(role.unless(), task)))
                .toList()));
  }
}
