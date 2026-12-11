package dev.jagt.orchestrator;

import dev.jagt.orchestrator.config.path.OrchestratorRoot;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.surface.ui.Console;
import dev.jagt.orchestrator.surface.ui.FailureListener;
import dev.jagt.orchestrator.surface.ui.ServedFailure;
import dev.jagt.orchestrator.surface.ui.StartupFailure;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Consumer;

/** Runs the application; a refused start is served on a page until the config is saved. */
final class StartRetry {

  private final Consumer<String[]> application;
  private final FailureListener failurePages;
  private final HostMachine host;
  private final Console console;

  StartRetry(
      Consumer<String[]> application,
      FailureListener failurePages,
      HostMachine host,
      Console console) {
    this.application = application;
    this.failurePages = failurePages;
    this.host = host;
    this.console = console;
  }

  // compensates whatever failed, then rethrows it unchanged
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  void run(String... launch) {
    while (true) {
      try {
        application.accept(launch);
        return;
      } catch (RuntimeException failure) {
        String problems = StartupFailure.describe(failure);
        console.problem(problems);
        if (!servedUntilSaved(launch, problems)) {
          throw failure;
        }
      } catch (Error failure) {
        // A NoClassDefFoundError here means the jar was rewritten under a running JVM.
        console.problem(StartupFailure.describe(failure));
        throw failure;
      }
    }
  }

  private boolean servedUntilSaved(String[] launch, String problems) {
    Optional<? extends ServedFailure> page =
        failurePages.listen(
            boardPort(launch), OrchestratorRoot.configFileOutside(launch, host), problems);
    if (page.isEmpty()) {
      return false;
    }
    try (ServedFailure open = page.get()) {
      console.say("start refused: fix jagt.yml at http://localhost:" + open.port());
      open.awaitSave();
      return true;
    } catch (InterruptedException _) {
      Thread.currentThread().interrupt();
      return false;
    }
  }

  private static int boardPort(String... launch) {
    return Arrays.stream(launch)
        .filter(arg -> arg.startsWith("--server.port="))
        .findFirst()
        .map(arg -> Integer.parseInt(arg.substring("--server.port=".length()).trim()))
        .orElse(8290);
  }
}
