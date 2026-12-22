package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.port.DiagramCheck;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.Causes;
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
    try {
      for (MermaidFences.Fence fence : MermaidFences.of(Files.readString(file))) {
        Optional<String> error = diagramCheck.firstError(fence.text());
        if (error.isPresent()) {
          return Optional.of(
              Artifact.VISUAL.fileName()
                  + " mermaid block "
                  + fence.ordinal()
                  + " at line "
                  + fence.line()
                  + " does not parse: "
                  + error.get()
                  + ". Fix it before handing back the plan");
        }
      }
    } catch (PortFailure e) {
      log.atWarn()
          .setMessage("picture not checked")
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the plan hand-back is accepted")
          .log();
      markUnavailable(e);
      return Optional.empty();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
    reach.reached(DRIVER, HOST);
    return Optional.empty();
  }

  private void markUnavailable(PortFailure failure) {
    reach.marked(
        new ReachLost(
            DRIVER,
            HOST,
            List.of(),
            "the Mermaid parser cannot run, so pictures go unchecked: " + failure.getMessage()));
  }
}
