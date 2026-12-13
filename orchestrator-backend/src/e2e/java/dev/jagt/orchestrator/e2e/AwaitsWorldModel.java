package dev.jagt.orchestrator.e2e;

import static org.awaitility.Awaitility.await;

import dev.jagt.orchestrator.job.scheduler.JobScheduler;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.function.Predicate;
import org.springframework.context.ApplicationContext;

final class AwaitsWorldModel {

  private static final Duration FEW_TICKS_DEPLOY = Duration.ofSeconds(55);

  private final ApplicationContext context;
  private final PathsWorldModel paths;
  private final String task;

  AwaitsWorldModel(ApplicationContext context, PathsWorldModel paths, String task) {
    this.context = context;
    this.paths = paths;
    this.task = task;
  }

  static Duration deployCeiling() {
    return FEW_TICKS_DEPLOY;
  }

  void awaitRun(String job) {
    JobsWorldModel.awaitFullRunStartedAfterNow(context.getBean(JobScheduler.class), job);
  }

  String taskContext() throws IOException {
    return Files.readString(paths.worktree().resolve("task_context.md"));
  }

  void awaitMasterStop() {
    awaitRun("verify");
    awaitRun("master-stop");
  }

  void awaitVerificationSentBack() {
    awaitTold("jagt ran this project's verification command and it failed");
    awaitTask(reached -> reached.standing().status() == TaskStatus.IN_PROGRESS);
  }

  TaskState task() {
    return context.getBean(StateService.class).task(task).orElseThrow();
  }

  TaskState awaitTask(Predicate<TaskState> reached) {
    return await()
        .atMost(FEW_TICKS_DEPLOY)
        .pollInterval(Duration.ofMillis(500))
        .until(this::task, reached);
  }

  TaskState settled(MasterModeCase master) {
    awaitTask(reached -> reached.standing().status() == master.expected());
    awaitRun("master-review");
    awaitRun("master-answer");
    return task();
  }

  String awaitReview() throws IOException {
    Path review = paths.worktree().resolve("master-review.md");
    await()
        .atMost(FEW_TICKS_DEPLOY)
        .pollInterval(Duration.ofMillis(500))
        .until(() -> Files.exists(review));
    return Files.readString(review);
  }

  void awaitTold(String line) {
    Path taskContext = paths.worktree().resolve("task_context.md");
    await()
        .atMost(FEW_TICKS_DEPLOY)
        .pollInterval(Duration.ofMillis(500))
        .until(() -> Files.readString(taskContext).contains(line));
  }
}
