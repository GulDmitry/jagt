package dev.jagt.orchestrator.capability.done;

import static dev.jagt.orchestrator.capability.done.TestSpentTaskBuilder.spentTask;
import static dev.jagt.orchestrator.service.TestConfigServiceBuilder.configService;
import static dev.jagt.orchestrator.service.TestOrchestratorPathsBuilder.orchestratorPaths;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.capability.done.FinishedArtifacts.Kept;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.FinishedTask;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.usage.AgentSpend;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class FinishedArtifactsTest {
  @TempDir private Path root;

  private OrchestratorPaths paths;
  private StateService state;
  private ConfigService config;
  private Path worktree;
  private TaskState task;
  private FinishedArtifacts artifacts;

  @BeforeEach
  void finishedTaskWithAnEmptyWorktree() throws Exception {
    paths = orchestratorPaths().withRoot(root).build();
    state = stateService().withRoot(root).build();
    config = configService().withRoot(root).build(mock());
    worktree = root.resolve("ABC-42-proj");
    Files.createDirectories(worktree);
    task =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.APPROVED)
            .ticket(tb -> tb.alias("a1").title("a thing"))
            .build();
    state.putTask("ABC-42", task);
    Clock clock = Clock.fixed(Instant.parse("2026-10-28T10:15:30Z"), ZoneOffset.UTC);
    artifacts =
        new FinishedArtifacts(
            state,
            new JsonMapper(),
            new ArchivedTranscripts(config),
            new ArchiveTrimming(paths.layout(), clock, config, mock(Reach.class)));
  }

  @Test
  void keepsTheDocumentsAndTheRecordOfFinishedTaskWhereHumanCanStillReadThem() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");
    Files.writeString(worktree.resolve("plan.md"), "the plan");
    Files.writeString(worktree.resolve("review_replies.md"), "the replies");
    TaskState spent =
        TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.APPROVED)
            .ticket(tb -> tb.alias("a1").title("a thing"))
            .gate(gb ->
                gb.metered(
                    new dev.jagt.orchestrator.task.usage.Metered(
                        TokenUsage.ofCall(10, 0, 10, 0.5),
                        new AgentSpend(
                            TokenUsage.ofCall(30, 5, 20, 2.0), Map.of("/logs/a.jsonl", 9L)))))
            .build();
    state.putTask("ABC-42", spent);

    artifacts.keep(FinishedTask.of("ABC-42", spent, 1L));

    Path kept = root.resolve("archive/261028-101530-ABC-42");
    assertThat(kept.resolve("plan.md")).hasContent("the plan");
    assertThat(kept.resolve("review_replies.md")).hasContent("the replies");
    assertThat(Files.readString(kept.resolve("finished.json")))
        .contains("\"id\"")
        .contains("ABC-42")
        .contains("\"usage\"")
        .contains("\"agentUsage\"")
        .contains("/logs/a.jsonl");
  }

  @Test
  void keepsEveryRolesReportAndTheFlowEvidenceOfFinishedTask() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");
    Files.writeString(worktree.resolve("acceptance-report.md"), "the verdict");
    Files.writeString(worktree.resolve("security-report.md"), "the findings");
    Files.createDirectories(worktree.resolve("acceptance"));
    Files.writeString(worktree.resolve("acceptance/report.json"), "{}");
    TaskState spent = TaskStateBuilder.of("proj", worktree.toString(), TaskStatus.APPROVED).build();
    state.putTask("ABC-42", spent);

    artifacts.keep(FinishedTask.of("ABC-42", spent, 1L));

    Path kept = root.resolve("archive/261028-101530-ABC-42");
    assertThat(kept.resolve("acceptance-report.md")).hasContent("the verdict");
    assertThat(kept.resolve("security-report.md")).hasContent("the findings");
    assertThat(kept.resolve("acceptance/report.json")).hasContent("{}");
  }

  @Test
  void keepsTheRecordOfTaskThatLeftNoDocumentBehind() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");

    artifacts.keep(FinishedTask.of("ABC-42", task, 1L));

    Path kept = root.resolve("archive/261028-101530-ABC-42");
    assertThat(kept.resolve("finished.json")).exists();
    assertThat(kept.resolve("plan.md")).doesNotExist();
  }

  @Test
  void namesTheSnapshotItKept() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");

    var kept = artifacts.keep(FinishedTask.of("ABC-42", task, 1L));

    assertThat(kept.map(Kept::snapshot)).contains(root.resolve("archive/261028-101530-ABC-42"));
  }

  @Test
  void keepsLineNamingDocumentPastTheSizeLimitInsteadOfTheDocument() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");
    Files.write(worktree.resolve("plan.md"), new byte[10 * 1024 * 1024 + 1]);

    artifacts.keep(FinishedTask.of("ABC-42", task, 1L));

    Path kept = root.resolve("archive/261028-101530-ABC-42");
    assertThat(kept.resolve("plan.md")).doesNotExist();
    assertThat(kept.resolve("plan.md.not-kept"))
        .hasContent("plan.md was 10485761 bytes, past the 10485760 kept");
  }

  @Test
  void keepsDocumentExactlyAsLargeAsTheSizeLimit() throws Exception {
    try (RandomAccessFile plan = new RandomAccessFile(worktree.resolve("plan.md").toFile(), "rw")) {
      plan.setLength(10L * 1024 * 1024);
    }
    Files.writeString(
        root.resolve("jagt.yml"), "orchestrator:\n  archive:\n    maxMegabytes: 50\n");

    artifacts.keep(FinishedTask.of("ABC-42", task, 1L));

    Path kept = root.resolve("archive/261028-101530-ABC-42");
    assertThat(kept.resolve("plan.md")).hasSize(10L * 1024 * 1024);
    assertThat(kept.resolve("plan.md.not-kept")).doesNotExist();
  }

  @Test
  void keepsEverySnapshotOfTaskDoneTwiceTheSameDay() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");
    Files.writeString(worktree.resolve("plan.md"), "the first plan");
    Clock morning = Clock.fixed(Instant.parse("2026-10-28T09:00:00Z"), ZoneOffset.UTC);
    Clock afternoon = Clock.fixed(Instant.parse("2026-10-28T15:00:00Z"), ZoneOffset.UTC);
    new FinishedArtifacts(
            state,
            new JsonMapper(),
            new ArchivedTranscripts(config),
            new ArchiveTrimming(paths.layout(), morning, config, mock(Reach.class)))
        .keep(FinishedTask.of("ABC-42", task, 1L));
    Files.writeString(worktree.resolve("plan.md"), "the second plan");

    new FinishedArtifacts(
            state,
            new JsonMapper(),
            new ArchivedTranscripts(config),
            new ArchiveTrimming(paths.layout(), afternoon, config, mock(Reach.class)))
        .keep(FinishedTask.of("ABC-42", task, 2L));

    assertThat(root.resolve("archive/261028-090000-ABC-42/plan.md")).hasContent("the first plan");
    assertThat(root.resolve("archive/261028-150000-ABC-42/plan.md")).hasContent("the second plan");
  }

  @Test
  void dropsTheOldestSnapshotAndKeepsTheNewestOncePastTheByteBudget() throws Exception {
    Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  archive:\n    maxMegabytes: 1\n");
    Files.createDirectories(root.resolve("archive/260101-000000-ABC-1"));
    Files.write(root.resolve("archive/260101-000000-ABC-1/plan.md"), new byte[700 * 1024]);
    Files.write(worktree.resolve("plan.md"), new byte[700 * 1024]);

    artifacts.keep(FinishedTask.of("ABC-42", task, 1L));

    assertThat(root.resolve("archive/260101-000000-ABC-1")).doesNotExist();
    assertThat(root.resolve("archive/261028-101530-ABC-42/plan.md")).exists();
  }

  @Nested
  class Unwritten {

    @Test
    void keepsNoSnapshotWhereTheRecordCannotBeWritten() throws Exception {
      Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");
      Files.createDirectories(root.resolve("archive/261028-101530-ABC-42/finished.json"));

      var kept = artifacts.keep(FinishedTask.of("ABC-42", task, 1L));

      assertThat(kept).isEmpty();
    }

    @Test
    void keepsNoSnapshotWhereTheNoteOfDocumentPastTheSizeLimitCannotBeWritten() throws Exception {
      Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");
      Files.write(worktree.resolve("plan.md"), new byte[10 * 1024 * 1024 + 1]);
      Files.createDirectories(root.resolve("archive/261028-101530-ABC-42/plan.md.not-kept"));

      var kept = artifacts.keep(FinishedTask.of("ABC-42", task, 1L));

      assertThat(kept).isEmpty();
    }
  }

  @Nested
  class SessionLogs {
    private Path log;
    private TaskState spent;

    @BeforeEach
    void taskWithOneSessionLog() throws Exception {
      log = Files.writeString(root.resolve("first.jsonl"), "the first session");
      spent =
          spentTask()
              .withWorktree(worktree.toString())
              .withSessionLogs(Map.of(log.toString(), 9L))
              .build();
      state.putTask("ABC-42", spent);
    }

    @Test
    void copiesTheSessionLogBesideTheSnapshotAndNamesTheCopyWhenRetentionIsSet() throws Exception {
      Files.writeString(
          root.resolve("jagt.yml"), "orchestrator:\n  archive:\n    retentionDays: 30\n");

      var kept = artifacts.keep(FinishedTask.of("ABC-42", spent, 1L));

      Path copy = root.resolve("archive/261028-101530-ABC-42/transcripts/01-first.jsonl");
      assertThat(copy).hasContent("the first session");
      assertThat(kept.orElseThrow().record().transcripts()).containsExactly(copy.toString());
      assertThat(root.resolve("archive/261028-101530-ABC-42/finished.json"))
          .content()
          .contains(copy.toString());
    }

    @Test
    void copiesEverySessionLogOfTaskUnderItsOwnNameWhenRetentionIsSet() throws Exception {
      Files.writeString(
          root.resolve("jagt.yml"), "orchestrator:\n  archive:\n    retentionDays: 30\n");
      Path first = Files.writeString(root.resolve("first.jsonl"), "one");
      Path second = Files.writeString(root.resolve("second.jsonl"), "two");
      TaskState spent =
          spentTask()
              .withWorktree(worktree.toString())
              .withSessionLogs(Map.of(first.toString(), 9L, second.toString(), 4L))
              .build();
      state.putTask("ABC-42", spent);

      var kept = artifacts.keep(FinishedTask.of("ABC-42", spent, 1L));

      assertThat(kept.orElseThrow().record().transcripts())
          .hasSize(2)
          .doesNotHaveDuplicates()
          .allSatisfy(copy -> assertThat(Path.of(copy)).isRegularFile());
    }

    @Test
    void copiesNoSessionLogWhileRetentionIsUnset() throws Exception {
      Files.writeString(root.resolve("jagt.yml"), "orchestrator:\n  projects: {}\n");

      var kept = artifacts.keep(FinishedTask.of("ABC-42", spent, 1L));

      assertThat(root.resolve("archive/261028-101530-ABC-42/transcripts")).doesNotExist();
      assertThat(kept.orElseThrow().record().transcripts()).containsExactly(log.toString());
    }

    @Test
    void dropsAnOlderZipBeforeAnySnapshotOncePastTheByteBudget() throws Exception {
      Files.writeString(
          root.resolve("jagt.yml"), "orchestrator:\n  archive:\n    maxMegabytes: 1\n");
      Files.createDirectories(root.resolve("archive/260101-000000-ABC-1"));
      Files.write(root.resolve("archive/260101-000000-ABC-1/plan.md"), new byte[400 * 1024]);
      Files.write(root.resolve("archive/archive-20250101-0000.zip"), new byte[700 * 1024]);

      artifacts.keep(FinishedTask.of("ABC-42", task, 1L));

      assertThat(root.resolve("archive/archive-20250101-0000.zip")).doesNotExist();
      assertThat(root.resolve("archive/260101-000000-ABC-1/plan.md")).exists();
    }
  }
}
