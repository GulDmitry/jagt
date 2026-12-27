package dev.jagt.orchestrator.notify.template.sphere;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import java.util.Optional;

/** The placeholders about the task's requests. */
final class RequestSphere {

  private RequestSphere() {}

  static void declare(Declarations declarations, CodeHost codeHost) {
    declarations.fact(
        "request",
        Sphere.REQUEST,
        task -> task.placement().requests().stream().findFirst().orElse(""));
    declarations.fact(
        "requests", Sphere.REQUEST, task -> String.join("\n", task.placement().requests()));
    declarations.add("requestTitle", Sphere.REQUEST, subject -> titleOf(codeHost, subject));
  }

  private static Optional<String> titleOf(CodeHost codeHost, PointSubject subject) {
    Optional<TaskState> task = subject.task();
    Optional<String> url = task.flatMap(state -> state.placement().requests().stream().findFirst());
    if (url.isEmpty()) {
      return Optional.of("");
    }
    String project = task.get().project();
    if (project == null) {
      return Optional.empty();
    }
    Reading<String> title = codeHost.requestTitle(project, url.get());
    return title instanceof Reading.Read<String> read
        ? Optional.of(read.value().strip())
        : Optional.empty();
  }
}
