package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.task.repo.ProjectConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What an orphan's deletion owes besides the directory: its project's teardown, its task folder.
 */
@Component
@RequiredArgsConstructor
class OrphanEnding {

  private final WorktreeTeardown teardown;
  private final OrphanFolders folders;

  void before(Orphan orphan, ProjectConfig project) {
    if (orphan.holdsTaskCheckout()) {
      teardown.run(Teardown.of(orphan.projectKey(), orphan.task(), project), orphan.path());
    }
  }

  void after(Orphan orphan) {
    folders.shelveTaskFolderOf(orphan);
  }
}
