package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReadFirstTableTest {

  @Test
  void rowsOfTheReadFirstTableCarryTheirFilesWithoutAnchors(@TempDir Path directory)
      throws Exception {
    Path agents = directory.resolve("AGENTS.md");
    Files.writeString(
        agents,
        """
        # Rules

        | other | table |
        |-------|-------|
        | before | [`x`](x.md) |

        ## Read before you plan or change

        | about to touch | read first |
        |----------------|------------|
        | the board, a card | [`board`](specs/board.md), [`rules`](docs/rules.md#colours) |
        | a seam | [`seams`](docs/seams.md) |

        ## Git and committing

        | after | [`y`](y.md) |
        """);

    assertThat(ReadFirstTable.in(agents))
        .containsExactly(
            new ReadFirstTable.Row("the board, a card", Set.of("specs/board.md", "docs/rules.md")),
            new ReadFirstTable.Row("a seam", Set.of("docs/seams.md")));
  }

  @Test
  void theTableOfTheRepositoryNamesFilesThatExist() {
    List<ReadFirstTable.Row> rows = ReadFirstTable.in(Path.of("..", "AGENTS.md"));

    assertThat(rows).isNotEmpty();
    assertThat(rows)
        .flatExtracting(ReadFirstTable.Row::files)
        .allMatch(file -> Files.exists(Path.of("..", file)));
  }
}
