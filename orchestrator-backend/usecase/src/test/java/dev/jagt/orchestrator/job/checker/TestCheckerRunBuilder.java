package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.config.role.RoleDefinitions;
import dev.jagt.orchestrator.port.assistant.CheckerReader;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public record TestCheckerRunBuilder() {

  public static TestCheckerRunBuilder checkerRun() {
    return new TestCheckerRunBuilder();
  }

  public CheckerReader.Run build() {
    return new CheckerReader.Run(
        "",
        "",
        Path.of("/wt"),
        "proj@0123",
        "",
        new CheckerReader.Reach(List.of(), List.of(), Optional.empty()),
        RoleDefinitions.fromFile(Path.of("../../roles/acceptance/role.yml.dist"))
            .replies()
            .answer()
            .json(),
        "acceptance");
  }
}
