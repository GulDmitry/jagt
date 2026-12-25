package dev.jagt.orchestrator.service.delivery;

import static dev.jagt.orchestrator.service.TestProjectConfigBuilder.projectConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.ShipConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class RequestTextsTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final BranchPublication publication = mock(BranchPublication.class);
  private final RequestTexts texts = new RequestTexts(configService, publication);
  private final TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.SHIPPING).build();

  @TempDir private Path root;

  private Path worktree;

  @BeforeEach
  void worktreeBesideFileOutsideIt() throws IOException {
    worktree = Files.createDirectory(root.resolve("wt"));
    Files.writeString(root.resolve("outside.md"), "outside");
    when(publication.subject(worktree.toString())).thenReturn("Fix it");
  }

  @Test
  @Tag("scenario:git/ship-by-jagt")
  @Tag("scenario:git/the-description-is-the-project-s-template")
  void fillsTheKeyTheTitleAndTheBranchIntoTheProjectsTemplate() throws IOException {
    Files.writeString(worktree.resolve("request.md"), "{key}: {title} ({branch})");
    when(configService.project("proj"))
        .thenReturn(projectConfig().withShip(new ShipConfig("jagt", "request.md")).build());

    var draft = texts.draft(task, "ABC-42", "proj", worktree.toString());

    assertThat(draft.description()).isEqualTo("ABC-42: Fix it (ABC-42)");
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"missing.md", "../outside.md"})
  @Tag("scenario:git/ship-by-jagt")
  @Tag("scenario:git/the-description-is-the-project-s-template")
  void describesTheRequestByItsTitleAloneWhereTheTemplateCannotBeUsed(String template) {
    when(configService.project("proj"))
        .thenReturn(projectConfig().withShip(new ShipConfig("jagt", template)).build());

    var draft = texts.draft(task, "ABC-42", "proj", worktree.toString());

    assertThat(draft.description()).isEqualTo("Fix it");
  }
}
