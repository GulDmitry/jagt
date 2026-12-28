package dev.jagt.orchestrator.job.review;

import static dev.jagt.orchestrator.job.TestConflictedTaskBuilder.conflictedTask;
import static dev.jagt.orchestrator.job.TestPollingTaskBuilder.pollingTask;
import static dev.jagt.orchestrator.job.TestRolesRootBuilder.rolesRoot;
import static dev.jagt.orchestrator.job.TestYourMoveTaskBuilder.yourMoveTask;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.flow.role.Points;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.testing.FakeClock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.stream.Collectors;

record JobStageModel(Path root, Path sessionLog) {

  static JobStageModel staged(JobStartModel start) {
    try {
      Path root = Files.createTempDirectory("jagt-jobs");
      Path sessionLog = Files.createFile(root.resolve("session.log"));
      Files.setLastModifiedTime(sessionLog, FileTime.fromMillis(0));
      Files.writeString(root.resolve("jagt.yml"), config(root));
      rolesRoot().withRoot(root).build();
      Files.createDirectories(root.resolve("wt1"));
      Files.createDirectories(root.resolve("wt2"));
      Files.createDirectories(root.resolve("wt4"));
      Files.createDirectories(root.resolve("wt5"));
      Files.createDirectories(root.resolve("wt3"));
      Files.createDirectories(root.resolve(".fake"));
      Files.copy(
          Path.of("../../roles/master/brief.md.dist"), root.resolve("roles/master/brief.md.dist"));
      return new JobStageModel(root, sessionLog);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot stage the world of " + start, e);
    }
  }

  void seed(StateService state, FakeClock clock, JobStartModel start) {
    state.putTask(
        "ABC-1",
        pollingTask()
            .withStatus(start.polling())
            .withWorktree(root.resolve("wt1").toString())
            .withMrCreatedAt(clock.millis() - Duration.ofMinutes(start.ageMinutes()).toMillis())
            .build());
    state.putTask(
        "ABC-2",
        yourMoveTask()
            .withStatus(start.waiting())
            .withWorktree(root.resolve("wt2").toString())
            .build());
    state.putTask("ABC-3", conflictedTask().withWorktree(root.resolve("wt3").toString()).build());
    state.putTask("ABC-4", yourMoveTask().withWorktree(root.resolve("wt4").toString()).build());
    state.putTask(
        "ABC-5",
        TaskStateBuilder.of("proj", root.resolve("wt5").toString(), TaskStatus.REVIEW_PENDING)
            .standing(sb -> sb.lastActiveAt(2_000L))
            .build());
  }

  private static String config(Path root) {
    String routes =
        Points.builtIn().stream()
            .map(Point::id)
            .map(id ->
                "      " + id + ": [ { channel: fake, title: \"{title}\", text: \"{body}\" } ]")
            .collect(Collectors.joining("\n"));
    return "orchestrator:\n"
        + "  autoReview: { enabled: true }\n"
        + "  roles:\n"
        + "    master: { mode: judge, mine: [] }\n"
        + "  projects:\n"
        + "    proj: { path: "
        + root
        + ", baseBranch: origin/main }\n"
        + "  notifications:\n"
        + "    channels:\n"
        + "      fake: { kind: fake }\n"
        + "    points:\n"
        + routes
        + "\n";
  }
}
