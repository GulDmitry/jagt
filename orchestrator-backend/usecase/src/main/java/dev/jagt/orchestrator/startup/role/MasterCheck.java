package dev.jagt.orchestrator.startup.role;

import dev.jagt.orchestrator.config.UsageLimitsProperties;
import dev.jagt.orchestrator.config.review.ArbiterConfig;
import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.master.MasterBriefs;
import dev.jagt.orchestrator.task.launch.TrackerMode;
import dev.jagt.orchestrator.task.master.MasterMode;
import dev.jagt.orchestrator.task.master.MasterRight;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * The Master runs as the human wrote it, mode and kept steps both. What it judges lives in a file
 * rather than in a session, so a mode that names no readable one would run a reviewer with no
 * standards.
 */
@Component
@RequiredArgsConstructor
public class MasterCheck implements StartupCheck {

  private static final String MODE = "orchestrator.roles.master.mode";
  private static final String MINE = "orchestrator.roles.master.mine";

  private final ConfigService configService;
  private final MasterBriefs briefs;
  private final AgentRuntime agentRuntime;
  private final UsageLimitsProperties usageLimits;

  @Override
  public List<Problem> problems() {
    ConfigFile config = configService.load();
    ArbiterConfig master = config.arbiter();
    List<Problem> problems = new ArrayList<>();
    boolean written = master.mode() != null && !master.mode().isBlank();
    refuseUnset(config, problems);
    if (written && MasterMode.of(master.mode()).isEmpty()) {
      problems.add(
          new Problem(
              MODE,
              "orchestrator.roles.master.mode: '"
                  + master.mode()
                  + "' is not one of "
                  + MasterMode.ids()));
    }
    if (!master.running()) {
      return List.copyOf(problems);
    }
    if (!master.modelOrInherited().isEmpty() && config.agent().modelsFor(agentRuntime).isEmpty()) {
      problems.add(
          new Problem(
              "orchestrator.roles.master.model",
              "orchestrator.roles.master.model: "
                  + agentRuntime.displayName()
                  + " cannot be told which model to run — leave it blank to"
                  + " inherit its own"));
    }
    if (master.usesTheRetiredName()) {
      problems.add(
          new Problem(
              "orchestrator.roles.master.withhold",
              "orchestrator.roles.master.withhold is now orchestrator.roles.master.mine — the same"
                  + " list, named from your side rather than the Master's. Rename the key."));
    }
    if (master.modeOrDefault() == MasterMode.ACT) {
      refuseHalfAutomatedLoop(config, master, problems);
      refuseUnnamedWaits(config, master, problems);
    }
    Path brief = briefs.file(master);
    if (!Files.isRegularFile(brief)) {
      problems.add(
          new Problem(
              "orchestrator.roles.master.brief",
              "orchestrator.roles.master.brief: no file at "
                  + brief
                  + " — copy roles/master/brief.md.dist to it and edit it until it reads like"
                  + " you"));
    }
    return List.copyOf(problems);
  }

  /**
   * Every hand-off to a human is a choice written down, so no such key has a default; a blank mode
   * is none, as YAML reads an unquoted {@code off}.
   */
  private static void refuseUnset(ConfigFile config, List<Problem> problems) {
    ArbiterConfig master = config.arbiter();
    if (blank(config.tracker().mode())) {
      problems.add(
          new Problem(
              "orchestrator.tracker.mode",
              "orchestrator.tracker.mode: unset or blank — write one of "
                  + TrackerMode.ids()
                  + ", \"off\" quoted"));
    }
    if (blank(master.mode())) {
      problems.add(
          new Problem(
              MODE,
              "orchestrator.roles.master.mode: unset or blank — write one of "
                  + MasterMode.ids()
                  + ", \"off\" quoted"));
    }
    if (master.mine() == null) {
      problems.add(
          new Problem(
              MINE,
              "orchestrator.roles.master.mine: unset — list the steps you keep from "
                  + MasterRight.ids()
                  + ", [] for none"));
    }
  }

  /** In act, a step only a human can take waits on one only where mine names its right. */
  private static boolean blank(@Nullable String mode) {
    return mode == null || mode.isBlank();
  }

  private void refuseUnnamedWaits(ConfigFile config, ArbiterConfig master, List<Problem> problems) {
    if (config.deploy().requireApprovalOrDefault() && master.may(MasterRight.APPROVE)) {
      problems.add(
          new Problem(
              "orchestrator.deploy.requireApproval",
              "orchestrator.deploy.requireApproval: true waits on a human's approval the"
                  + " Master cannot give — keep `approve` in orchestrator.roles.master.mine, or"
                  + " set it false"));
    }
    if (usageLimits.enabled() && !usageLimits.wakes() && master.may(MasterRight.LIFT)) {
      problems.add(
          new Problem(
              "orchestrator.usage-limits.wake-on-reset",
              "orchestrator.usage-limits.wake-on-reset: false leaves a usage-limit stop for a"
                  + " human's lift — keep `lift` in orchestrator.roles.master.mine, or set it"
                  + " true"));
    }
  }

  /**
   * A reviewer standing where a human stands cannot leave a step only a human can take: either it
   * finishes a round or it is judging, and a configuration saying both at once is refused rather
   * than half-run.
   */
  private static void refuseHalfAutomatedLoop(
      ConfigFile config, ArbiterConfig master, List<Problem> problems) {
    if (master.may(MasterRight.REPLY) && !config.codeReview().postReviewRepliesOrDefault()) {
      problems.add(
          new Problem(
              MODE,
              "orchestrator.roles.master.mode: act with codeReview.postReviewReplies: false leaves"
                  + " every round waiting for you to post the drafted replies — turn posting on, or"
                  + " keep `reply` in orchestrator.roles.master.mine"));
    }
    if (master.may(MasterRight.DEPLOY) != master.may(MasterRight.REVERT)) {
      problems.add(
          new Problem(
              MINE,
              "orchestrator.roles.master.mine: deploy and revert write the same shared"
                  + " branch, so they are one step with one owner — keep both or neither"));
    }
    if (MasterRight.ids().stream()
        .noneMatch(right -> master.may(MasterRight.of(right).orElseThrow()))) {
      problems.add(
          new Problem(
              MINE,
              "orchestrator.roles.master.mine: keeping every step in act is `judge` written"
                  + " long — set orchestrator.roles.master.mode to "
                  + MasterMode.JUDGE.id()));
    }
  }
}
