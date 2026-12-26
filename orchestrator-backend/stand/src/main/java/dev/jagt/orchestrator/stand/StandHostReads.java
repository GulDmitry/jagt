package dev.jagt.orchestrator.stand;

import java.util.List;
import java.util.stream.Stream;

/** What the stand reads of a machine's process table and control group, beside adapter/host. */
final class StandHostReads {

  private StandHostReads() {}

  static Stream<ProcessHandle> allProcesses() {
    return ProcessHandle.allProcesses();
  }

  static String[] processesMatching(String pattern) {
    return new String[] {"pgrep", "-f", pattern};
  }

  static List<String> fullListing() {
    return List.of("ps", "-ef");
  }

  static String cgroupPeakScript() {
    return "cat /sys/fs/cgroup/memory.peak; grep usage_usec /sys/fs/cgroup/cpu.stat";
  }
}
