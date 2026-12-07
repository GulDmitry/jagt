package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ForeignLinks;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

/** Reads a state file into its tasks, clearing the requests another repository's remote owns. */
@RequiredArgsConstructor
@Slf4j
final class StateParser {

  private final ObjectMapper mapper;

  StateService.StateFile parse(Path file) throws IOException {
    StateService.StateFile read =
        mapper.readValue(Files.readString(file), StateService.StateFile.class);
    Map<String, TaskState> kept = new LinkedHashMap<>();
    read.tasks().forEach((id, task) -> kept.put(id, withoutForeignRequests(id, task)));
    return new StateService.StateFile(kept);
  }

  private static TaskState withoutForeignRequests(String taskId, TaskState task) {
    ForeignLinks.foreignIn(task)
        .forEach(foreign ->
            log.atInfo()
                .setMessage("foreign request cleared")
                .addKeyValue("task", taskId)
                .addKeyValue("project", foreign.project())
                .addKeyValue("request", foreign.url())
                .addKeyValue("cause", "not under the repository's remote")
                .log());
    return ForeignLinks.cleared(task);
  }
}
