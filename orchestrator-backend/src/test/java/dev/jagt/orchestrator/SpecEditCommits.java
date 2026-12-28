package dev.jagt.orchestrator;

import dev.jagt.orchestrator.FixedBugCommits.Commit;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class SpecEditCommits {

  private static final Path EXCEPTIONS = Path.of("src/test/resources/spec-edit-exceptions.txt");
  private static final Pattern SPEC = Pattern.compile("^openspec/specs/[^/]+/spec\\.md$");
  private static final String ARCHIVED = "openspec/changes/archive/";
  private static final Pattern PURPOSE = Pattern.compile("(?ms)^## Purpose[ \\t]*$.*?(?=^## )");

  private static final Pattern BLANK_LINES = Pattern.compile("(?m)^[ \\t]*\\R");

  private SpecEditCommits() {}

  public static List<String> defects() {
    List<Commit> commits = FixedBugCommits.sinceLastRelease();
    Set<String> excepted = CommitExceptions.shas(EXCEPTIONS);
    Set<String> inRange = commits.stream().map(Commit::sha).collect(Collectors.toSet());
    return Stream.concat(
            commits.stream()
                .filter(commit -> !excepted.contains(commit.sha()))
                .flatMap(commit -> defects(commit, SpecEditCommits::purposeOnly).stream()),
            excepted.stream()
                .filter(sha -> !inRange.contains(sha))
                .map(sha ->
                    sha.substring(0, 9)
                        + " is excepted but left the release range: delete its row"))
        .toList();
  }

  static List<String> defects(Commit commit, BiPredicate<String, String> purposeOnly) {
    if (commit.files().stream().anyMatch(file -> file.startsWith(ARCHIVED))) {
      return List.of();
    }
    return commit.files().stream()
        .filter(file -> SPEC.matcher(file).matches())
        .filter(file -> !purposeOnly.test(commit.sha(), file))
        .map(file ->
            commit.sha().substring(0, 9)
                + " edits "
                + file
                + " with no archived change in the commit")
        .toList();
  }

  static boolean onlyPurposeOrBlankLinesDiffer(String before, String after) {
    return !before.isEmpty() && !after.isEmpty() && comparable(before).equals(comparable(after));
  }

  private static String comparable(String spec) {
    return BLANK_LINES.matcher(PURPOSE.matcher(spec).replaceFirst("")).replaceAll("");
  }

  private static boolean purposeOnly(String sha, String file) {
    return onlyPurposeOrBlankLinesDiffer(contentAt(sha + "^", file), contentAt(sha, file));
  }

  private static String contentAt(String revision, String file) {
    return RepositoryGit.output("ls-tree", "--name-only", revision, "--", file).isBlank()
        ? ""
        : RepositoryGit.output("show", revision + ":" + file);
  }
}
