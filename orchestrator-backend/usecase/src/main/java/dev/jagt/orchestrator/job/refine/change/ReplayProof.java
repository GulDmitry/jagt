package dev.jagt.orchestrator.job.refine.change;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.Processes.Result;
import dev.jagt.orchestrator.service.git.ReplayCheckouts;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The replay: a change is proven when its named test is green where the defect is not and red on
 * the defect's head, and that red run names the test.
 */
@Component
@RequiredArgsConstructor
class ReplayProof {

  private static final int SHORT = 8;

  private final ReplayCheckouts checkouts;
  private final Layout layout;

  /** Empty where the proof holds, else why it does not. */
  String unproven(Target target, Map<String, String> files, String test, Replay replay) {
    List<String> command =
        replay.command().stream().map(word -> word.replace("{test}", test)).toList();
    Duration timeout = Duration.ofMinutes(replay.timeoutMinutes());
    Result green = run(target, target.base(), files, timeout, command);
    if (green.exitCode() != 0) {
      return "the change is red on the base too (exit " + green.exitCode() + ")";
    }
    Result red = run(target, target.ref(), files, timeout, command);
    if (red.exitCode() == 0) {
      return "the change is green on the defect's head";
    }
    return (red.stdout() + red.stderr()).contains(test)
        ? ""
        : "the red run does not name the test " + test;
  }

  static String said(Target target) {
    return "green on "
        + target.base().substring(0, SHORT)
        + ", red on "
        + target.ref().substring(0, SHORT);
  }

  private Result run(
      Target target,
      String commit,
      Map<String, String> files,
      Duration timeout,
      List<String> command) {
    Path checkout =
        layout.roleBranchWorktree(
            target.projectKey(), "jagt/refine-replay-" + commit.substring(0, SHORT));
    return checkouts.run(target.project(), commit, files, checkout, timeout, command);
  }

  /** The project, the commit the defect branched from and the head that went red. */
  record Target(String projectKey, ProjectConfig project, String base, String ref) {}
}
