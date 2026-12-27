package dev.jagt.orchestrator.notify.template.sphere;

import dev.jagt.orchestrator.task.TaskState;
import org.jspecify.annotations.Nullable;

/** The placeholders about the task's pipeline and tip. */
final class DeploySphere {

  private DeploySphere() {}

  static void declare(Declarations declarations) {
    declarations.fact("pipeline", Sphere.DEPLOY, DeploySphere::pipelineOf);
    declarations.fact("sha", Sphere.DEPLOY, DeploySphere::tip);
  }

  private static @Nullable String pipelineOf(TaskState task) {
    return task.checks().pipelineUrl() == null
        ? task.checks().pipelineStatus()
        : task.checks().pipelineUrl();
  }

  private static @Nullable String tip(TaskState task) {
    return task.checks().checksTip() == null ? task.checks().headTip() : task.checks().checksTip();
  }
}
