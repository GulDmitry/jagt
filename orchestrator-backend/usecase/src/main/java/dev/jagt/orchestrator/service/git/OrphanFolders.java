package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.config.OrchestratorPaths;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.task.ArchivedTaskFolder;
import dev.jagt.orchestrator.task.launch.TaskName;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** The task folder an orphan leaves behind, shelved once no live task holds it. */
@Service
@RequiredArgsConstructor
@Slf4j
class OrphanFolders {

  private final StateService stateService;
  private final OrchestratorPaths paths;
  private final ArchivedTaskFolder folders;

  void shelveTaskFolderOf(Orphan orphan) {
    Path worktrees = orphan.path().getParent();
    Path folder = worktrees == null ? null : worktrees.getParent();
    if (folder == null || !paths.layout().tasks().equals(folder.getParent())) {
      return;
    }
    String slug = folder.getFileName().toString();
    boolean live =
        stateService.tasks().keySet().stream().anyMatch(id -> TaskName.slug(id).equals(slug));
    if (!live) {
      folders.shelve(slug, null);
    }
  }
}
