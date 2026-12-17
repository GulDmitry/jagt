package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.task.repo.GitRemote;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * Which configured project a review request belongs to: the one whose remote names its repository
 * path, the host breaking a tie.
 */
@Component
@RequiredArgsConstructor
public class RequestProject {

  private final ConfigService configService;
  private final RepositoryReads repositoryReads;

  public String of(String mrUrl) {
    Map<String, String> owners = new LinkedHashMap<>();
    configService
        .load()
        .projects()
        .forEach((name, project) -> {
          String remote = remoteOf(project);
          if (GitRemote.holds(remote, mrUrl)) {
            owners.put(name, remote);
          }
        });
    return owners.entrySet().stream()
        .filter(owner -> owners.size() == 1 || GitRemote.onHostOf(owner.getValue(), mrUrl))
        .findFirst()
        .or(() -> owners.entrySet().stream().findFirst())
        .map(Map.Entry::getKey)
        .orElseThrow(() ->
            new IllegalArgumentException("no configured project matches request url: " + mrUrl));
  }

  private @Nullable String remoteOf(ProjectConfig project) {
    try {
      return repositoryReads.remoteUrl(Path.of(project.path()));
    } catch (IllegalStateException _) {
      return null;
    }
  }
}
