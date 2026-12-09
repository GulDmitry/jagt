package dev.jagt.orchestrator.protocol.message;

import static dev.jagt.orchestrator.protocol.WireValues.absent;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.Schema.Need;
import dev.jagt.orchestrator.protocol.Violation;
import java.util.List;
import java.util.Locale;

/** Opening a task's worktree for a human to look at, as a project or as a snapshot diff. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CodeOpen(String taskId, String mode) implements Message {

  public static final List<String> MODES = List.of("diff", "project");

  public static final Schema SCHEMA =
      Schema.of(
              "Open a task in the configured editor: mode 'project' (default) the worktree, its"
                  + " uncommitted changes the live diff vs base; 'diff' a STATIC snapshot diff vs"
                  + " base, re-run to update.")
          .text("taskId", "Task id or alias; your own task when left out.")
          .choice("mode", MODES, Need.OPTIONAL, "Default: project.");

  public CodeOpen {
    taskId = absent(taskId);
    mode = absent(mode);
  }

  public boolean diff() {
    return mode != null && "diff".equals(mode.strip().toLowerCase(Locale.ROOT));
  }

  @Override
  public List<Violation> violations(MessageContext context) {
    return mode != null && !MODES.contains(mode.strip().toLowerCase(Locale.ROOT))
        ? List.of(new Violation("mode", "one of " + MODES + ", or left out"))
        : List.of();
  }
}
