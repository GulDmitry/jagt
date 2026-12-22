package dev.jagt.orchestrator.adapter.assistant;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

final class RoundReadTools {

  private static final List<String> GIT_READS =
      List.of(
          "diff",
          "log",
          "show",
          "status",
          "blame",
          "merge-base",
          "rev-parse",
          "ls-files",
          "ls-tree",
          "cat-file");

  /** The fence on the run is what the human's own allow rules cannot widen. */
  static final List<String> SHELL =
      Stream.of(
              GIT_READS.stream().map(verb -> "git " + verb + "*"),
              GIT_READS.stream().map(verb -> "git -C * " + verb + "*"),
              Stream.of("grep*", "rg*", "cat*", "head*", "tail*", "ls*", "wc*", "find*"))
          .flatMap(Function.identity())
          .toList();

  /**
   * The human's own allow rules still load with their MCP servers, so what must never run is denied
   * as well. Git takes {@code --ou} for {@code --output}, which writes a file, and {@code -c} for
   * any config, an external diff included. A glob cannot pin a verb's place, so {@code git -C d
   * merge diff} meets the {@code diff} rule: a writing verb or a config behind {@code git -C <dir>}
   * is refused as the bare one is. A shell redirect writes a file whatever command precedes it.
   * {@code find} and {@code rg} each have a form that runs or writes; a shell read of the fenced
   * file is refused as its own read is.
   */
  static final List<String> REFUSED_SHELL =
      List.of(
          "git push*",
          "git commit*",
          "git reset*",
          "git checkout*",
          "git stash*",
          "git restore*",
          "git clean*",
          "git -C * push*",
          "git -C * commit*",
          "git -C * reset*",
          "git -C * checkout*",
          "git -C * stash*",
          "git -C * restore*",
          "git -C * clean*",
          "git -C * merge*",
          "git -C * add*",
          "git -C * branch*",
          "git -C * tag*",
          "git -C * rebase*",
          "git -C * -c *",
          "git -C * --config-env*",
          "git * --ou*",
          "git -c*",
          "git --config-env*",
          "find * -exec*",
          "find * -execdir*",
          "find * -delete*",
          "find * -fprint*",
          "find * -fls*",
          "find * -ok*",
          "rg --pre*",
          "rg * --pre*",
          "*>*",
          "*review_replies.md*");

  static final List<String> REFUSED_READ = List.of("**/review_replies.md");

  /**
   * The tests ran before the round reached review; every role building at once in one worktree is
   * the cost.
   */
  static final List<String> BUILDS =
      List.of(
          "./gradlew*",
          "gradle*",
          "./mvnw*",
          "mvn*",
          "npm*",
          "npx*",
          "yarn*",
          "pnpm*",
          "composer*",
          "vendor/bin/phpunit*",
          "pytest*",
          "make*",
          "docker*",
          "timeout*");

  private RoundReadTools() {}
}
