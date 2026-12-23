package dev.jagt.orchestrator.prompteval;

import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public record TestFourTasksBuilder() {

  public static TestFourTasksBuilder fourTasks() {
    return new TestFourTasksBuilder();
  }

  public Map<String, TaskState> build(Path workspace) {
    return Map.of(
        "ABC-23",
        TaskStateBuilder.of("shop", workspace.resolve("ABC-23").toString(), TaskStatus.PLAN_PENDING)
            .ticket(tb -> tb.alias("a4").title("Search ignores accented letters"))
            .build(),
        "ABC-42",
        TaskStateBuilder.of(
                "shop", workspace.resolve("ABC-42").toString(), TaskStatus.REVIEW_PENDING)
            .repos(
                List.of(
                    TaskRepo.of("shop", workspace.resolve("ABC-42").toString())
                        .withMrUrl("https://example.invalid/shop/merge_requests/1")))
            .ticket(tb -> tb.alias("a1").title("Login form rejects a valid e-mail"))
            .build(),
        "ABC-7",
        TaskStateBuilder.of("shop", workspace.resolve("ABC-7").toString(), TaskStatus.CI_POLLING)
            .repos(
                List.of(
                    TaskRepo.of("shop", workspace.resolve("ABC-7").toString())
                        .withMrUrl("https://example.invalid/shop/merge_requests/2")))
            .ticket(tb -> tb.alias("a2").title("Cart total ignores the discount"))
            .build(),
        "ABC-15",
        TaskStateBuilder.of("shop", workspace.resolve("ABC-15").toString(), TaskStatus.DEPLOYED)
            .repos(
                List.of(
                    TaskRepo.of("shop", workspace.resolve("ABC-15").toString())
                        .withMrUrl("https://example.invalid/shop/merge_requests/3")))
            .ticket(tb -> tb.alias("a3").title("Checkout times out on a slow network"))
            .work(wb ->
                wb.deployment(
                    new Deployment(
                        1,
                        List.of(Deployment.Target.of("shop", "dev").withMerge("c0ffee1")),
                        1,
                        null)))
            .build());
  }
}
