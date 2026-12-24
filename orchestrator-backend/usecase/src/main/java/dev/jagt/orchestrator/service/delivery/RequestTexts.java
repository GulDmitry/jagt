package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.worktree.change.TargetBranch;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.ticket.ReviewRequestTitle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** The request jagt opens for a task: its title and the description from the project's template. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RequestTexts {

  private final ConfigService configService;
  private final BranchPublication publication;

  public RequestDraft draft(TaskState task, String taskId, String projectKey, String worktreePath) {
    ProjectConfig project = configService.project(projectKey);
    String title =
        task.ticket().ticketUrl() == null
            ? publication.subject(worktreePath)
            : ReviewRequestTitle.expand(
                configService.load().codeReview().mrTitlePatternOrDefault(),
                taskId,
                task.ticket().title());
    return new RequestDraft(
        taskId,
        TargetBranch.of(task, project),
        title,
        description(Path.of(worktreePath), project.branches().shipTemplate(), taskId, title));
  }

  private String description(Path worktree, @Nullable String template, String key, String title) {
    if (template == null || template.isBlank()) {
      return title;
    }
    Path file = worktree.resolve(template).normalize();
    if (!file.startsWith(worktree.normalize())) {
      return title;
    }
    try {
      return Files.readString(file)
          .replace("{key}", key)
          .replace("{title}", title)
          .replace("{branch}", key);
    } catch (IOException unread) {
      log.atWarn()
          .setMessage("request template unread")
          .addKeyValue("file", file)
          .addKeyValue("cause", Causes.of(unread))
          .addKeyValue("effect", "the title alone describes the request")
          .log();
      return title;
    }
  }
}
