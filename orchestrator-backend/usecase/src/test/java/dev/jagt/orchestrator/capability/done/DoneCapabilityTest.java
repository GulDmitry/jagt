package dev.jagt.orchestrator.capability.done;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.capability.done.FinishedArtifacts.Kept;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.service.task.ArchivedTaskFolder;
import dev.jagt.orchestrator.service.task.FinishedTasks;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class DoneCapabilityTest {

  private final TaskRetirement retirement = mock(TaskRetirement.class);
  private final FinishedTasks finished = mock(FinishedTasks.class);
  private final FinishedArtifacts artifacts = mock(FinishedArtifacts.class);
  private final ArchivedTaskFolder folders = mock(ArchivedTaskFolder.class);
  private final BriefStamps stamps = mock(BriefStamps.class);

  @Test
  void recordsAndKeepsTheArtifactsBeforeRetirementDropsWhatBothAreBuiltFrom() {
    FinishedTask record =
        FinishedTask.of(
            "ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build(), 1L);
    Path snapshot = Path.of("/archive/261117-101530-ABC-1");
    when(finished.compose("ABC-1")).thenReturn(Optional.of(record));
    when(stamps.stamp(record)).thenReturn(record);
    when(artifacts.keep(record)).thenReturn(Optional.of(new Kept(snapshot, record)));
    when(retirement.retire("ABC-1")).thenReturn("Task ABC-1 removed");

    Outcome outcome =
        new DoneCapability(retirement, finished, artifacts, folders, stamps).run("ABC-1");

    assertThat(outcome.message()).isEqualTo("Task ABC-1 removed");
    InOrder order = inOrder(finished, artifacts, retirement, folders);
    order.verify(finished).compose("ABC-1");
    order.verify(artifacts).keep(record);
    order.verify(finished).append(record);
    order.verify(retirement).retire("ABC-1");
    order.verify(folders).shelve("ABC-1", snapshot);
  }

  @Test
  void appendsTheRecordNamingTheArchivedTranscriptsWhenTheSnapshotKeptThem() {
    FinishedTask record =
        FinishedTask.of(
            "ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build(), 1L);
    FinishedTask archived = record.withTranscripts(List.of("/archive/x/transcripts/01-a.jsonl"));
    when(finished.compose("ABC-1")).thenReturn(Optional.of(record));
    when(stamps.stamp(record)).thenReturn(record);
    when(artifacts.keep(record)).thenReturn(Optional.of(new Kept(Path.of("/archive/x"), archived)));

    new DoneCapability(retirement, finished, artifacts, folders, stamps).run("ABC-1");

    verify(finished).append(archived);
  }

  @Test
  void appendsTheRecordAsComposedWhenNoSnapshotWasKept() {
    FinishedTask record =
        FinishedTask.of(
            "ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build(), 1L);
    when(finished.compose("ABC-1")).thenReturn(Optional.of(record));
    when(stamps.stamp(record)).thenReturn(record);
    when(artifacts.keep(record)).thenReturn(Optional.empty());

    new DoneCapability(retirement, finished, artifacts, folders, stamps).run("ABC-1");

    verify(finished).append(record);
  }

  @Test
  @Tag("scenario:refine/a-finished-task-names-its-briefs")
  void keepsAndAppendsTheRecordWithItsStamp() {
    FinishedTask record =
        FinishedTask.of(
            "ABC-1", TaskStateBuilder.of("proj", "/wt", TaskStatus.APPROVED).build(), 1L);
    FinishedTask stamped =
        record.withStamp(new FinishedTask.Stamp(Map.of("master", "3f2a9c1b0d4e"), null));
    when(finished.compose("ABC-1")).thenReturn(Optional.of(record));
    when(stamps.stamp(record)).thenReturn(stamped);
    when(artifacts.keep(stamped)).thenReturn(Optional.empty());

    new DoneCapability(retirement, finished, artifacts, folders, stamps).run("ABC-1");

    verify(finished).append(stamped);
  }
}
