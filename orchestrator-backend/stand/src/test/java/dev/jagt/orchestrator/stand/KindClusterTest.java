package dev.jagt.orchestrator.stand;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class KindClusterTest {

  @Test
  void usageReadsMemoryPeakAndCpuInsideThePod() {
    FakeStandShell shell = new FakeStandShell("1234");
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    KindCluster cluster =
        new KindCluster(
            Path.of("/tmp/jagt-stand-7-1"),
            shell,
            new StandConsole(new PrintStream(out, false, UTF_8)));

    cluster.usage();

    assertThat(shell.seen().getFirst().getLast()).contains("memory.peak", "cpu.stat");
    assertThat(out.toString(UTF_8)).contains("memory.peak and cpu: 1234");
  }
}
