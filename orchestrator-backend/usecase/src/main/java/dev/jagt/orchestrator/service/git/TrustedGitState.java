package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.port.GitDistrust;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.GitTrust;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.io.UncheckedIOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** The git state a human trusted for a task, held against what git would obey now. */
@Service
@RequiredArgsConstructor
@Slf4j
public class TrustedGitState implements GitDistrust {

  private static final int NAMED = 3;
  private static final int MAX_CHARS = 20_000;

  private final StateService stateService;
  private final RepositoryReads git;

  /**
   * Trusts what git obeys now; throws where it cannot be read. True where the task was parked on a
   * change and its session waits on a question.
   */
  public boolean trust(String taskId) {
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
    Map<String, String> now = read(task);
    stateService.reduce(
        taskId, (reducer, current) -> reducer.repos().gitTrusted(current, GitTrust.of(now)));
    return task.gate().gitTrust() != null
        && task.gate().gitTrust().changed() != null
        && task.standing().report() == AgentReport.QUESTION;
  }

  /**
   * What git obeys now where it differs from what was trusted, as a diff a human reads before
   * trusting it; kept nowhere. Empty where nothing differs or nothing was recorded.
   */
  public Optional<TaskDiff.RepoDiff> changes(String taskId) {
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
    GitTrust trusted = task.gate().gitTrust();
    if (trusted == null) {
      return Optional.empty();
    }
    String text;
    try {
      Map<String, String> changes = trusted.changes(read(task));
      text = changes.isEmpty() ? "" : describe(changes, git.gitContents(worktrees(task)));
    } catch (IllegalStateException | UncheckedIOException | InvalidPathException unreadable) {
      text = "could not be read: " + unreadable.getMessage();
    }
    boolean cut = text.length() > MAX_CHARS;
    return text.isEmpty()
        ? Optional.empty()
        : Optional.of(
            new TaskDiff.RepoDiff(
                "git config and hooks", "trusted", cut ? text.substring(0, MAX_CHARS) : text, cut));
  }

  private static String describe(Map<String, String> changes, Map<String, String> contents) {
    StringBuilder text = new StringBuilder();
    changes.forEach((entry, how) -> {
      text.append("@@ ").append(entry).append(' ').append(how).append('\n');
      if (!"removed".equals(how)) {
        contents
            .getOrDefault(entry, "")
            .lines()
            .forEach(line -> text.append('+').append(line).append('\n'));
      }
    });
    return text.toString();
  }

  private Map<String, String> read(TaskState task) {
    return git.gitState(worktrees(task));
  }

  private static List<Path> worktrees(TaskState task) {
    return task.repos().stream()
        .map(TaskRepo::worktreePath)
        .filter(path -> path != null && !path.isBlank())
        .map(Path::of)
        .toList();
  }

  /**
   * As {@link #distrusted}, the sentence an unreadable state gives answered as a reason: for a
   * reader that must not throw.
   */
  public Optional<String> distrust(String taskId) {
    try {
      return distrustOrRefuse(taskId);
    } catch (Refusal unreadable) {
      return Optional.of(Objects.requireNonNull(unreadable.getMessage()));
    }
  }

  /**
   * Why git must not run for the task yet, gone where it obeys what was trusted, unreadable where
   * the state cannot be read. A task with nothing recorded trusts what it finds; a change found
   * stays on the task until {@link #trust} adopts it.
   */
  @Override
  public Reading<String> distrusted(String taskId) {
    try {
      return distrustOrRefuse(taskId)
          .<Reading<String>>map(Reading.Read::new)
          .orElseGet(Reading.Gone::new);
    } catch (Refusal unreadable) {
      log.atWarn()
          .setMessage("git state unread")
          .addKeyValue("task", taskId)
          .addKeyValue("cause", Causes.of(unreadable))
          .addKeyValue("effect", "the press is refused, the task is not parked")
          .setCause(unreadable)
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
  }

  private Optional<String> distrustOrRefuse(String taskId) {
    TaskState task = stateService.task(taskId).orElse(null);
    if (task == null) {
      return Optional.empty();
    }
    GitTrust trusted = task.gate().gitTrust();
    String parked = trusted == null ? null : trusted.changed();
    if (parked != null) {
      return Optional.of(parked);
    }
    Map<String, String> now;
    try {
      now = read(task);
    } catch (IllegalStateException | UncheckedIOException | InvalidPathException unreadable) {
      throw Refusal.byState(
          "git state of " + taskId + " could not be read: " + unreadable.getMessage(), unreadable);
    }
    if (trusted == null) {
      stateService.reduce(
          taskId, (reducer, current) -> reducer.repos().gitTrusted(current, GitTrust.of(now)));
      return Optional.empty();
    }
    List<String> differences = trusted.differences(now);
    if (differences.isEmpty()) {
      return Optional.empty();
    }
    String changed =
        "git config or hooks changed since trusted: "
            + String.join("; ", differences.subList(0, Math.min(NAMED, differences.size())))
            + (differences.size() > NAMED ? "; " + (differences.size() - NAMED) + " more" : "")
            + " — read them in the Diff tab, trust adopts them";
    stateService.reduce(
        taskId,
        (reducer, current) ->
            reducer
                .repos()
                .gitChanged(current, changed)
                .withGate(g -> g.refused(RefusalKind.GIT_STATE)));
    log.atWarn()
        .setMessage("git state changed")
        .addKeyValue("task", taskId)
        .addKeyValue("cause", OneLine.clipped(String.join("; ", differences)))
        .addKeyValue("effect", "task parked")
        .log();
    return Optional.of(changed);
  }
}
