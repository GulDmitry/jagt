package dev.jagt.orchestrator.e2e;

import dev.jagt.orchestrator.service.TaskProvisioning;
import java.io.IOException;
import java.nio.file.Path;
import lombok.Getter;
import org.springframework.context.ApplicationContext;

@Getter
public final class LifecycleWorldModel {

  static final String TASK = "ABC-7";

  private final TaskProvisioning provisioning;
  private final FlowHarness flow;

  LifecycleWorldModel(ApplicationContext context, Path workspace, int port) {
    provisioning = context.getBean(TaskProvisioning.class);
    flow = FlowHarness.forTask(context, workspace, TASK, port);
  }

  void writesOneProject() throws IOException {
    ConfigWorldModel.writeConfig(flow.paths().configFile(), flow.paths().repo(), "shared", false);
  }

  void leavesNothingBehind() {
    flow.leaveNothingBehind();
  }
}
