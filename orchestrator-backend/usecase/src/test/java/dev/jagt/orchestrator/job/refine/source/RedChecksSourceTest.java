package dev.jagt.orchestrator.job.refine.source;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.layout.RecordPaths;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.json.JsonMapper;

class RedChecksSourceTest {

  @TempDir private Path data;

  @Test
  @Tag("scenario:refine/red-checks-are-recorded")
  @Tag("scenario:refine/a-red-check-keeps-its-head-commit")
  void collectsOnlyFailedChecksReadOnTheHead() throws IOException {
    Files.createDirectories(data.resolve("records"));
    Files.writeString(
        data.resolve("records/moves.jsonl"),
        """
        {"alias":"ABC-41","move":{"type":"ChecksRead","hostStatus":"failed","tip":"t1","onHead":true},"at":100}
        {"alias":"ABC-42","move":{"type":"ChecksRead","hostStatus":"failed","tip":"t2","onHead":true},"at":200}
        {"alias":"ABC-42","move":{"type":"ChecksRead","hostStatus":"success","tip":"t3","onHead":true},"at":300}
        {"alias":"ABC-42","move":{"type":"ChecksRead","hostStatus":"failed","tip":"t4","onHead":false},"at":400}
        {"alias":"ABC-42","move":{"type":"Reported","status":"IN_PROGRESS"},"at":500}
        """);
    RedChecksSource source =
        new RedChecksSource(
            new RecordLines(new JsonMapper()), new RecordPaths(new Layout(data, null)));

    List<RefineItem> read = source.since(100);

    assertThat(read)
        .containsExactly(new RefineItem("red-checks", 200, "ABC-42", "red on head", "t2"));
  }

  @Test
  @Tag("scenario:refine/red-checks-are-recorded")
  void collectsFailedReadJournalledAsTheVerdictName() throws IOException {
    Files.createDirectories(data.resolve("records"));
    Files.writeString(
        data.resolve("records/moves.jsonl"),
        """
        {"alias":"ABC-42","move":{"type":"ChecksRead","hostStatus":"RED","tip":"api=a1b2","onHead":true},"at":200}
        {"alias":"ABC-43","move":{"type":"ChecksRead","hostStatus":"GREEN","tip":"api=a1b2","onHead":true},"at":300}
        """);
    RedChecksSource source =
        new RedChecksSource(
            new RecordLines(new JsonMapper()), new RecordPaths(new Layout(data, null)));

    List<RefineItem> read = source.since(0);

    assertThat(read)
        .containsExactly(new RefineItem("red-checks", 200, "ABC-42", "red on head", "api=a1b2"));
  }

  @Test
  @Tag("scenario:refine/a-red-check-names-its-failing-jobs")
  void leadsTheSubjectWithTheFailedJobsWhereTheMoveNamesThem() throws IOException {
    Files.createDirectories(data.resolve("records"));
    Files.writeString(
        data.resolve("records/moves.jsonl"),
        """
        {"alias":"ABC-42","move":{"type":"ChecksRead","hostStatus":"failed","tip":"t2","onHead":true,"failing":[{"value":"lint"},{"value":"unit-tests"}]},"at":200}
        {"alias":"ABC-43","move":{"type":"ChecksRead","hostStatus":"failed","tip":"t3","onHead":true,"failing":[]},"at":300}
        """);
    RedChecksSource source =
        new RedChecksSource(
            new RecordLines(new JsonMapper()), new RecordPaths(new Layout(data, null)));

    assertThat(source.since(0))
        .containsExactly(
            new RefineItem("red-checks", 200, "ABC-42", "lint, unit-tests red on head", "t2"),
            new RefineItem("red-checks", 300, "ABC-43", "red on head", "t3"));
  }
}
