package dev.jagt.gradle.testsfor;

import static dev.jagt.gradle.testsfor.Layout.like;

import java.util.List;
import java.util.function.Predicate;

final class CiJobs {

  static final List<String> ORDER =
      List.of("test", "heavy", "install", "install-macos", "audit", "codeql");

  private record Rule(List<String> jobs, Predicate<String> reaches) {}

  private final List<Rule> rules;

  CiJobs(Layout layout) {
    this.rules =
        List.of(
            new Rule(List.of("heavy"), path -> appMainJava(layout, path)),
            new Rule(
                List.of("install", "install-macos"),
                path ->
                    like(
                        path,
                        "install.sh",
                        "install.ps1",
                        "Dockerfile*",
                        "*/Dockerfile*",
                        "entrypoint.sh",
                        "base/*",
                        "*/src/installTest/*")),
            new Rule(
                List.of("audit", "codeql"),
                path ->
                    like(
                        path,
                        "*.gradle",
                        "*/gradle/*",
                        "build-logic/*",
                        "*/build-logic/*",
                        "*.lockfile",
                        "*package-lock.json",
                        ".github/workflows/*")),
            new Rule(List.of("codeql"), CiJobs::boardScript));
  }

  List<String> jobsFor(List<String> paths) {
    if (paths.isEmpty()) {
      return List.of();
    }
    return ORDER.stream().filter(job -> job.equals("test") || reached(job, paths)).toList();
  }

  private boolean reached(String job, List<String> paths) {
    return rules.stream()
        .filter(rule -> rule.jobs().contains(job))
        .anyMatch(rule -> paths.stream().anyMatch(rule.reaches()));
  }

  private static boolean boardScript(String path) {
    return like(path, ".github/codeql/*")
        || like(path, "board/*.js", "board/*.mjs", "board/*.cjs", "board/*.ts", "board/*.html")
            && !like(path, "board/vendor/*");
  }

  private static boolean appMainJava(Layout layout, String path) {
    return path.endsWith(".java")
        && layout.locate(path).filter(at -> at.set().equals("main")).isPresent();
  }
}
