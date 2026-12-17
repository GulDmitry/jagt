package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

final class DeployBranch {

  private final Path origin;

  DeployBranch(Path origin) {
    this.origin = origin;
  }

  boolean holds(String branch) {
    return StandShell.gitSucceeds(
        origin, "merge-base", "--is-ancestor", "refs/heads/" + branch, "refs/heads/dev");
  }

  String file(String file) {
    return StandShell.git(origin, "show", "refs/heads/dev:" + file);
  }

  boolean everHeld(String text) {
    return !StandShell.git(origin, "log", "-S" + text, "--format=%H", "refs/heads/dev").isBlank();
  }

  String commit(Path scratch, String file, String content, String message) {
    if (!Files.isDirectory(scratch)) {
      StandShell.git(
          Objects.requireNonNull(origin.getParent()),
          "clone",
          "--branch",
          "dev",
          "file://" + origin,
          scratch.toString());
      StandShell.git(scratch, "config", "user.email", "outsider@example.com");
      StandShell.git(scratch, "config", "user.name", "someone else");
    }
    StandShell.git(scratch, "pull", "--ff-only", "origin", "dev");
    try {
      Files.writeString(scratch.resolve(file), content);
    } catch (IOException e) {
      throw new StandFailure("cannot write " + file + " under " + scratch, e);
    }
    StandShell.git(scratch, "commit", "-am", message);
    StandShell.git(scratch, "push", "origin", "HEAD:refs/heads/dev");
    return StandShell.git(scratch, "rev-parse", "HEAD").strip();
  }
}
