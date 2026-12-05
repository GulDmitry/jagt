package dev.jagt.orchestrator.surface.ui;

/** The log goes to a file, so a human running the jar sees only what is written here. */
public final class Console {

  private Console() {}

  public static void say(String line) {
    // the log is a file, so stdout is the only human-visible channel
    System.out.println(line);
  }

  public static void problem(String line) {
    // problems go to stderr so they survive a redirected stdout
    System.err.println(line);
  }
}
