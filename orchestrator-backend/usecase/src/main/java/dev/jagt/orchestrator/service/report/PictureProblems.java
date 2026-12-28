package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.port.DiagramCheck;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.plan.Artifact;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Why a worktree's picture cannot go with a plan: it is missing, or a Mermaid fence fails. */
@Slf4j
@Component
@RequiredArgsConstructor
public class PictureProblems {

  static final String DRIVER = "mermaid";
  static final String HOST = "parser";

  private final DiagramCheck diagramCheck;
  private final Reach reach;

  public Optional<String> missingIn(Path worktree) {
    if (Files.isRegularFile(worktree.resolve(Artifact.VISUAL.fileName()))) {
      return Optional.empty();
    }
    return Optional.of(
        "visualize is yes: write "
            + Artifact.VISUAL.fileName()
            + " in the worktree before handing back the plan");
  }

  public Optional<String> in(Path worktree) {
    return missingIn(worktree).or(() -> firstFailing(worktree.resolve(Artifact.VISUAL.fileName())));
  }

  private Optional<String> firstFailing(Path file) {
    List<MermaidFences.Fence> fences;
    try {
      fences = MermaidFences.of(Files.readString(file));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
    for (MermaidFences.Fence fence : fences) {
      Reading<String> verdict = diagramCheck.firstError(fence.text());
      if (verdict instanceof Reading.Read<String>(String error)) {
        return Optional.of(
            Artifact.VISUAL.fileName()
                + " mermaid block "
                + fence.ordinal()
                + " at line "
                + fence.line()
                + " does not parse: "
                + error
                + ". Fix it before handing back the plan");
      }
      if (!(verdict instanceof Reading.Gone<String>)) {
        log.atWarn()
            .setMessage("picture not checked")
            .addKeyValue("cause", verdict.words())
            .addKeyValue("effect", "the plan hand-back is accepted")
            .log();
        markUnavailable(verdict);
        return Optional.empty();
      }
    }
    reach.reached(DRIVER, HOST);
    return Optional.empty();
  }

  private void markUnavailable(Reading<String> verdict) {
    reach.marked(
        new ReachLost(
            DRIVER,
            HOST,
            List.of(),
            "the Mermaid parser cannot run, so pictures go unchecked: " + verdict.words()));
  }
}
