package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import dev.jagt.orchestrator.task.usage.Metered;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StateServiceTest {

  private final TaskState polling = aliasedTask("proj", "/wt", TaskStatus.CI_POLLING).build();
  private final TaskState fresh =
      TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).ticket(tb -> tb.alias("a2")).build();

  @Nested
  class StateChangeNotice {
    @Test
    void tellsListenersAboutChangeOnlyAfterItIsOnDisk(@TempDir Path root) {
      Path stateFile = root.resolve("state.json");
      List<String> seenByListener = new ArrayList<>();
      StateService state =
          stateService()
              .withRoot(root)
              .build(written ->
                  seenByListener.add(
                      written.tasks().keySet() + " on disk: " + Files.exists(stateFile)));

      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());

      assertThat(seenByListener).containsExactly("[ABC-1] on disk: true");
    }

    @Test
    void staysQuietWhenMutationChangedNothing(@TempDir Path root) {
      AtomicInteger changes = new AtomicInteger();
      StateService state = stateService().withRoot(root).build(_ -> changes.incrementAndGet());
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());

      boolean found = state.updateTask("NOPE-1", task -> task.withStanding(s -> s.touched(2_000)));

      assertThat(found).isFalse();
      assertThat(changes).hasValue(1);
    }

    @Test
    void reportsEveryKindOfChangeIncludingRemoval(@TempDir Path root) {
      AtomicInteger changes = new AtomicInteger();
      StateService state = stateService().withRoot(root).build(_ -> changes.incrementAndGet());
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());

      state.updateTask("ABC-1", task -> task.withStatus(TaskStatus.IN_PROGRESS, "working", 2_000));
      state.removeTask("ABC-1");

      assertThat(changes).hasValue(3);
    }

    @Test
    void answersFromTheLastParseWhileTheFileOnDiskHasNotMoved(@TempDir Path root)
        throws IOException {
      Path stateFile = root.resolve("state.json");
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());
      FileTime written = Files.getLastModifiedTime(stateFile);
      Files.writeString(stateFile, "x".repeat((int) Files.size(stateFile)));
      Files.setLastModifiedTime(stateFile, written);

      assertThat(state.tasks()).containsOnlyKeys("ABC-1");
    }

    @Test
    void picksUpStateFileThatSomethingElseRewrote(@TempDir Path root) throws IOException {
      Path stateFile = root.resolve("state.json");
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());

      Files.writeString(
          stateFile,
          """
          {"tasks":{"ABC-2":{"project":"proj","worktreePath":"/wt","status":"NEW","alias":"a2"}}}\
          """);

      assertThat(state.tasks()).containsOnlyKeys("ABC-2");
    }

    @Test
    void answersFromTheParseOfStateFileWrittenByAnotherProcessWhileItHasNotMoved(@TempDir Path root)
        throws IOException {
      Path stateFile = root.resolve("state.json");
      String written =
          """
          {"tasks":{"ABC-2":{"project":"proj","worktreePath":"/wt","status":"NEW","alias":"a2"}}}\
          """;
      Files.writeString(stateFile, written);
      StateService state = stateService().withRoot(root).build();
      FileTime stamp = Files.getLastModifiedTime(stateFile);
      state.tasks();
      Files.writeString(stateFile, "x".repeat(written.length()));
      Files.setLastModifiedTime(stateFile, stamp);

      assertThat(state.tasks()).containsOnlyKeys("ABC-2");
    }
  }

  @Nested
  class CallerResolution {
    @Test
    void resolvesCallerFromAnyRepositoryItsTaskWorksIn(@TempDir Path root) throws IOException {
      Path api = Files.createDirectories(root.resolve("ABC-1-alpha"));
      Path client = Files.createDirectories(root.resolve("ABC-1-beta"));
      StateService state = stateService().withRoot(root).build();
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of(null, null, TaskStatus.IN_PROGRESS)
              .repos(
                  List.of(
                      TaskRepo.of("alpha", api.toString()), TaskRepo.of("beta", client.toString())))
              .build());

      assertThat(state.findByWorktree(client.toString()))
          .get()
          .extracting(Map.Entry::getKey)
          .isEqualTo("ABC-1");
    }

    @Test
    void keepsResolvingCallersWhenOneStateEntryHasNoWorktreePath(@TempDir Path root)
        throws IOException {
      Path worktree = Files.createDirectories(root.resolve("ABC-2-alpha"));
      Path stateFile = root.resolve("state.json");
      Files.writeString(
          stateFile,
          """
          {"tasks": {
            "ABC-1": {"repos": [{"project": "alpha"}], "status": "NEW"},
            "ABC-2": {"repos": [{"project": "alpha", "worktreePath": "%s"}], "status": "NEW"}
          }}
          """
              .formatted(worktree));

      assertThat(stateService().withRoot(root).build().findByWorktree(worktree.toString()))
          .get()
          .extracting(Map.Entry::getKey)
          .isEqualTo("ABC-2");
    }

    @Test
    void resolvesCallerTaskWhenCallerReportsPhysicalPathOfSymlinkedWorktree(@TempDir Path root)
        throws IOException {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", root.toString(), TaskStatus.NEW).build());
      String physicalCallerCwd = root.toRealPath().toString();

      var found = state.findByWorktree(physicalCallerCwd);

      assertThat(found).map(Map.Entry::getKey).contains("ABC-1");
    }

    @Test
    void resolvesAnAliasToItsOwnTaskIgnoringCase(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt1", TaskStatus.NEW).build());
      state.putTask(
          "ABC-2",
          TaskStateBuilder.of("proj", "/wt2", TaskStatus.NEW).ticket(tb -> tb.alias("a2")).build());

      assertThat(state.canonicalTaskId("A2")).isEqualTo("ABC-2");
    }

    @Test
    void resolvesCallerToTheTaskWhoseWorktreeHoldsItNotTheFirstTask(@TempDir Path root)
        throws IOException {
      Path first = Files.createDirectories(root.resolve("ABC-1"));
      Path second = Files.createDirectories(root.resolve("ABC-2"));
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", TaskStateBuilder.of("proj", first.toString(), TaskStatus.NEW).build());
      state.putTask(
          "ABC-2", TaskStateBuilder.of("proj", second.toString(), TaskStatus.NEW).build());

      assertThat(state.findByWorktree(second.toString()))
          .get()
          .extracting(Map.Entry::getKey)
          .isEqualTo("ABC-2");
    }

    @Test
    void findsNoTaskForDirectoryThatIsNoWorktreeAndDoesNotExist(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt/gone", TaskStatus.DONE).build());

      assertThat(state.findByWorktree("/elsewhere/gone")).isEmpty();
    }
  }

  @Nested
  class StateFileWriteRecovery {
    @Test
    void keepsThePreviousVersionBesideTheStateFileOnEveryWrite(@TempDir Path root)
        throws IOException {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());

      state.putTask("ABC-2", fresh);

      assertThat(Files.readString(root.resolve("state.json.bak")))
          .contains("ABC-1")
          .doesNotContain("ABC-2");
      assertThat(Files.readString(root.resolve("state.json"))).contains("ABC-1", "ABC-2");
    }

    @Test
    void recoversEveryTaskFromTheBackupWhenTheStateFileIsUnreadable(@TempDir Path root)
        throws IOException {
      Path stateFile = root.resolve("state.json");
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", polling);
      state.putTask("ABC-2", fresh);
      Files.writeString(stateFile, "{\"tasks\": {\"ABC-1\": {truncated…");

      var tasks = stateService().withRoot(root).build().tasks();

      assertThat(tasks).containsOnlyKeys("ABC-1");
      assertThat(Files.exists(root.resolve("state.json.corrupt"))).isTrue();
      assertThat(Files.readString(root.resolve("state.json.corrupt"))).contains("truncated");
    }

    @Test
    void putsTheRecoveredTasksBackSoTheNextReaderStillFindsThem(@TempDir Path root)
        throws IOException {
      Path stateFile = root.resolve("state.json");
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", polling);
      state.putTask("ABC-2", fresh);
      Files.writeString(stateFile, "{\"tasks\": {\"ABC-1\": {truncated…");

      stateService().withRoot(root).build().tasks();

      assertThat(stateService().withRoot(root).build().tasks()).containsOnlyKeys("ABC-1");
    }

    @Test
    void refusesToStartWithAnEmptyTaskListOverAnUnreadableStateFile(@TempDir Path root)
        throws IOException {
      Path stateFile = root.resolve("state.json");
      Files.writeString(stateFile, "this is not json");

      assertThatThrownBy(() -> stateService().withRoot(root).build().tasks())
          .isInstanceOf(UncheckedIOException.class)
          .hasMessageContaining("no usable backup");
    }

    @Test
    void refusesToStartAndTouchesNeitherFileWhenStateAndBackupAreBothUnreadable(@TempDir Path root)
        throws IOException {
      Path stateFile = root.resolve("state.json");
      Files.writeString(stateFile, "this is not json");
      Files.writeString(root.resolve("state.json.bak"), "neither is this");

      assertThatThrownBy(() -> stateService().withRoot(root).build().tasks())
          .isInstanceOf(UncheckedIOException.class)
          .hasMessageContaining("no usable backup");
      assertThat(Files.readString(stateFile)).isEqualTo("this is not json");
      assertThat(Files.readString(root.resolve("state.json.bak"))).isEqualTo("neither is this");
    }

    @Test
    void leavesNoStagedCopyBehindWhenTheStateFileCannotBeReplaced(@TempDir Path root)
        throws IOException {
      Path stateFile = Files.createDirectories(root.resolve("state.json"));
      Files.writeString(stateFile.resolve("occupant"), "");
      Files.writeString(
          Files.createDirectories(root.resolve("state.json.corrupt")).resolve("occupant"), "");
      Files.writeString(root.resolve("state.json.bak"), "{\"tasks\":{}}");
      StateService state = stateService().withRoot(root).build();

      assertThatThrownBy(() ->
              state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build()))
          .isInstanceOf(UncheckedIOException.class);
      try (var left = Files.list(root)) {
        assertThat(left)
            .map(path -> path.getFileName().toString())
            .containsExactlyInAnyOrder("state.json", "state.json.bak", "state.json.corrupt");
      }
    }

    @Test
    void failsTheWriteNamingTheStateFileAndItsCauseAndKeepsThePreviousFileWhenTheDiskRefuses(
        @TempDir Path root) throws IOException {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());
      String before = Files.readString(root.resolve("state.json"));
      assertThat(root.toFile().setWritable(false)).isTrue();

      assertThatThrownBy(() -> state.putTask("ABC-2", fresh))
          .isInstanceOf(UncheckedIOException.class)
          .hasMessage("Cannot write state file " + root.resolve("state.json"))
          .hasCauseInstanceOf(IOException.class);
      assertThat(Files.readString(root.resolve("state.json"))).isEqualTo(before);
    }
  }

  @Nested
  class TaskStateCopies {
    @Test
    void keepsItsOwnCopyWhenCallerMutatesTheTasksItWasHanded(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());

      state.tasks().clear();

      assertThat(state.tasks()).containsOnlyKeys("ABC-1");
    }

    @Test
    void writesOnlyRealStateForTaskThatHasSpentTokens(@TempDir Path root) throws IOException {
      Path stateFile = root.resolve("state.json");
      StateService state = stateService().withRoot(root).build();
      state.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .gate(gb -> gb.metered(new Metered(TokenUsage.ofCall(25_000, 100, 170, 0.05), null)))
              .build());

      String written = Files.readString(stateFile);

      assertThat(written).contains("\"inputTokens\" : 25000", "\"outputTokens\" : 170");
      assertThat(written).doesNotContain("none");
    }

    @Test
    void leavesTheEarlierStepAloneWhenKeepAliveChangesNothing(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      OriginContext.runAs(
          ActionOrigin.BOARD,
          () -> state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build()));

      OriginContext.runAs(
          ActionOrigin.MCP,
          () -> state.updateTask("ABC-1", task -> task.withStanding(s -> s.touched(2_000))));

      assertThat(state.task("ABC-1").orElseThrow().standing().history())
          .extracting(StatusChange::origin)
          .containsExactly(ActionOrigin.BOARD);
    }

    @Test
    void doesNotSignTheStatusItReconstructsForTaskThatPredatesHistory(@TempDir Path root)
        throws IOException {
      Path stateFile = root.resolve("state.json");
      Files.writeString(
          stateFile,
          """
          {"tasks":{"ABC-1":{"project":"proj","worktreePath":"/wt","status":"APPROVED","alias":"a1",
          "lastActiveTimestamp":1000}}}\
          """);
      StateService state = stateService().withRoot(root).build();

      OriginContext.runAs(
          ActionOrigin.MCP,
          () -> state.updateTask("ABC-1", task -> task.withStanding(s -> s.touched(2_000))));

      assertThat(state.task("ABC-1").orElseThrow().standing().history())
          .extracting(StatusChange::status, StatusChange::origin)
          .containsExactly(tuple(TaskStatus.APPROVED, null));
    }

    @Test
    void appliesAnUpdateToAnExistingTaskAndSaysSo(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());

      boolean updated =
          state.updateTask("ABC-1", task -> task.withStatus(TaskStatus.DONE, "finished", 2_000));

      assertThat(updated).isTrue();
      assertThat(state.task("ABC-1").orElseThrow().standing().status()).isEqualTo(TaskStatus.DONE);
    }

    @Test
    void saysSoWhenAnUpdateNamesNoTask(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();

      assertThat(
              state.updateTask(
                  "ABC-1", task -> task.withStatus(TaskStatus.DONE, "finished", 2_000)))
          .isFalse();
    }

    @Test
    void forgetsTaskWhenItIsRemoved(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.DONE).build());

      boolean removed = state.removeTask("ABC-1");

      assertThat(removed).isTrue();
      assertThat(state.task("ABC-1")).isEmpty();
    }

    @Test
    void saysNothingWasRemovedWhereTheTaskIsNotThere(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.DONE).build());

      boolean removed = state.removeTask("ABC-9");

      assertThat(removed).isFalse();
      assertThat(state.task("ABC-1")).isPresent();
    }

    @Test
    void reduceHandsTheStoredTaskToTheUpdateAndSaysWhetherTheTaskWasThere(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build());

      boolean found = state.reduce("ABC-1", (_, task) -> task);
      boolean absent = state.reduce("ABC-2", (_, task) -> task);

      assertThat(found).isTrue();
      assertThat(absent).isFalse();
    }
  }

  @Nested
  class StepRecords {
    @Test
    void clearsRequestItsRepositorysRemoteDoesNotHoldOnTheFirstRead(@TempDir Path root) {
      StateService writer = stateService().withRoot(root).build();
      writer.putTask(
          "ABC-1",
          TaskStateBuilder.of("proj", "/wt", TaskStatus.CI_POLLING)
              .repos(
                  List.of(
                      new TaskRepo(
                          "proj",
                          "/wt",
                          "git@host:team/proj.git",
                          "https://host/other/proj/-/merge_requests/9")))
              .build());
      StateService reader = stateService().withRoot(root).build();

      TaskState read = reader.task("ABC-1").orElseThrow();

      assertThat(read.placement().reviewRequestOf("proj")).isEmpty();
    }

    @Test
    void recordsWhoAskedForEachStepTaskTakes(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());

      OriginContext.runAs(
          ActionOrigin.BOARD,
          () ->
              state.updateTask(
                  "ABC-1", task -> task.withStatus(TaskStatus.SHIPPING, "shipping", 2_000)));

      assertThat(state.task("ABC-1").orElseThrow().standing().history())
          .extracting(StatusChange::status, StatusChange::origin)
          .containsExactly(
              tuple(TaskStatus.NEW, null), tuple(TaskStatus.SHIPPING, ActionOrigin.BOARD));
    }

    @Test
    void recordsTheCheckerRoleOnTheStepAnAcceptanceRoundTook(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.NEW).build());

      OriginContext.asChecker(
          "security",
          () ->
              state.updateTask(
                  "ABC-1", task -> task.withStatus(TaskStatus.SHIPPING, "shipping", 2_000)));

      assertThat(state.task("ABC-1").orElseThrow().standing().history())
          .extracting(StatusChange::origin, StatusChange::role)
          .containsExactly(tuple(null, null), tuple(ActionOrigin.ACCEPTANCE, "security"));
    }

    @Test
    void recordsTheReasonOnTheStepItsRequestTook(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());

      OriginContext.because(
          "work done, tests green, ready for review",
          () ->
              state.updateTask(
                  "ABC-1", task -> task.withStatus(TaskStatus.REVIEW_PENDING, "done", 2_000)));

      assertThat(state.task("ABC-1").orElseThrow().standing().history())
          .extracting(StatusChange::status, StatusChange::why)
          .containsExactly(
              tuple(TaskStatus.IN_PROGRESS, null),
              tuple(TaskStatus.REVIEW_PENDING, "work done, tests green, ready for review"));
    }

    @Test
    void keepsReasonGivenWithNoStepOffTheEarlierStep(@TempDir Path root) {
      StateService state = stateService().withRoot(root).build();
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.IN_PROGRESS).build());

      OriginContext.because(
          "still on the parser",
          () -> state.updateTask("ABC-1", task -> task.withStanding(s -> s.touched(2_000))));

      assertThat(state.task("ABC-1").orElseThrow().standing().history())
          .extracting(StatusChange::why)
          .containsOnlyNulls();
    }

    @Test
    void readsStepWrittenBeforeReasonsExistedAsGivingNone(@TempDir Path root) throws IOException {
      Path stateFile = root.resolve("state.json");
      Files.writeString(
          stateFile,
          """
          {"tasks":{"ABC-1":{"project":"proj","worktreePath":"/wt","status":"NEW","alias":"a1",
          "history":[{"status":"NEW","at":1000,"origin":"BOARD"}]}}}\
          """);
      StateService state = stateService().withRoot(root).build();

      assertThat(state.task("ABC-1").orElseThrow().standing().history())
          .containsExactly(new StatusChange(TaskStatus.NEW, 1000, ActionOrigin.BOARD));
    }
  }
}
