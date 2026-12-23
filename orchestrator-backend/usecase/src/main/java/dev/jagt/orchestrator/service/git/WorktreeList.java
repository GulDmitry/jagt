package dev.jagt.orchestrator.service.git;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The worktrees {@code git worktree list --porcelain} names, each with the branch it has checked
 * out.
 */
public record WorktreeList(List<Entry> entries) {

  private static final String WORKTREE = "worktree ";
  private static final String BRANCH = "branch refs/heads/";

  public WorktreeList {
    entries = List.copyOf(entries);
  }

  public static WorktreeList parse(String porcelain) {
    List<Entry> parsed = new ArrayList<>();
    Path path = null;
    String branch = "";
    for (String line : porcelain.lines().map(String::strip).toList()) {
      if (line.startsWith(WORKTREE)) {
        if (path != null) {
          parsed.add(new Entry(path, branch));
        }
        path = Path.of(line.substring(WORKTREE.length()));
        branch = "";
      } else if (line.startsWith(BRANCH)) {
        branch = line.substring(BRANCH.length());
      }
    }
    if (path != null) {
      parsed.add(new Entry(path, branch));
    }
    return new WorktreeList(parsed);
  }

  public List<Path> paths() {
    return entries.stream().map(Entry::path).toList();
  }

  public Optional<Path> checkoutOf(String branch) {
    return entries.stream()
        .filter(entry -> entry.branch().equals(branch))
        .map(Entry::path)
        .findFirst();
  }

  /** One worktree; {@code branch} is empty when it has none checked out. */
  public record Entry(Path path, String branch) {}
}
