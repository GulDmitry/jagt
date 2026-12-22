package dev.jagt.orchestrator.adapter.worktree;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

record TestOpenSpecChangeBuilder(Path folder) {

  static TestOpenSpecChangeBuilder change(Path folder) {
    return new TestOpenSpecChangeBuilder(folder);
  }

  Path build() throws IOException {
    Files.createDirectories(folder);
    Files.writeString(folder.resolve("proposal.md"), "Why");
    return folder;
  }
}
