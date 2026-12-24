package dev.jagt.orchestrator.job.refine;

import static dev.jagt.orchestrator.service.TestFixedConfigServiceBuilder.fixedConfigService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.job.refine.ProposalDrafts.Draft;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.RequestDraft;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ProposalRequestsTest {

  private static final String BRANCH = "jagt/refine-a";
  private static final String URL = "https://host.invalid/r/1";

  private final RepositoryReads reads = mock(RepositoryReads.class);
  private final CodeHost host = mock(CodeHost.class);
  private final Draft draft = new Draft("Title", "Body", Map.of("docs/a.md", "text"));
  private final ProjectConfig project = new ProjectConfig("/repo", "origin/main", "dev", List.of());
  private ProposalRequests requests;

  @BeforeEach
  void requestsOverProjectP() {
    ConfigFile config = ConfigFile.defaults().withProjects(Map.of("p", project));
    requests =
        new ProposalRequests(
            fixedConfigService().withConfig(config).build(),
            new Layout(Path.of("/data"), null),
            reads,
            host);
    when(reads.remoteUrl(Path.of("/repo"))).thenReturn("git@host.invalid:g/r.git");
    when(host.openRequestOf(eq("p"), any(), eq(BRANCH)))
        .thenReturn(new Answer<>(Optional.of(""), TokenUsage.NONE));
    when(host.openRequest(eq("p"), any(), any()))
        .thenReturn(new Answer<>(Optional.of(URL), TokenUsage.NONE));
  }

  @Test
  @Tag("scenario:refine-requests/a-recurred-class-is-due")
  void pushesTheDraftAndOpensTheRequestIntoTheBaseBranch() {
    when(reads.publishFiles(any(), any(), any(), any(), any(), any())).thenReturn(true);

    Answer<String> answer = requests.open("p", BRANCH, draft);

    assertThat(answer.facts()).contains(URL);
    verify(reads)
        .publishFiles(eq("p"), eq(project), eq(draft.files()), eq(BRANCH), eq("Title"), any());
    verify(host).openRequest(eq("p"), any(), eq(new RequestDraft(BRANCH, "main", "Title", "Body")));
  }

  @Test
  @Tag("scenario:refine-requests/a-request-is-already-open")
  void continuesTheOpenBranchWhereRequestIsOpen() {
    when(host.openRequestOf(eq("p"), any(), eq(BRANCH)))
        .thenReturn(new Answer<>(Optional.of(URL), TokenUsage.NONE));
    when(reads.publishFiles(any(), any(), any(), any(), any(), any())).thenReturn(false);

    Answer<String> answer = requests.open("p", BRANCH, draft);

    assertThat(answer.facts()).contains(URL);
  }

  @Test
  @Tag("scenario:refine-requests/a-draft-changes-nothing")
  void opensNoRequestWhereTheDraftChangesNothingAndNoneIsOpen() {
    when(reads.publishFiles(any(), any(), any(), any(), any(), any())).thenReturn(false);

    Answer<String> answer = requests.open("p", BRANCH, draft);

    assertThat(answer.facts()).isEmpty();
    assertThat(answer.failure()).contains("changes nothing");
    verify(host, never()).openRequest(any(), any(), any());
  }

  @Test
  @Tag("scenario:refine-requests/a-request-cannot-be-opened")
  void refusesProjectJagtYmlDoesNotHold() {
    Answer<String> answer = requests.open("other", BRANCH, draft);

    assertThat(answer.failure()).contains("other is not a project");
    verify(reads, never()).publishFiles(any(), any(), any(), any(), any(), any());
  }
}
