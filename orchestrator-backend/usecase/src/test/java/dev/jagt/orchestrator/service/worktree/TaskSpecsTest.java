package dev.jagt.orchestrator.service.worktree;

import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.Specs;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.stubbing.Answer;

class TaskSpecsTest {

  private static final String SPECS_IN_DOCS =
      """
      orchestrator:
        projects:
          api:
            path: /repo/api
            baseBranch: origin/main
            specs: {path: specs/openspec, project: docs}
          docs: {path: /repo/docs, baseBranch: origin/main}
      """;

  private static final String COVERS_SRC =
      """
      orchestrator:
        projects:
          flows:
            path: /repo/flows
            baseBranch: origin/main
            specs: {covers: ["src/**"]}
      """;

  @TempDir private Path root;

  private final Specs specs = mock(Specs.class);
  private final ChangedFiles changedFiles = mock(ChangedFiles.class);

  @Test
  void readsTheSpecRootInTheWorktreeOfTheProjectItNames() throws Exception {
    ConfigService config =
        configService().withRoot(root).withYaml(SPECS_IN_DOCS).build(mock(AgentTranscript.class));
    TaskState task =
        TaskStateBuilder.of("api", "/wt/api", TaskStatus.IN_PROGRESS)
            .repos(List.of(TaskRepo.of("api", "/wt/api"), TaskRepo.of("docs", "/wt/docs")))
            .build();
    when(specs.owed(Path.of("/wt/docs"), "specs/openspec", "ABC-42"))
        .thenReturn(Optional.of("specs/openspec/changes/ABC-42-login does not validate"));

    Optional<String> owed =
        new TaskSpecs(config, specs, new SpecCoverage(config, changedFiles)).owed("ABC-42", task);

    assertThat(owed).contains("[docs] specs/openspec/changes/ABC-42-login does not validate");
  }

  @Test
  void readsTheRepositorysOwnSpecsWhereItsProjectNamesNone() throws Exception {
    ConfigService config =
        configService()
            .withRoot(root)
            .withYaml(
                """
                orchestrator:
                  projects:
                    api: {path: /repo/api, baseBranch: origin/main}
                """)
            .build(mock(AgentTranscript.class));
    TaskState task = TaskStateBuilder.of("api", "/wt/api", TaskStatus.IN_PROGRESS).build();
    when(specs.owed(Path.of("/wt/api"), null, "ABC-42")).thenReturn(Optional.of("no change"));

    Optional<String> owed =
        new TaskSpecs(config, specs, new SpecCoverage(config, changedFiles)).owed("ABC-42", task);

    assertThat(owed).contains("[api] no change");
  }

  @Test
  void asksForTheSpecProjectWhereTheTaskHoldsNoWorktreeOfIt() throws Exception {
    ConfigService config =
        configService().withRoot(root).withYaml(SPECS_IN_DOCS).build(mock(AgentTranscript.class));
    TaskState task = TaskStateBuilder.of("api", "/wt/api", TaskStatus.IN_PROGRESS).build();

    Optional<String> owed =
        new TaskSpecs(config, specs, new SpecCoverage(config, changedFiles)).owed("ABC-42", task);

    assertThat(owed).get().asString().contains("docs at specs/openspec", "needsProject: docs");
  }

  @Test
  void refusesToFoldWhereTheTaskHoldsNoWorktreeOfTheSpecProject() throws Exception {
    ConfigService config =
        configService().withRoot(root).withYaml(SPECS_IN_DOCS).build(mock(AgentTranscript.class));
    TaskState task = TaskStateBuilder.of("api", "/wt/api", TaskStatus.REVIEW_PENDING).build();

    assertThatThrownBy(() ->
            new TaskSpecs(config, specs, new SpecCoverage(config, changedFiles))
                .fold("ABC-42", task))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("needsProject: docs");
  }

  @Test
  void foldsTheSpecRootInTheWorktreeOfTheProjectItNames() throws Exception {
    ConfigService config =
        configService().withRoot(root).withYaml(SPECS_IN_DOCS).build(mock(AgentTranscript.class));
    TaskState task =
        TaskStateBuilder.of("api", "/wt/api", TaskStatus.REVIEW_PENDING)
            .repos(List.of(TaskRepo.of("api", "/wt/api"), TaskRepo.of("docs", "/wt/docs")))
            .build();

    new TaskSpecs(config, specs, new SpecCoverage(config, changedFiles)).fold("ABC-42", task);

    verify(specs).fold(Path.of("/wt/docs"), "specs/openspec", "ABC-42");
  }

  @Test
  @Tag("scenario:spec-changes/a-diff-outside-the-covered-paths")
  void owesNoChangeWhereTheDiffTouchesNoCoveredPath() throws Exception {
    ConfigService config =
        configService().withRoot(root).withYaml(COVERS_SRC).build(mock(AgentTranscript.class));
    TaskState task = TaskStateBuilder.of("flows", "/wt/flows", TaskStatus.IN_PROGRESS).build();
    when(changedFiles.changedPaths(Path.of("/repo/flows"), Path.of("/wt/flows"), "origin/main"))
        .thenReturn(List.of("tests/login.yml"));

    Optional<String> owed =
        new TaskSpecs(config, specs, new SpecCoverage(config, changedFiles)).owed("ABC-42", task);

    assertThat(owed).isEmpty();
    verifyNoInteractions(specs);
  }

  @Test
  @Tag("scenario:spec-changes/a-diff-outside-the-covered-paths")
  void foldsNothingWhereTheDiffTouchesNoCoveredPath() throws Exception {
    ConfigService config =
        configService().withRoot(root).withYaml(COVERS_SRC).build(mock(AgentTranscript.class));
    TaskState task = TaskStateBuilder.of("flows", "/wt/flows", TaskStatus.REVIEW_PENDING).build();
    when(changedFiles.changedPaths(Path.of("/repo/flows"), Path.of("/wt/flows"), "origin/main"))
        .thenReturn(List.of("tests/login.yml"));

    new TaskSpecs(config, specs, new SpecCoverage(config, changedFiles)).fold("ABC-42", task);

    verifyNoInteractions(specs);
  }

  static Stream<Answer<List<String>>> gatedDiffs() {
    return Stream.of(
        _ -> List.of("tests/login.yml", "src/login.js"),
        _ -> {
          throw new Processes.CommandFailed("git diff failed");
        });
  }

  @ParameterizedTest
  @MethodSource("gatedDiffs")
  @Tag("scenario:spec-changes/a-diff-touching-a-covered-path")
  @Tag("scenario:spec-changes/a-diff-jagt-cannot-read")
  void owesTheChangeWhereTheDiffTouchesCoveredPathOrCannotBeRead(Answer<List<String>> diff)
      throws Exception {
    ConfigService config =
        configService().withRoot(root).withYaml(COVERS_SRC).build(mock(AgentTranscript.class));
    TaskState task = TaskStateBuilder.of("flows", "/wt/flows", TaskStatus.IN_PROGRESS).build();
    when(changedFiles.changedPaths(Path.of("/repo/flows"), Path.of("/wt/flows"), "origin/main"))
        .thenAnswer(diff);
    when(specs.owed(Path.of("/wt/flows"), null, "ABC-42")).thenReturn(Optional.of("no change"));

    Optional<String> owed =
        new TaskSpecs(config, specs, new SpecCoverage(config, changedFiles)).owed("ABC-42", task);

    assertThat(owed).contains("[flows] no change");
  }
}
