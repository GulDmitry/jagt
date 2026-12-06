package dev.jagt.orchestrator.stand;

import java.io.PrintStream;

final class StandConsole {

  private final PrintStream out;

  StandConsole(PrintStream out) {
    this.out = out;
  }

  void line(String text) {
    out.println(text);
  }
}
