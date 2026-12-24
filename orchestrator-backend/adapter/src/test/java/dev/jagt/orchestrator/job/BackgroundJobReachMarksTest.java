package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.job.fault.FaultReachJobsModel;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.testing.FakeClock;
import dev.jagt.orchestrator.testing.FakeCommands;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackgroundJobReachMarksTest {

  private static final List<String> MCP_LIST = List.of("claude", "mcp", "list");

  private final FaultReachJobsModel model = new FaultReachJobsModel();
  private final ReachLedger reach = new ReachLedger();
  private final FakeCommands commands =
      new FakeCommands()
          .answering(
              MCP_LIST,
              new Processes.Result(
                  0,
                  "acme tracker: https://mcp.example.com/mcp (HTTP) - ! Needs authentication\n",
                  ""));

  @AfterEach
  void close() {
    model.close();
  }

  @Test
  void fiveCausesStandAsFiveMarksAndTheReadOfOneJobEndsNoMarkOfAnother(@TempDir Path root)
      throws IOException {
    List<BackgroundJob> jobs = model.build(root, commands, new FakeClock(), reach);
    jobs.forEach(BackgroundJob::run);
    assertThat(reach.standing()).extracting(ReachLost::driver).hasSize(5);

    Files.writeString(
        root.resolve("roles/acceptance/role.yml"), "environments: [{url: https://a.test}]\n");
    commands.answering(
        MCP_LIST,
        new Processes.Result(
            0, "acme tracker: https://mcp.example.com/mcp (HTTP) - ✔ Connected\n", ""));
    jobs.forEach(BackgroundJob::run);

    assertThat(reach.standing())
        .extracting(ReachLost::driver)
        .containsExactlyInAnyOrder("verifyCommand", "mcpConfig", "opencode");
  }
}
