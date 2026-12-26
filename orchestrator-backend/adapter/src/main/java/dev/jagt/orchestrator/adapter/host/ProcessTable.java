package dev.jagt.orchestrator.adapter.host;

import java.util.List;

/** The commands that read the machine's process table, and what each prints. */
public final class ProcessTable {

  private ProcessTable() {}

  /** One line per process: its command line. */
  public static List<String> commandLines() {
    return List.of("ps", "-A", "-o", "command=");
  }

  /** One line per process: its parent's id. */
  public static List<String> parentIds() {
    return List.of("ps", "-A", "-o", "ppid=");
  }

  /** The ids of the processes started by {@code pid}, one per line; exit 1 where there are none. */
  public static List<String> childrenOf(String pid) {
    return List.of("pgrep", "-P", pid);
  }

  /** The working directory of every process, in the {@code p}, {@code c}, {@code n} field form. */
  public static List<String> workingDirectories() {
    return List.of("lsof", "-d", "cwd", "-Fpcn");
  }
}
