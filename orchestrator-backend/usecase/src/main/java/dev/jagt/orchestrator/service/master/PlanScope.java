package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.protocol.plan.PlanFiles;
import dev.jagt.orchestrator.task.TaskState;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Which changed files the plan's {@code ## Files} section does not list, as a fact the roles quote
 * beside the diff. A file a {@code side-change:} line names, or an agent file with an {@code
 * agent-file:} line, was owned up to and is not one.
 */
@Component
@RequiredArgsConstructor
public class PlanScope {

  static final int MAX_QUOTED = 30;

  private static final String SIDE_CHANGE = "side-change:";
  private static final String AGENT_FILE = "agent-file:";

  private final RoundFacts facts;
  private final AgentFiles agentFiles;

  /** Blank where nothing is left to say, or git could not name the changed files. */
  public String of(TaskState task) {
    List<String> changed = facts.paths(task).orElse(List.of());
    if (changed.isEmpty()) {
      return "";
    }
    PlanFiles.Read listed = PlanFiles.of(facts.plan(task));
    if (!listed.listed()) {
      return "<plan_scope>\nplan lists no files\n</plan_scope>\n";
    }
    String notes = facts.notes(task);
    List<String> unlisted =
        changed.stream().filter(path -> !listed.covers(path) && !owned(path, notes)).toList();
    if (unlisted.isEmpty()) {
      return "";
    }
    String more =
        unlisted.size() > MAX_QUOTED ? "\nand " + (unlisted.size() - MAX_QUOTED) + " more" : "";
    return "Changed files the plan's `## Files` does not list, and no `side-change:` or"
        + " `agent-file:` line of the notes names; jagt's own read of the plan, advisory:\n"
        + "<plan_scope>\n"
        + unlisted.stream()
            .limit(MAX_QUOTED)
            .map(path -> "- " + path)
            .collect(Collectors.joining("\n"))
        + more
        + "\n</plan_scope>\n";
  }

  private boolean owned(String path, String notes) {
    List<String> lines = notes.lines().map(String::strip).toList();
    return lines.stream().anyMatch(line -> line.startsWith(SIDE_CHANGE) && line.contains(path))
        || (agentFiles.projectAgentFiles().contains(path)
            && lines.stream().anyMatch(line -> line.startsWith(AGENT_FILE)));
  }
}
