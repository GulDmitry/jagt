package dev.jagt.orchestrator.adapter.linux;

import dev.jagt.orchestrator.testing.FakeCommands;
import java.util.List;

/** The dedicated kitty instance as its remote control answers: one, running once opened. */
final class KittyInstancesModel extends FakeCommands {

  private static final Result OK = new Result(0, "", "");
  private static final Result REFUSED = new Result(1, "", "no instance");

  private boolean running;
  private int opened;

  int viewersOpened() {
    return opened;
  }

  @Override
  protected Result answer(List<String> command) {
    if (command.contains("--detach")) {
      running = true;
      opened++;
    } else if (command.contains("--type=tab")) {
      opened++;
    } else if (command.contains("pkill")) {
      running = false;
    } else if (command.contains("ls")) {
      return running ? OK : REFUSED;
    }
    return OK;
  }
}
