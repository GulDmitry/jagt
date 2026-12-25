package dev.jagt.orchestrator.guard.check;

import dev.jagt.orchestrator.guard.shell.Invocation;
import dev.jagt.orchestrator.guard.shell.ShellScript;
import dev.jagt.orchestrator.guard.shell.Statement;
import dev.jagt.orchestrator.guard.write.GitWrites;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Refuses a Bash call that deletes a path under {@code openspec/changes}: a change directory leaves
 * only by {@code openspec archive <change>}, so an unfolded delta cannot be lost.
 */
public final class NoChangeDirDelete implements CommandCheck {

  private static final Pattern CHANGES = Pattern.compile("(^|.*/)openspec/changes");
  private static final Pattern ONE_CHANGE = Pattern.compile("(^|.*/)openspec/changes/[^/]+");
  private static final String GIT = "git";
  private static final String REASON =
      "Refused: this deletes a path under openspec/changes; a change dir leaves only by `openspec"
          + " archive <change>`.";

  private boolean inChanges;
  private boolean inChange;

  @Override
  public Verdict judge(String input) {
    inChanges = false;
    inChange = false;
    for (Statement statement : ShellScript.read(input)) {
      Invocation invocation = Invocation.of(statement);
      if (changesDirectory(invocation)) {
        continue;
      }
      if (deletions(invocation).stream().anyMatch(this::underChanges)) {
        return Verdict.refuse(REASON);
      }
    }
    return Verdict.pass();
  }

  private boolean changesDirectory(Invocation invocation) {
    if (!Set.of("cd", "pushd").contains(invocation.program())) {
      return false;
    }
    invocation.operands().stream().findFirst().ifPresent(this::enter);
    return true;
  }

  private void enter(String target) {
    String path = stripSlashes(target);
    inChanges = CHANGES.matcher(path).matches();
    inChange = !inChanges && ONE_CHANGE.matcher(path).matches();
  }

  private static List<String> deletions(Invocation invocation) {
    String program = invocation.program();
    if (Set.of("rm", "rmdir").contains(program)) {
      return invocation.operands();
    }
    if (GIT.equals(program)) {
      return gitRemovals(invocation.args());
    }
    return "find".equals(program) ? findDeletions(invocation) : List.of();
  }

  private static List<String> findDeletions(Invocation invocation) {
    return invocation.args().contains("-delete")
        ? invocation.operands().stream().filter(arg -> arg.contains("openspec/changes")).toList()
        : List.of();
  }

  private static List<String> gitRemovals(List<String> args) {
    int at = GitWrites.subcommandAt(args);
    boolean removes = at < args.size() && "rm".equals(args.get(at));
    return removes
        ? args.subList(at + 1, args.size()).stream().filter(arg -> !arg.startsWith("-")).toList()
        : List.of();
  }

  private boolean underChanges(String target) {
    String path = stripSlashes(target);
    boolean inside = path.matches("(^|.*/)openspec/changes(/.*)?");
    boolean relative = !path.startsWith("/");
    boolean escapes = "..".equals(path) || path.startsWith("../");
    boolean belowChanges = inChanges && relative && !escapes;
    return inside || belowChanges || (inChange && relative);
  }

  private static String stripSlashes(String path) {
    return path.replaceAll("/+$", "");
  }
}
