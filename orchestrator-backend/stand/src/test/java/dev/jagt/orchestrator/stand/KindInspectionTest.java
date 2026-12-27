package dev.jagt.orchestrator.stand;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KindInspectionTest {

  @TempDir private Path dir;

  @Test
  void captureListsEveryProcessInsideThePod() throws Exception {
    FakeStandShell shell = new FakeStandShell("ok");
    StandConsole console =
        new StandConsole(new PrintStream(OutputStream.nullOutputStream(), false, UTF_8));
    KindCluster cluster = new KindCluster(dir, shell, console);
    KindInspection inspection =
        new KindInspection(dir, cluster, new SeedPod(cluster, dir), console);

    inspection.capture("end");

    assertThat(Files.readString(dir.resolve("pod-end.txt"))).contains("=== ps -ef exit 0");
  }
}
