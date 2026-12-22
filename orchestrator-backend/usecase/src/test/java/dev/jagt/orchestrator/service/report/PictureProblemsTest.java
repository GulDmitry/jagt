package dev.jagt.orchestrator.service.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.DiagramCheck;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PictureProblemsTest {

  private static final String TWO_FENCES =
      "```mermaid\nsequenceDiagram\n  A->>B: ok\n```\n\n```mermaid\nsequenceDiagram\n  A->>B: x;"
          + " y\n```\n";

  private final Reach reach = mock(Reach.class);

  @TempDir private Path worktree;

  @Test
  void namesTheFenceItsLineAndTheParsersFirstErrorLine() throws IOException {
    Files.writeString(worktree.resolve("task_visual.md"), TWO_FENCES);
    DiagramCheck parser =
        fence -> fence.contains("x;") ? Optional.of("Expecting a statement end") : Optional.empty();

    Optional<String> problem = new PictureProblems(parser, reach).in(worktree);

    assertThat(problem)
        .hasValueSatisfying(text ->
            assertThat(text)
                .contains("task_visual.md")
                .contains("block 2")
                .contains("line " + 6)
                .contains("Expecting a statement end"));
  }

  @Test
  void findsNoProblemWhenEveryFenceParses() throws IOException {
    Files.writeString(worktree.resolve("task_visual.md"), TWO_FENCES);

    Optional<String> problem = new PictureProblems(_ -> Optional.empty(), reach).in(worktree);

    assertThat(problem).isEmpty();
    verify(reach).reached("mermaid", "parser");
  }

  @Test
  void doesNotParseWhenOnlyTheMissingFileIsAsked() throws IOException {
    Files.writeString(worktree.resolve("task_visual.md"), TWO_FENCES);
    DiagramCheck parser = _ -> Optional.of("Parse error");

    assertThat(new PictureProblems(parser, reach).missingIn(worktree)).isEmpty();
  }

  @Test
  void acceptsTheReportAndMarksTheBoardWhenTheParserCannotRun() throws IOException {
    Files.writeString(worktree.resolve("task_visual.md"), TWO_FENCES);
    DiagramCheck broken =
        _ -> {
          throw new PortFailure("engine failed");
        };

    Optional<String> problem = new PictureProblems(broken, reach).in(worktree);

    assertThat(problem).isEmpty();
    verify(reach).marked(any(ReachLost.class));
    verify(reach, never()).reached("mermaid", "parser");
  }

  @Test
  void namesTheMissingFileWithoutParsingAnything() {
    DiagramCheck parser = _ -> Optional.of("never asked");

    assertThat(new PictureProblems(parser, reach).missingIn(worktree))
        .hasValueSatisfying(text -> assertThat(text).contains("write task_visual.md"));
  }
}
