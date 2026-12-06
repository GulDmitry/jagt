package dev.jagt.orchestrator.service.project;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Branches;
import dev.jagt.orchestrator.task.repo.ProjectConfig.CodeHost;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Repository;
import dev.jagt.orchestrator.task.repo.ProjectConfig.Verify;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** A project's whole jagt.yml entry, with the address of the repository it points at. */
@Service
@RequiredArgsConstructor
public class ProjectCards {

  private final ConfigService configService;
  private final RepositoryReads repositoryReads;

  public Card of(String key) {
    ProjectConfig project = configService.load().projects().get(key);
    if (project == null) {
      throw new IllegalArgumentException("No project " + key + " in jagt.yml");
    }
    return new Card(
        key,
        remoteUrl(project),
        project.repository(),
        project.branches(),
        project.host(),
        project.verify());
  }

  private String remoteUrl(ProjectConfig project) {
    try {
      return repositoryReads.remoteUrl(Path.of(project.path()));
    } catch (IllegalStateException _) {
      return "";
    }
  }

  /** {@code remoteUrl} is blank where the repository has no remote to read. */
  public record Card(
      String key,
      String remoteUrl,
      @JsonUnwrapped Repository repository,
      @JsonUnwrapped Branches branches,
      @JsonUnwrapped CodeHost host,
      @JsonUnwrapped Verify verify) {}
}
