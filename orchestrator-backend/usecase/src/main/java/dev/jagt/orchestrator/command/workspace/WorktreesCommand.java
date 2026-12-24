package dev.jagt.orchestrator.command.workspace;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.service.git.Orphan;
import dev.jagt.orchestrator.service.git.OrphanScan;
import dev.jagt.orchestrator.service.git.WorktreeOrphans;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WorktreesCommand implements GlobalCommand {

  private static final String DELETE = "delete";

  private final OrphanScan orphanScan;
  private final WorktreeOrphans worktreeOrphans;

  @Override
  public String id() {
    return "worktrees";
  }

  @Override
  public int rank() {
    return 165;
  }

  @Override
  public String hint() {
    return "worktree directories no task owns, what each holds, and the verb that deletes it";
  }

  @Override
  public List<String> usage() {
    return List.of("worktrees", "worktrees delete <name>");
  }

  @Override
  public boolean report() {
    return true;
  }

  @Override
  public String run(String tail) {
    String line = tail.strip();
    if (!DELETE.equals(line) && !line.startsWith(DELETE + " ")) {
      return render(orphanScan.scan());
    }
    String name = line.substring(DELETE.length()).strip();
    if (name.isEmpty()) {
      throw new IllegalArgumentException("usage: worktrees delete <name> — `worktrees` lists them");
    }
    return worktreeOrphans.delete(name);
  }

  static String render(List<Orphan> orphans) {
    if (orphans.isEmpty()) {
      return "no orphaned worktree: every directory jagt cut belongs to a task.";
    }
    List<String> lines = new ArrayList<>();
    lines.add("orphaned worktrees (each may hold uncommitted work):");
    for (Orphan orphan : orphans) {
      lines.add(
          "  %-24s %-12s %2d copied secret file(s)   worktrees delete %s"
              .formatted(orphan.name(), orphan.projectKey(), orphan.secretFiles(), orphan.name()));
    }
    return String.join("\n", lines);
  }
}
