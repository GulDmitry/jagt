package dev.jagt.orchestrator;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class FixedBugCommits {

  private static final Path EXCEPTIONS = Path.of("src/test/resources/fixed-bug-exceptions.txt");

  static final List<String> UNCAUGHT_LAYERS =
      List.of(
          "no-scenario",
          "scenario-unpinned",
          "test-faked-seam",
          "fitness-blind",
          "review-missed",
          "eval-missed");

  private static final Pattern UNCAUGHT =
      Pattern.compile("(?m)^Uncaught: (" + String.join("|", UNCAUGHT_LAYERS) + ") — \\S.*$");
  private static final Pattern UNCAUGHT_LINE = Pattern.compile("(?m)^Uncaught: \\S.*$");

  private static final List<String> POSTMORTEM_KEYS = List.of("Written", "Uncaught", "Unseen");
  private static final List<String> INVESTIGATE_KEYS =
      List.of("Kind", "Holds", "Prevents", "Spec", "Class");
  private static final Pattern SPEC_VERDICT =
      Pattern.compile("(?m)^Spec: (gap|weak|broken) openspec/specs/\\S+/spec\\.md#\\S.*$");
  private static final Pattern SPEC_LINE = Pattern.compile("(?m)^Spec: \\S.*$");
  private static final String RECORD = "\u001e";
  private static final String FIELD = "\u001f";
  private static final Pattern DEFECT_FAMILY = Pattern.compile("(?m)^Defect-family: [A-M]$");
  private static final Pattern CASE =
      Pattern.compile("(?m)^Case: (new \\S.*|existing \\S.*|none)$");
  private static final Pattern CASE_EXISTING = Pattern.compile("(?m)^Case: existing \\S.*$");
  private static final Pattern MAIN_CODE =
      Pattern.compile("^(?!.*(?:^|/)build-logic/).*(?:^|/)src/main/");

  private FixedBugCommits() {}

  public static List<String> defects() {
    List<Commit> commits = sinceLastRelease();
    Set<String> excepted = CommitExceptions.shas(EXCEPTIONS);
    Set<String> inRange = commits.stream().map(Commit::sha).collect(Collectors.toSet());
    List<RepeatFixes.Fix> history = RepeatFixes.history();
    return Stream.concat(
            Stream.concat(
                commits.stream()
                    .filter(commit -> !excepted.contains(commit.sha()))
                    .flatMap(commit ->
                        Stream.of(
                            defect(commit),
                            postmortem(commit),
                            investigation(commit),
                            uncaught(commit))),
                history.stream()
                    .filter(fix -> inRange.contains(fix.sha()))
                    .filter(fix -> !excepted.contains(fix.sha()))
                    .map(fix -> RepeatFixes.repeat(fix, history))),
            excepted.stream()
                .filter(sha -> !inRange.contains(sha))
                .map(sha ->
                    sha.substring(0, 9)
                        + " is excepted but left the release range: delete its row"))
        .filter(defect -> !defect.isEmpty())
        .toList();
  }

  static String postmortem(Commit commit) {
    return missing(commit, POSTMORTEM_KEYS);
  }

  static String uncaught(Commit commit) {
    if (!DEFECT_FAMILY.matcher(commit.message()).find()
        || !UNCAUGHT_LINE.matcher(commit.message()).find()
        || UNCAUGHT.matcher(commit.message()).find()) {
      return "";
    }
    return commit.sha().substring(0, 9)
        + " has an Uncaught trailer that does not start with a layer from "
        + UNCAUGHT_LAYERS
        + " and an em dash";
  }

  static String investigation(Commit commit) {
    return Stream.of(missing(commit, INVESTIGATE_KEYS), specVerdict(commit))
        .filter(problem -> !problem.isEmpty())
        .collect(Collectors.joining("; "));
  }

  private static String specVerdict(Commit commit) {
    if (!DEFECT_FAMILY.matcher(commit.message()).find()
        || !SPEC_LINE.matcher(commit.message()).find()
        || SPEC_VERDICT.matcher(commit.message()).find()) {
      return "";
    }
    return commit.sha().substring(0, 9)
        + " has a Spec trailer that is not gap, weak or broken and an openspec requirement link";
  }

  private static String missing(Commit commit, List<String> trailers) {
    if (!DEFECT_FAMILY.matcher(commit.message()).find()) {
      return "";
    }
    return trailers.stream()
        .filter(trailer ->
            !Pattern.compile("(?m)^" + trailer + ": \\S.*$").matcher(commit.message()).find())
        .map(trailer ->
            commit.sha().substring(0, 9) + " carries Defect-family and no " + trailer + " trailer")
        .collect(Collectors.joining("; "));
  }

  static String defect(Commit commit) {
    if (!DEFECT_FAMILY.matcher(commit.message()).find()) {
      return "";
    }
    String sha = commit.sha().substring(0, 9);
    if (!CASE.matcher(commit.message()).find()) {
      return sha + " carries Defect-family and no Case trailer";
    }
    boolean touchesMain = commit.files().stream().anyMatch(file -> MAIN_CODE.matcher(file).find());
    boolean touchesSpec = commit.files().stream().anyMatch(file -> file.startsWith("openspec/"));
    if (touchesMain && !touchesSpec && !CASE_EXISTING.matcher(commit.message()).find()) {
      return sha + " fixes main code with no openspec file and no Case: existing";
    }
    return "";
  }

  static List<Commit> parse(String log) {
    return Arrays.stream(log.split(RECORD))
        .filter(record -> !record.isBlank())
        .map(record -> record.split(FIELD, 3))
        .map(parts ->
            new Commit(
                parts[0].strip(),
                parts[1],
                parts[2].lines().map(String::strip).filter(line -> !line.isEmpty()).toList()))
        .toList();
  }

  static List<Commit> sinceLastRelease() {
    String release =
        RepositoryGit.output("describe", "--tags", "--abbrev=0", "--match", "v*", "HEAD").strip();
    return parse(
        RepositoryGit.output(
            "log",
            release + "..HEAD",
            "--name-only",
            "--format=" + RECORD + "%H" + FIELD + "%B" + FIELD));
  }

  record Commit(String sha, String message, List<String> files) {}
}
