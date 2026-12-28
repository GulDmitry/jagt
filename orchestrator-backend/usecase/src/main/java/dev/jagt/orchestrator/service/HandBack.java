package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.StandInStatuses;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.protocol.Violation;
import dev.jagt.orchestrator.protocol.plan.PlanCriteria;
import dev.jagt.orchestrator.protocol.plan.PlanParts;
import dev.jagt.orchestrator.protocol.plan.PlanProbes;
import dev.jagt.orchestrator.protocol.plan.PlanRepositories;
import dev.jagt.orchestrator.service.plan.StackOrder;
import dev.jagt.orchestrator.service.review.Rounds;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.service.worktree.change.HeldWork;
import dev.jagt.orchestrator.service.worktree.change.WorktreeChanges;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.task.plan.Probe;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * What the worktree says about a round being handed back, which is what a report cannot be believed
 * about.
 */
@Service
@RequiredArgsConstructor
public class HandBack {

  private final WorktreeChanges worktreeChanges;
  private final Rounds rounds;
  private final ConfigService configService;
  private final StackOrder stackOrder;

  public boolean anyUncommitted(TaskState task) {
    return new HeldWork(worktreeChanges).uncommitted(task);
  }

  public boolean nothingToShip(TaskState task) {
    return new HeldWork(worktreeChanges).nothingToShip(task);
  }

  public String pushedTips(TaskState task) {
    return worktreeChanges.pushedTips(task);
  }

  public RoundState round(TaskState task) {
    return rounds.of(task);
  }

  /** Whether this hand-back still owes jagt a verification run, which holds it at VERIFYING. */
  public boolean verificationOwed(TaskState task) {
    return VerificationOwed.owed(task, configService.load().projects());
  }

  public PlanProbes.Read planProbes(TaskState task) {
    Path plan = Path.of(task.placement().worktreePath()).resolve(Artifact.PLAN.fileName());
    List<String> projects = task.placement().projects();
    if (!Files.isRegularFile(plan)) {
      return planRead("", projects);
    }
    return FileIo.read(plan)
        .map(text -> planRead(text, projects))
        .orElseGet(() ->
            new PlanProbes.Read(
                List.of(),
                List.of(
                    new Violation(
                        Artifact.PLAN.fileName(),
                        "jagt could not read it; check its permissions"))));
  }

  /** The parts the plan declares now; one the task already holds keeps its progress. */
  public List<PartRun> planParts(TaskState task) {
    Path plan = Path.of(task.placement().worktreePath()).resolve(Artifact.PLAN.fileName());
    String text = Files.isRegularFile(plan) ? FileIo.read(plan).orElse("") : "";
    return PlanParts.partsIn(text).stream()
        .map(part ->
            task.gate().parts().stream()
                .filter(held -> held.id().equals(part.id()) && held.repo().equals(part.repo()))
                .findFirst()
                .orElseGet(
                    () -> PartRun.declared(part.id(), part.repo(), part.slice(), part.after())))
        .toList();
  }

  private PlanProbes.Read planRead(String plan, List<String> projects) {
    PlanProbes.Read probes = PlanProbes.of(plan);
    List<String> taskRepos = projects.isEmpty() ? PlanRepositories.changedIn(plan) : projects;
    List<Violation> violations =
        Stream.of(
                probes.violations(),
                stackOrder.violationsIn(probes.probes()),
                PlanCriteria.violationsIn(plan),
                PlanRepositories.violationsIn(plan, projects),
                PlanParts.violationsIn(plan, taskRepos),
                foreignRepos(probes.probes(), taskRepos))
            .flatMap(List::stream)
            .toList();
    return new PlanProbes.Read(probes.probes(), violations);
  }

  private static List<Violation> foreignRepos(List<Probe> probes, List<String> projects) {
    return probes.stream()
        .filter(probe -> probe.repo() != null && !projects.contains(probe.repo()))
        .map(probe ->
            new Violation(
                "plan.md probes",
                "`"
                    + probe
                    + "` names a repository the task lacks; its repositories: "
                    + String.join(", ", projects)))
        .toList();
  }

  public Reader reader(TaskStatus status) {
    Arbiter.Profile profile = configService.load().arbiter().profile();
    if (profile.headedFor(status)) {
      return Reader.ARBITER;
    }
    return profile.running() && StandInStatuses.headedForTheArbiter(status)
        ? Reader.HUMAN
        : Reader.NONE;
  }

  /** Who reads a round handed back at a status: the arbiter, the human keeping review, or none. */
  public enum Reader {
    ARBITER("the arbiter"),
    HUMAN("the human (roles." + Arbiter.ID + ".mine keeps review)"),
    NONE("");

    private final String named;

    Reader(String named) {
      this.named = named;
    }

    public String named() {
      return named;
    }
  }
}
