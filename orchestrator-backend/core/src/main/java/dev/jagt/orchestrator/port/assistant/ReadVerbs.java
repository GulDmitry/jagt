package dev.jagt.orchestrator.port.assistant;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The one table of what a read may run: a program, its subcommand and the options each may take. A
 * word no row names is refused; no driver keeps a row of its own.
 */
public final class ReadVerbs {

  /** The subcommand of a program that has none. */
  public static final String NONE = "";

  private static final Set<String> DIFF_FORMAT =
      Set.of(
          "-p",
          "--patch",
          "-s",
          "--no-patch",
          "-U",
          "--unified",
          "--stat",
          "--numstat",
          "--shortstat",
          "--name-only",
          "--name-status",
          "--summary",
          "--raw",
          "-w",
          "--ignore-all-space",
          "-b",
          "--ignore-space-change",
          "--ignore-blank-lines",
          "-M",
          "--find-renames",
          "--no-renames",
          "--diff-filter",
          "--word-diff",
          "--color",
          "--no-color",
          "-W",
          "--function-context",
          "--minimal",
          "--patience",
          "--histogram",
          "--relative",
          "--abbrev",
          "--full-index",
          "--output-indicator-new",
          "--output-indicator-old",
          "--output-indicator-context",
          "--no-ext-diff",
          "--no-textconv");

  private static final Set<String> HISTORY =
      Set.of(
          "--oneline",
          "-n",
          "--max-count",
          "--skip",
          "--since",
          "--after",
          "--until",
          "--before",
          "--author",
          "--committer",
          "--grep",
          "-i",
          "--regexp-ignore-case",
          "--all-match",
          "--format",
          "--pretty",
          "--graph",
          "--decorate",
          "--no-decorate",
          "--merges",
          "--no-merges",
          "--first-parent",
          "--reverse",
          "--all",
          "--follow",
          "-S",
          "-G",
          "--abbrev-commit",
          "--date",
          "--left-right",
          "--cherry-pick",
          "--ancestry-path",
          "--topo-order",
          "--date-order",
          "--boundary");

  private static final Set<String> DIFF_ONLY =
      Set.of("--cached", "--staged", "--merge-base", "--exit-code", "--quiet");
  private static final Set<String> GIT_VALUED =
      Set.of("-U", "-n", "-L", "-M", "-S", "-G", "-u", "-C");
  private static final Set<String> STATUS =
      Set.of(
          "-s",
          "--short",
          "-b",
          "--branch",
          "--porcelain",
          "--long",
          "-u",
          "--untracked-files",
          "--ignored",
          "-z");
  private static final Set<String> BLAME =
      Set.of(
          "-L",
          "-w",
          "-M",
          "-C",
          "-e",
          "--show-email",
          "-s",
          "-l",
          "-p",
          "--porcelain",
          "--line-porcelain",
          "--date",
          "-n",
          "--show-number",
          "-f",
          "--show-name",
          "--root",
          "--no-ext-diff",
          "--no-textconv");
  private static final Set<String> MERGE_BASE =
      Set.of("--is-ancestor", "--fork-point", "--all", "--octopus", "--independent");
  private static final Set<String> REV_PARSE =
      Set.of(
          "--abbrev-ref",
          "--short",
          "--verify",
          "-q",
          "--quiet",
          "--show-toplevel",
          "--symbolic-full-name",
          "--show-prefix",
          "--is-inside-work-tree");
  private static final Set<String> LS_FILES =
      Set.of(
          "-c",
          "--cached",
          "-m",
          "--modified",
          "-o",
          "--others",
          "-d",
          "--deleted",
          "-s",
          "--stage",
          "-u",
          "--unmerged",
          "--exclude-standard",
          "-z",
          "--full-name",
          "--error-unmatch");
  private static final Set<String> LS_TREE =
      Set.of(
          "-r",
          "-t",
          "-d",
          "-l",
          "--long",
          "--name-only",
          "--name-status",
          "--full-name",
          "--full-tree",
          "-z",
          "--abbrev");
  private static final Set<String> CAT_FILE = Set.of("-t", "-s", "-e", "-p");

  private static final Map<String, Map<String, Verb>> TABLE = table();

  private ReadVerbs() {}

  /** Every program a read may start with: a driver's coarse allow, nothing finer. */
  public static Set<String> programs() {
    return TABLE.keySet();
  }

  public static boolean takesSubcommand(String program) {
    Map<String, Verb> rows = TABLE.get(program);
    return rows != null && !rows.containsKey(NONE);
  }

  public static Set<String> subcommands(String program) {
    return TABLE.getOrDefault(program, Map.of()).keySet();
  }

  public static Optional<Verb> verb(String program, String subcommand) {
    return Optional.ofNullable(TABLE.getOrDefault(program, Map.of()).get(subcommand));
  }

  private static Map<String, Map<String, Verb>> table() {
    Map<String, Verb> git = new LinkedHashMap<>();
    git.put("diff", gitVerb(union(DIFF_FORMAT, DIFF_ONLY), true, false));
    git.put("log", gitVerb(union(DIFF_FORMAT, HISTORY), true, true));
    git.put("show", gitVerb(union(DIFF_FORMAT, HISTORY), true, true));
    git.put("status", gitVerb(STATUS, false, false));
    git.put("blame", gitVerb(BLAME, true, false));
    git.put("merge-base", gitVerb(MERGE_BASE, false, false));
    git.put("rev-parse", gitVerb(REV_PARSE, false, false));
    git.put("ls-files", gitVerb(LS_FILES, false, false));
    git.put("ls-tree", gitVerb(LS_TREE, false, false));
    git.put("cat-file", gitVerb(CAT_FILE, false, false));
    Map<String, Map<String, Verb>> rows = new LinkedHashMap<>();
    rows.put("git", Map.copyOf(git));
    rows.put(
        "grep",
        single(
            "-n -i -r -R -l -L -c -v -w -x -E -F -H -h -o -q -s -e -A -B -C -m --include --exclude"
                + " --color --max-count --line-number --ignore-case --recursive"));
    rows.put(
        "rg",
        single(
            "-n -i -l -c -v -w -F -e -g -t -A -B -C -H -m -S --glob --type --files --no-heading"
                + " --hidden --max-count --smart-case --line-number --ignore-case"
                + " --files-with-matches --count"));
    rows.put("cat", single("-n -b -s"));
    rows.put("head", single("-n -c -q -v"));
    rows.put("tail", single("-n -c -q -v"));
    rows.put("ls", single("-l -a -1 -R -h -d -t -r -S"));
    rows.put("wc", single("-l -w -c -m"));
    rows.put(
        "find",
        single(
            "-name -iname -type -maxdepth -mindepth -path -ipath -size -mtime -newer -empty -print"
                + " -not -prune"));
    return Map.copyOf(rows);
  }

  private static Verb gitVerb(Set<String> options, boolean runsProgram, boolean takesCount) {
    return new Verb(options, GIT_VALUED, runsProgram, takesCount);
  }

  private static Map<String, Verb> single(String options) {
    return Map.of(NONE, new Verb(Set.of(options.split(" ")), Set.of(), false, false));
  }

  private static Set<String> union(Set<String> first, Set<String> second) {
    return Stream.concat(first.stream(), second.stream()).collect(Collectors.toUnmodifiableSet());
  }

  /**
   * One row. A repository's config may name a program for a diff or a text conversion, so a row
   * with {@code runsConfiguredProgram} runs only with both {@code --no-ext-diff --no-textconv}.
   */
  public record Verb(
      Set<String> options,
      Set<String> valuedShort,
      boolean runsConfiguredProgram,
      boolean takesCount) {}
}
