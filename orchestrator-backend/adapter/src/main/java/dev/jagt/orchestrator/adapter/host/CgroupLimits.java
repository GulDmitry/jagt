package dev.jagt.orchestrator.adapter.host;

import dev.jagt.orchestrator.port.host.HostMachine.Limits;
import dev.jagt.orchestrator.service.Causes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;

/** The limits and usage of the control group jagt runs in, read from its unified hierarchy. */
@Slf4j
final class CgroupLimits {

  private static final Pattern NUMBER = Pattern.compile("\\d{1,18}");

  private final Path root;

  CgroupLimits(Path root) {
    this.root = root;
  }

  Limits limits() {
    return new Limits(
        read("memory.max").flatMap(CgroupLimits::number),
        read("memory.current").flatMap(CgroupLimits::number).map(this::withoutReclaimable),
        processors());
  }

  /** The kernel gives inactive page cache back under pressure, so it is no memory in use. */
  private long withoutReclaimable(long current) {
    long cache = read("memory.stat").flatMap(CgroupLimits::inactiveFile).orElse(0L);
    return Math.max(0, current - cache);
  }

  private static Optional<Long> inactiveFile(String stat) {
    return stat.lines()
        .map(line -> line.split("\\s+"))
        .filter(words -> words.length == 2 && "inactive_file".equals(words[0]))
        .findFirst()
        .flatMap(words -> number(words[1]));
  }

  /** The quota over its period: {@code 200000 100000} grants two processors. */
  private Optional<Double> processors() {
    return read("cpu.max")
        .map(line -> line.split("\\s+"))
        .filter(words -> words.length == 2)
        .flatMap(words -> quotaOver(number(words[0]), number(words[1])));
  }

  private static Optional<Double> quotaOver(Optional<Long> quota, Optional<Long> period) {
    return quota.flatMap(q -> period.filter(p -> p > 0).map(p -> (double) q / p));
  }

  private Optional<String> read(String file) {
    try {
      return Optional.of(Files.readString(root.resolve(file)).strip());
    } catch (IOException e) {
      log.atDebug()
          .setMessage("cgroup file unread")
          .addKeyValue("file", file)
          .addKeyValue("cause", Causes.of(e))
          .log();
      return Optional.empty();
    }
  }

  private static Optional<Long> number(String word) {
    return NUMBER.matcher(word).matches() ? Optional.of(Long.parseLong(word)) : Optional.empty();
  }
}
