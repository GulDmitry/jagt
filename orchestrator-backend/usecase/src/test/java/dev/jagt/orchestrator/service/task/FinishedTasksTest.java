package dev.jagt.orchestrator.service.task;

import static dev.jagt.orchestrator.service.TestAliasedTaskBuilder.aliasedTask;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import ch.qos.logback.classic.spi.ILoggingEvent;
import dev.jagt.orchestrator.config.OrchestratorProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeHost;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class FinishedTasksTest {

  private static final TaskReducer REDUCER =
      new TaskReducer(new TaskChart(Composition.builtIn()), _ -> {}, _ -> {}, _ -> {}, _ -> {});

  @TempDir private Path root;

  private FinishedTasks finished;
  private StateService state;

  @BeforeEach
  void recordsFinishedTasksUnderTheTempRoot() {
    JsonMapper mapper = new JsonMapper();
    OrchestratorPaths paths =
        new OrchestratorPaths(
            OrchestratorProperties.defaults()
                .withRoot(root.toString())
                .withData(root.toString())
                .withStateFile(root.resolve("state.json").toString()),
            FakeHost.machine());
    state = new StateService(mapper, paths.layout(), REDUCER, _ -> {});
    finished =
        new FinishedTasks(
            mapper, state, paths.recordPaths(), mock(Verdicts.class), new FakeClock());
  }

  @Test
  void keepsRetiredTaskAfterTheStateEntryIsGone() {
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .ticket(tb -> tb.alias("a1").title("a thing"))
            .build());

    finished.compose("ABC-1").ifPresent(finished::append);
    state.removeTask("ABC-1");

    List<FinishedTask> all = finished.all();
    assertThat(all)
        .singleElement()
        .satisfies(task -> {
          assertThat(task.identity().id()).isEqualTo("ABC-1");
          assertThat(task.identity().title()).isEqualTo("a thing");
        });
  }

  @Test
  void skipsLineItCannotParseInsteadOfLosingTheWholeLog() throws Exception {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.APPROVED).build());
    finished.compose("ABC-1").ifPresent(finished::append);
    Files.writeString(
        root.resolve("records/finished.jsonl"),
        Files.readString(root.resolve("records/finished.jsonl")) + "{ this is not json\n");

    assertThat(finished.all())
        .singleElement()
        .satisfies(task -> assertThat(task.identity().id()).isEqualTo("ABC-1"));
  }

  @Test
  void readsBlankLineAsNothingWithoutWarning() throws Exception {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.APPROVED).build());
    finished.compose("ABC-1").ifPresent(finished::append);
    Files.writeString(
        root.resolve("records/finished.jsonl"),
        Files.readString(root.resolve("records/finished.jsonl")) + "\n");

    try (FakeLogCapture log = new FakeLogCapture(FinishedTasks.class)) {
      assertThat(finished.all()).hasSize(1);
      assertThat(log.events()).isEmpty();
    }
  }

  @Test
  void keepsTheLogWholeWhereItReachesItsCeilingExactly() throws Exception {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.APPROVED).build());
    Path file = root.resolve("records/finished.jsonl");
    finished.compose("ABC-1").ifPresent(finished::append);
    long entry = Files.size(file);
    int padding = (int) (FinishedTasks.MAX_BYTES - 2 * entry - 1);
    Files.writeString(file, Files.readString(file) + "#".repeat(padding) + "\n");

    finished.compose("ABC-1").ifPresent(finished::append);

    assertThat(Files.size(file)).isEqualTo(FinishedTasks.MAX_BYTES);
    assertThat(finished.archives()).isEmpty();
  }

  @Test
  void packsTheOlderHalfBesideItOnceTheLogPassesItsCeiling() throws Exception {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.APPROVED).build());
    state.putTask(
        "ABC-2",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .ticket(tb -> tb.alias("a2"))
            .build());
    state.putTask(
        "ABC-3",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .ticket(tb -> tb.alias("a3"))
            .build());
    finished.compose("ABC-1").ifPresent(finished::append);
    finished.compose("ABC-2").ifPresent(finished::append);
    Files.writeString(
        root.resolve("records/finished.jsonl"),
        Files.readString(root.resolve("records/finished.jsonl"))
            + "#".repeat(10 * 1024 * 1024)
            + "\n");

    finished.compose("ABC-3").ifPresent(finished::append);

    assertThat(finished.all()).extracting(task -> task.identity().id()).containsExactly("ABC-3");
    assertThat(finished.archives())
        .singleElement()
        .satisfies(archive -> {
          try (var in = new GZIPInputStream(Files.newInputStream(archive))) {
            assertThat(new String(in.readAllBytes(), UTF_8))
                .contains("\"ABC-1\"", "\"ABC-2\"")
                .doesNotContain("\"ABC-3\"");
          }
        });
  }

  @Test
  void packsNothingWhereTheLogIsExactlyAtItsCeiling() throws Exception {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.APPROVED).build());
    finished.compose("ABC-1").ifPresent(finished::append);
    long oneRecord = Files.size(root.resolve("records/finished.jsonl"));
    Files.writeString(
        root.resolve("records/finished.jsonl"), "\n".repeat((int) (10L * 1024 * 1024 - oneRecord)));

    finished.compose("ABC-1").ifPresent(finished::append);

    assertThat(Files.size(root.resolve("records/finished.jsonl"))).isEqualTo(10L * 1024 * 1024);
    assertThat(finished.archives()).isEmpty();
  }

  @Test
  void readsTheLogAgainOnlyAfterItChanged() throws Exception {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.APPROVED).build());
    finished.compose("ABC-1").ifPresent(finished::append);
    Path log = root.resolve("records/finished.jsonl");
    FileTime stamp = Files.getLastModifiedTime(log);
    String text = Files.readString(log);
    assertThat(finished.all()).hasSize(1);

    Files.writeString(log, text.replace("ABC-1", "ABC-9"));
    Files.setLastModifiedTime(log, stamp);

    assertThat(finished.all())
        .singleElement()
        .satisfies(task -> assertThat(task.identity().id()).isEqualTo("ABC-1"));
  }

  @Test
  void showsTheTaskRecordedAfterTheLogWasRead() {
    state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.APPROVED).build());
    state.putTask(
        "ABC-2",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED)
            .ticket(tb -> tb.alias("a2"))
            .build());
    finished.compose("ABC-1").ifPresent(finished::append);
    finished.all();

    finished.compose("ABC-2").ifPresent(finished::append);

    assertThat(finished.all())
        .extracting(task -> task.identity().id())
        .containsExactly("ABC-2", "ABC-1");
  }

  @Nested
  class Unwritten {

    @Test
    void warnsAndGoesOnWhereTheEntryCannotBeWritten() throws Exception {
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.APPROVED).build());
      Files.createDirectories(root.resolve("records/finished.jsonl"));

      try (FakeLogCapture log = new FakeLogCapture(FinishedTasks.class)) {
        finished.compose("ABC-1").ifPresent(finished::append);

        assertThat(log.events())
            .singleElement()
            .extracting(ILoggingEvent::getFormattedMessage)
            .isEqualTo("finished entry not recorded");
      }
    }

    @Test
    void keepsTheLogWholeAndWarnsWhereItsOlderHalfCannotBePacked() throws Exception {
      state.putTask("ABC-1", aliasedTask("proj", "/wt", TaskStatus.APPROVED).build());
      finished.compose("ABC-1").ifPresent(finished::append);
      Path log = root.resolve("records/finished.jsonl");
      Files.writeString(log, Files.readString(log) + "#".repeat(10 * 1024 * 1024) + "\n");
      Files.createDirectories(root.resolve("records/finished-261023-100000.jsonl.gz"));
      long size = Files.size(log);

      try (FakeLogCapture capture = new FakeLogCapture(FinishedTasks.class)) {
        finished.compose("ABC-1").ifPresent(finished::append);

        assertThat(capture.events())
            .singleElement()
            .extracting(ILoggingEvent::getFormattedMessage)
            .isEqualTo("finished log not packed");
      }
      assertThat(Files.size(log)).isGreaterThan(size);
    }
  }
}
