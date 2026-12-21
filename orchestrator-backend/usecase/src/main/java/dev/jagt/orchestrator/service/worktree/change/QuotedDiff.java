package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.service.git.Changes;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.service.git.Totals;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One repository's changes as a prompt quotes them: whole, or as git's totals with the whole file
 * diffs, in git's path order, that fit.
 */
record QuotedDiff(String project, Changes changes) {

  private static final String FILE_START = "diff --git ";

  private static final String NEW_FILES = "New files, not in the diff: ";

  static String capped(String lines, int maxLines) {
    List<String> all = lines.lines().toList();
    String kept = all.stream().limit(maxLines).collect(Collectors.joining("\n", "", "\n"));
    return all.size() > maxLines
        ? kept + "... " + (all.size() - maxLines) + " more lines\n"
        : all.isEmpty() ? "(none)\n" : kept;
  }

  /** The parts, whole while they fit one read, else each repository within its share. */
  static String fit(List<Object> parts) {
    String whole =
        parts.stream()
            .map(part -> part instanceof QuotedDiff diff ? diff.whole() : (String) part)
            .collect(Collectors.joining());
    if (whole.length() <= DiffReads.MAX_READ) {
      return whole;
    }
    int share = DiffReads.MAX_READ / parts.size();
    return parts.stream()
        .map(part -> part instanceof QuotedDiff diff ? diff.within(share) : (String) part)
        .collect(Collectors.joining());
  }

  String whole() {
    String patch = changes.patch();
    String glue =
        patch.isEmpty() || patch.endsWith("\n") || changes.untracked().isEmpty() ? "" : "\n";
    return "# " + project + "\n" + patch + glue + newFiles();
  }

  String within(int budget) {
    List<String> files = fileDiffs();
    Totals kept = Totals.NONE;
    Totals total = changes.cut() ? changes.totals() : sum(files);
    String untracked = newFiles();
    String head = "# " + project + ": " + describe(total) + "\n";
    String tail =
        untracked.length() > budget / 4 ? untracked.substring(0, budget / 4) + "...\n" : untracked;
    int room = budget - head.length() - tail.length() - 80;
    StringBuilder quoted = new StringBuilder(head);
    for (String file : files) {
      if (quoted.length() - head.length() + file.length() > room) {
        break;
      }
      quoted.append(file);
      kept = add(kept, sum(List.of(file)));
    }
    if (kept.files() < total.files()) {
      quoted
          .append("omitted: ")
          .append(
              describe(
                  new Totals(
                      total.files() - kept.files(),
                      total.added() - kept.added(),
                      total.removed() - kept.removed())))
          .append('\n');
    }
    return quoted.append(tail).toString();
  }

  private String newFiles() {
    return changes.untracked().isEmpty()
        ? ""
        : NEW_FILES + String.join(", ", changes.untracked()) + "\n";
  }

  private List<String> fileDiffs() {
    List<String> files =
        Arrays.stream(changes.patch().split("(?m)^(?=" + FILE_START + ")"))
            .filter(file -> file.startsWith(FILE_START))
            .map(file -> file.endsWith("\n") ? file : file + "\n")
            .toList();
    return changes.cut() && !files.isEmpty() ? files.subList(0, files.size() - 1) : files;
  }

  private static Totals sum(List<String> files) {
    return files.stream().map(QuotedDiff::totalsOf).reduce(Totals.NONE, QuotedDiff::add);
  }

  private static Totals totalsOf(String file) {
    List<String> lines = file.lines().dropWhile(line -> !line.startsWith("@@")).toList();
    long added = lines.stream().filter(line -> line.startsWith("+")).count();
    long removed = lines.stream().filter(line -> line.startsWith("-")).count();
    return new Totals(1, (int) added, (int) removed);
  }

  private static Totals add(Totals one, Totals other) {
    return new Totals(
        one.files() + other.files(), one.added() + other.added(), one.removed() + other.removed());
  }

  private static String describe(Totals totals) {
    return totals.files() + " files, +" + totals.added() + " -" + totals.removed();
  }
}
