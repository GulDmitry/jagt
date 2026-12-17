package dev.jagt.orchestrator.surface.ui;

import java.io.PrintStream;

/** The log goes to a file, so a human running the jar sees only what is written here. */
public final class Console {

  private final PrintStream out;
  private final PrintStream err;

  public Console(PrintStream out, PrintStream err) {
    this.out = out;
    this.err = err;
  }

  public void say(String line) {
    out.println(line);
  }

  public void problem(String line) {
    err.println(line);
  }
}
