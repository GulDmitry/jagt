package dev.jagt.orchestrator.job.refine;

import dev.jagt.orchestrator.job.refine.ProposalDrafts.Draft;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A draft put on a branch of its own in a configured project's repository, pushed alone, and the
 * one open request for that branch; the base branch is never written.
 */
@Component
@RequiredArgsConstructor
public class ProposalRequests {

  private final ConfigService configService;
  private final Layout layout;
  private final RepositoryReads reads;
  private final CodeHost host;

  /**
   * The address of the request; the failure names why none was opened. Throws {@link
   * dev.jagt.orchestrator.port.PortFailure} or {@link java.io.UncheckedIOException} where git
   * fails.
   */
  Answer<String> open(String projectKey, String branch, Draft draft) {
    ProjectConfig project = configService.load().projects().get(projectKey);
    if (project == null) {
      return failed(projectKey + " is not a project of jagt.yml");
    }
    if (project.gitRemote().local()) {
      return failed(projectKey + " has remote none");
    }
    return publish(projectKey, project, branch, draft);
  }

  private Answer<String> publish(
      String projectKey, ProjectConfig project, String branch, Draft draft) {
    String remoteUrl = reads.remoteUrl(Path.of(project.path()));
    Reading<String> current = host.openRequestOf(projectKey, remoteUrl, branch);
    if (current instanceof Reading.Refused || current instanceof Reading.Unreadable) {
      return failed("the open request is unread: " + current.words());
    }
    boolean open = current instanceof Reading.Read<String> read && !read.value().isBlank();
    boolean carries =
        reads.publishFiles(
            projectKey,
            project,
            draft.files(),
            branch,
            draft.title(),
            layout.roleBranchWorktree(projectKey, branch));
    if (!carries && !open) {
      return failed("the draft changes nothing on " + project.baseBranchName());
    }
    return host.openRequest(
        projectKey,
        remoteUrl,
        new RequestDraft(branch, project.baseBranchName(), draft.title(), draft.description()));
  }

  private static Answer<String> failed(String cause) {
    return Answer.failed(TokenUsage.NONE, cause);
  }
}
