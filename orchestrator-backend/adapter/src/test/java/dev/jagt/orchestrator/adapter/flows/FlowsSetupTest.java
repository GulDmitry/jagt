package dev.jagt.orchestrator.adapter.flows;

import static dev.jagt.orchestrator.adapter.flows.TestFlowsBuilder.flows;
import static dev.jagt.orchestrator.adapter.flows.TestFlowsBuilder.setupFlows;
import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Layout;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FlowsSetupTest {

  private static final String HASH_OF_A =
      "ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb";
  private static final String HASH_OF_B =
      "3e23e8160039594a33894f6564e1b1348bbd7a0088d42c4acb73eeaed59c009d";

  @Test
  void setupRunsInTheFlowsPathAndTheMarkHoldsTheLockHashWhenNoMarkExists(
      @TempDir Path data, @TempDir Path flowsDir) throws IOException {
    Files.writeString(flowsDir.resolve("package-lock.json"), "a");
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""), "ci");
    MarkerPaths markers = new MarkerPaths(new Layout(data, null));

    Optional<String> failure =
        new FlowsSetup(processes, markers)
            .ensure("acceptance", setupFlows().withPath(flowsDir.toString()).build());

    assertThat(failure).isEmpty();
    assertThat(processes.issuedContaining("ci")).hasSize(1);
    assertThat(processes.directories()).containsExactly(flowsDir);
    assertThat(Files.readString(markers.flowsSetup("acceptance"))).isEqualTo(HASH_OF_A);
  }

  @Test
  void setupRunsAndTheMarkIsReplacedWhenTheLockFileDiffersFromTheMark(
      @TempDir Path data, @TempDir Path flowsDir) throws IOException {
    Files.writeString(flowsDir.resolve("package-lock.json"), "a");
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""), "ci");
    MarkerPaths markers = new MarkerPaths(new Layout(data, null));
    Files.createDirectories(data.resolve("jagt"));
    Files.writeString(markers.flowsSetup("acceptance"), HASH_OF_B);

    Optional<String> failure =
        new FlowsSetup(processes, markers)
            .ensure("acceptance", setupFlows().withPath(flowsDir.toString()).build());

    assertThat(failure).isEmpty();
    assertThat(processes.issuedContaining("ci")).hasSize(1);
    assertThat(Files.readString(markers.flowsSetup("acceptance"))).isEqualTo(HASH_OF_A);
  }

  @Test
  void setupDoesNotRunWhenTheLockFileEqualsTheMark(@TempDir Path data, @TempDir Path flowsDir)
      throws IOException {
    Files.writeString(flowsDir.resolve("package-lock.json"), "a");
    FakeProcesses processes = new FakeProcesses();
    MarkerPaths markers = new MarkerPaths(new Layout(data, null));
    Files.createDirectories(data.resolve("jagt"));
    Files.writeString(markers.flowsSetup("acceptance"), HASH_OF_A);

    Optional<String> failure =
        new FlowsSetup(processes, markers)
            .ensure("acceptance", setupFlows().withPath(flowsDir.toString()).build());

    assertThat(failure).isEmpty();
    assertThat(processes.issued()).isEmpty();
  }

  @Test
  void markHoldsTheHashOfEachLockFileInListedOrder(@TempDir Path data, @TempDir Path flowsDir)
      throws IOException {
    Files.writeString(flowsDir.resolve("package-lock.json"), "a");
    Files.writeString(flowsDir.resolve(".nvmrc"), "b");
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""), "ci");
    MarkerPaths markers = new MarkerPaths(new Layout(data, null));

    new FlowsSetup(processes, markers)
        .ensure(
            "acceptance",
            setupFlows()
                .withPath(flowsDir.toString())
                .withLock(List.of("package-lock.json", ".nvmrc"))
                .build());

    assertThat(Files.readString(markers.flowsSetup("acceptance")))
        .isEqualTo(HASH_OF_A + "\n" + HASH_OF_B);
  }

  @Test
  void flowsDoNotRunAndTheMarkStaysWhenTheSetupExitsNonZero(
      @TempDir Path data, @TempDir Path flowsDir) throws IOException {
    Files.writeString(flowsDir.resolve("package-lock.json"), "a");
    FakeProcesses processes =
        new FakeProcesses().answering(new Processes.Result(1, "", "network down"), "ci");
    MarkerPaths markers = new MarkerPaths(new Layout(data, null));
    Files.createDirectories(data.resolve("jagt"));
    Files.writeString(markers.flowsSetup("acceptance"), "stale");

    Optional<String> failure =
        new FlowsSetup(processes, markers)
            .ensure("acceptance", setupFlows().withPath(flowsDir.toString()).build());

    assertThat(failure).get().asString().contains("exit 1");
    assertThat(Files.readString(markers.flowsSetup("acceptance"))).isEqualTo("stale");
  }

  @ParameterizedTest
  @CsvSource({"network down,network down", "'',exit 1"})
  void failedSetupLogsWhatTheSetupSaidElseItsExit(
      String stderr, String cause, @TempDir Path data, @TempDir Path flowsDir) throws IOException {
    Files.writeString(flowsDir.resolve("package-lock.json"), "a");
    FakeProcesses processes =
        new FakeProcesses().answering(new Processes.Result(1, "", stderr), "ci");

    try (FakeLogCapture log = new FakeLogCapture(FlowsSetup.class)) {
      new FlowsSetup(processes, new MarkerPaths(new Layout(data, null)))
          .ensure("acceptance", setupFlows().withPath(flowsDir.toString()).build());

      assertThat(log.events())
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .contains("cause=" + cause));
    }
  }

  @Test
  void flowsDoNotRunAndNoMarkIsWrittenWhenTheSetupTimesOut(
      @TempDir Path data, @TempDir Path flowsDir) throws IOException {
    Files.writeString(flowsDir.resolve("package-lock.json"), "a");
    FakeProcesses processes =
        new FakeProcesses().failing(new Processes.CommandFailed("Command timed out after PT2M"));
    MarkerPaths markers = new MarkerPaths(new Layout(data, null));

    Optional<String> failure =
        new FlowsSetup(processes, markers)
            .ensure("acceptance", setupFlows().withPath(flowsDir.toString()).build());

    assertThat(failure).get().asString().contains("did not finish");
    assertThat(markers.flowsSetup("acceptance")).doesNotExist();
  }

  @Test
  void nothingRunsAndFlowsDoNotRunWhenLockFileCannotBeRead(
      @TempDir Path data, @TempDir Path flowsDir) {
    FakeProcesses processes = new FakeProcesses();
    MarkerPaths markers = new MarkerPaths(new Layout(data, null));

    Optional<String> failure =
        new FlowsSetup(processes, markers)
            .ensure("acceptance", setupFlows().withPath(flowsDir.toString()).build());

    assertThat(failure).get().asString().contains("lock file");
    assertThat(processes.issued()).isEmpty();
  }

  @Test
  void setupRunsBeforeEveryRunAndKeepsNoMarkWhenNoLockIsNamed(
      @TempDir Path data, @TempDir Path flowsDir) {
    FakeProcesses processes = new FakeProcesses().answering(new Processes.Result(0, "", ""), "ci");
    MarkerPaths markers = new MarkerPaths(new Layout(data, null));
    FlowsSetup setup = new FlowsSetup(processes, markers);

    setup.ensure(
        "acceptance", setupFlows().withPath(flowsDir.toString()).withLock(List.of()).build());
    setup.ensure(
        "acceptance", setupFlows().withPath(flowsDir.toString()).withLock(List.of()).build());

    assertThat(processes.issuedContaining("ci")).hasSize(2);
    assertThat(markers.flowsSetup("acceptance")).doesNotExist();
  }

  @Test
  void nothingRunsWhenTheFlowsNameNoSetup(@TempDir Path data, @TempDir Path flowsDir) {
    FakeProcesses processes = new FakeProcesses();
    MarkerPaths markers = new MarkerPaths(new Layout(data, null));

    Optional<String> failure =
        new FlowsSetup(processes, markers)
            .ensure("acceptance", flows().withPath(flowsDir.toString()).build());

    assertThat(failure).isEmpty();
    assertThat(processes.issued()).isEmpty();
  }
}
