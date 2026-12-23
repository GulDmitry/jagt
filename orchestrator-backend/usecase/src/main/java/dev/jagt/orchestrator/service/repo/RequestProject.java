package dev.jagt.orchestrator.service.repo;

import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.task.repo.GitRemote;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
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
    Map<String, String> unread = new LinkedHashMap<>();
    configService
        .load()
        .projects()
        .forEach((name, project) -> {
          Remote remote = remoteOf(project);
          if (remote instanceof Remote.Unread failed) {
            unread.put(name, failed.cause());
          } else if (remote instanceof Remote.Read read && GitRemote.holds(read.url(), mrUrl)) {
            owners.put(name, read.url());
          }
        });
    return owners.entrySet().stream()
        .filter(owner -> owners.size() == 1 || GitRemote.onHostOf(owner.getValue(), mrUrl))
        .findFirst()
        .or(() -> owners.entrySet().stream().findFirst())
        .map(Map.Entry::getKey)
        .orElseThrow(() -> new IllegalArgumentException(noMatch(mrUrl, unread)));
  }

  private static String noMatch(String mrUrl, Map<String, String> unread) {
    String refusal = "no configured project matches request url: " + mrUrl;
    return unread.isEmpty() ? refusal : refusal + "; remote unread: " + unread;
  }

  private Remote remoteOf(ProjectConfig project) {
    try {
      return new Remote.Read(repositoryReads.remoteUrl(Path.of(project.path())));
    } catch (IllegalStateException unread) {
      return new Remote.Unread(Causes.of(unread));
    }
  }

  /** Exactly one of two: the project's remote address, blank for a local one, or a failed read. */
  private sealed interface Remote {

    record Read(String url) implements Remote {}

    record Unread(String cause) implements Remote {}
  }
}
