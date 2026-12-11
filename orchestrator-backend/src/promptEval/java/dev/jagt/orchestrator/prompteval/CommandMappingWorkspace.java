package dev.jagt.orchestrator.prompteval;

import dev.jagt.orchestrator.eval.EvalPorts;
import dev.jagt.orchestrator.eval.ShippedRoot;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.springframework.test.context.DynamicPropertyRegistry;

final class CommandMappingWorkspace {

  private CommandMappingWorkspace() {}

  static void register(DynamicPropertyRegistry registry, Path workspace) throws IOException {
    int port = EvalPorts.free();
    registry.add("server.port", () -> port);
    registry.add("orchestrator.gate-url", () -> "http://127.0.0.1:" + port + "/api/agent");
    Files.createDirectories(workspace.resolve("root"));
    ShippedRoot.copyInto(workspace.resolve("root"));
    Files.createDirectories(workspace.resolve("shop"));
    Files.writeString(
        workspace.resolve("root/jagt.yml"),
        """
        orchestrator:
          codeHost: replay
          projects:
            shop: { path: "%s", baseBranch: main }
        """
            .formatted(workspace.resolve("shop")));
    registry.add("orchestrator.root", () -> workspace.resolve("root").toString());
    registry.add("orchestrator.config-file", () -> workspace.resolve("root/jagt.yml").toString());
    registry.add("orchestrator.state-file", () -> workspace.resolve("root/state.json").toString());
  }

  static void seedFourTasks(StateService stateService, Path workspace) {
    stateService.putTask(
        "ABC-23",
        TaskStateBuilder.of("shop", workspace.resolve("ABC-23").toString(), TaskStatus.PLAN_PENDING)
            .ticket(tb -> tb.alias("a4").title("Search ignores accented letters"))
            .build());
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of(
                "shop", workspace.resolve("ABC-42").toString(), TaskStatus.REVIEW_PENDING)
            .mrUrl("https://example.invalid/shop/merge_requests/1")
            .ticket(tb -> tb.alias("a1").title("Login form rejects a valid e-mail"))
            .build());
    stateService.putTask(
        "ABC-7",
        TaskStateBuilder.of("shop", workspace.resolve("ABC-7").toString(), TaskStatus.CI_POLLING)
            .mrUrl("https://example.invalid/shop/merge_requests/2")
            .ticket(tb -> tb.alias("a2").title("Cart total ignores the discount"))
            .build());
    stateService.putTask(
        "ABC-15",
        TaskStateBuilder.of("shop", workspace.resolve("ABC-15").toString(), TaskStatus.DEPLOYED)
            .mrUrl("https://example.invalid/shop/merge_requests/3")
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
