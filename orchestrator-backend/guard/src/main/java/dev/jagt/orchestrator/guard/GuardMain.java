package dev.jagt.orchestrator.guard;

import java.nio.file.Path;

/** Entry of a guard script: {@link GuardCall} over the process's stdin and stderr. */
public final class GuardMain {

  private GuardMain() {}

  public static void main(String[] args) {
    System.exit(new GuardCall(Path.of("").toAbsolutePath(), System.in, System.err).run(args));
  }
}
