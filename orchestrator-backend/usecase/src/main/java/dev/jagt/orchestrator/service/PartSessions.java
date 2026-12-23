package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.protocol.plan.PartBrief;
import dev.jagt.orchestrator.service.task.TaskArtifacts;
import dev.jagt.orchestrator.service.worktree.FileIo;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Opens the session of each part of an approved plan once the parts it waits for ended, and ends a
 * part when its session hands back.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PartSessions {

  private final StateService state;
  private final AgentWindows windows;
  private final TaskArtifacts artifacts;
  private final PartPointing pointing;

  public boolean composed(String taskId) {
    return state.task(taskId).map(task -> !task.gate().parts().isEmpty()).orElse(false);
  }

  public boolean holds(String taskId, String partId) {
    return state
        .task(taskId)
        .map(task -> task.gate().parts().stream().anyMatch(part -> part.id().equals(partId)))
        .orElse(false);
  }

  /** How many sessions opened: a part opens once its parts ended and no live window holds it. */
  public synchronized int openReady(String taskId) {
    TaskState task = state.task(taskId).orElseThrow();
    List<PartRun> parts = task.gate().parts();
    List<PartRun> ready =
        parts.stream()
            .filter(part -> !part.ended() && part.asks() == null && !part.waitsFor(parts))
            .filter(part -> !windows.running(windows.session(taskId), part.windowKey(taskId)))
            .toList();
    ready.forEach(part -> open(taskId, task, part));
    return ready.size();
  }

  /** True once every part ended: only then does the task move on as one. */
  public synchronized boolean ended(String taskId, String partId) {
    state.reduce(
        taskId,
        (reducer, task) ->
            reducer
                .books()
                .partsSet(
                    task,
                    task.gate().parts().stream()
                        .map(part -> part.id().equals(partId) ? part.withEnded(true) : part)
                        .toList()));
    openReady(taskId);
    return state.task(taskId).orElseThrow().gate().parts().stream().allMatch(PartRun::ended);
  }

  boolean live(String taskId, PartRun part) {
    return windows.running(windows.session(taskId), part.windowKey(taskId));
  }

  Path worktreeOf(TaskState task, PartRun part) {
    return task.repos().stream()
        .filter(repo -> part.repo().equals(repo.project()))
        .findFirst()
        .map(TaskRepo::worktreePath)
        .map(Path::of)
        .orElseGet(() -> Path.of(task.placement().worktreePath()));
  }

  /** A fresh session of a part: its brief is written again and its window reopened. */
  synchronized void reopen(String taskId, String partId) {
    TaskState task = state.task(taskId).orElseThrow();
    task.gate().parts().stream()
        .filter(part -> part.id().equals(partId))
        .findFirst()
        .ifPresent(part -> open(taskId, task, part));
  }

  private void open(String taskId, TaskState task, PartRun part) {
    pointing.forget(part.windowKey(taskId));
    Path worktree = worktreeOf(task, part);
    FileIo.write(
        worktree.resolve(Artifact.partContextFileName(part.id())),
        PartBrief.of(plan(taskId), part.id()) + "\n");
    windows.openTab(
        taskId, part.windowKey(taskId), task.ticket().alias(), worktree, LaunchMode.WORK, null);
    log.atInfo()
        .setMessage("part session opened")
        .addKeyValue("task", taskId)
        .addKeyValue("key", part.id())
        .addKeyValue("repo", part.repo())
        .log();
  }

  private String plan(String taskId) {
    return artifacts.read(taskId, Artifact.PLAN.fileName());
  }
}
