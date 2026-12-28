package dev.jagt.orchestrator.adapter.instance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Everything one isolated copy owns, in one folder: its data, its config, its pid, its port, its
 * output.
 */
record CopyFolder(Path dir) {

  Path data() {
    return dir.resolve("data");
  }

  Path config() {
    return dir.resolve("jagt.yml");
  }

  Path pidFile() {
    return dir.resolve("pid");
  }

  Path portFile() {
    return dir.resolve("port");
  }

  Path output() {
    return dir.resolve("jagt.out");
  }

  boolean exists() {
    return Files.exists(dir);
  }

  Optional<Long> pid() throws IOException {
    if (!Files.isRegularFile(pidFile())) {
      return Optional.empty();
    }
    String text = Files.readString(pidFile()).strip();
    return text.matches("\\d{1,18}") ? Optional.of(Long.parseLong(text)) : Optional.empty();
  }

  void remove() throws IOException {
    if (!exists()) {
      return;
    }
    try (Stream<Path> walk = Files.walk(dir)) {
      for (Path each : walk.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(each);
      }
    }
  }
}
