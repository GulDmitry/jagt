package dev.jagt.orchestrator.job.checker.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceRequestsOpenAnswerTest {

  @TempDir private Path dir;
  private WorkspaceWorldModel world;

  @BeforeEach
  void cloneWithItsWorkspace() throws IOException {
    world = new WorkspaceWorldModel(dir);
  }

  @Test
  void hostThatRefusesToOpenTheRequestIsReturnedAsTheFailure() {
    when(world.host().openRequest(eq("repo"), any(), any()))
        .thenReturn(Answer.failed(TokenUsage.NONE, "push refused"));

    Optional<String> failure = world.propose("ABC-42");

    assertThat(failure).contains("push refused");
  }

  @Test
  void hostThatOpensNoRequestAndSaysNothingIsNoFailure() {
    when(world.host().openRequest(eq("repo"), any(), any()))
        .thenReturn(new Answer<>(Optional.empty(), TokenUsage.NONE));

    Optional<String> failure = world.propose("ABC-42");

    assertThat(failure).isEmpty();
  }
}
