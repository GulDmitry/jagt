package dev.jagt.orchestrator.triageeval;

import dev.jagt.orchestrator.eval.ShippedRoot;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public record TestTriageRootBuilder() {

  public static TestTriageRootBuilder triageRoot() {
    return new TestTriageRootBuilder();
  }

  public Path build() {
    Path build = Path.of("build").toAbsolutePath();
    try {
      Files.createDirectories(build);
      Path root = Files.createTempDirectory(build, "triage-eval-");
      Files.writeString(root.resolve("mcp_client.js"), "// triage eval placeholder proxy\n");
      ShippedRoot.copyInto(root);
      Files.copy(
          Path.of(System.getProperty("triageEval.brief", "../roles/triage/brief.md.dist")),
          root.resolve("roles/triage/brief.md"),
          StandardCopyOption.REPLACE_EXISTING);
      Files.writeString(
          root.resolve("jagt.yml"),
          """
          orchestrator:
            projects:
              proj: { path: "%s", baseBranch: main }
            master: { mode: off }
          """
              .formatted(root.resolve("placeholder")));
      return root;
    } catch (IOException e) {
      throw new UncheckedIOException("cannot lay out the triage eval root under " + build, e);
    }
  }
}
