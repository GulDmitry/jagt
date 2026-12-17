package dev.jagt.orchestrator.job.host;

import dev.jagt.orchestrator.service.release.Versions;
import java.util.Arrays;

final class ReleaseVersionOrder {

  private ReleaseVersionOrder() {}

  static boolean newer(String candidate, String running) {
    if (!Versions.valid(candidate) || !Versions.valid(running)) {
      return false;
    }
    long[] wanted = parts(candidate);
    long[] current = parts(running);
    for (int i = 0; i < Math.max(wanted.length, current.length); i++) {
      long a = i < wanted.length ? wanted[i] : 0;
      long b = i < current.length ? current[i] : 0;
      if (a != b) {
        return a > b;
      }
    }
    return false;
  }

  private static long[] parts(String version) {
    return Arrays.stream(version.split("\\.")).mapToLong(Long::parseLong).toArray();
  }
}
