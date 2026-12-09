package dev.jagt.orchestrator.protocol.message;

import static dev.jagt.orchestrator.protocol.WireValues.absent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.protocol.Violation;
import java.util.Arrays;
import java.util.List;

/** One verb of the board pressed on one task, with the project or the line some verbs take. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TaskPress(String taskId, String verb, String project, String line)
    implements Message {

  private static final List<String> VERBS =
      Arrays.stream(TaskAction.values()).map(TaskAction::id).toList();

  public static Schema schema(String description) {
    return Schema.of(description)
        .field("taskId", "string", Need.REQUIRED, "Task id or its short alias (p1, s2, …).")
        .choice("verb", VERBS, Need.REQUIRED, null)
        .text("project", "The project an `add-repo` or `remove-repo` names; otherwise left out.")
        .text("line", "The one line `run` types into the session; otherwise left out.");
  }

  public TaskPress {
    taskId = absent(taskId);
    verb = absent(verb);
    project = absent(project);
    line = absent(line);
  }

  @Override
  public List<Violation> violations(MessageContext context) {
    if (taskId == null) {
      return List.of(new Violation("taskId", "required: the task to act on"));
    }
    return verb == null || TaskAction.byId(verb).isEmpty()
        ? List.of(new Violation("verb", "one of " + VERBS))
        : List.of();
  }
}
