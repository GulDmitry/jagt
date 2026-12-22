package dev.jagt.gradle.waitreport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** The stretches jagt was down, as its downtimes file lists them; none where it holds none. */
record Downtimes(List<Stretch> stretches) {

  static Downtimes read(Path file) {
    if (!Files.isRegularFile(file)) {
      return new Downtimes(List.of());
    }
    try {
      return new Downtimes(
          Files.readAllLines(file).stream()
              .map(line -> line.strip().split(" "))
              .filter(parts -> parts.length == 2)
              .map(parts -> new Stretch(Long.parseLong(parts[0]), Long.parseLong(parts[1])))
              .toList());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  long overlap(long from, long to) {
    return stretches.stream().mapToLong(stretch -> stretch.overlap(from, to)).sum();
  }

  long restartsIn(long from, long to) {
    return stretches.stream().filter(stretch -> stretch.overlap(from, to) > 0).count();
  }

  record Stretch(long down, long up) {

    long overlap(long from, long to) {
      return Math.max(0, Math.min(up, to) - Math.max(down, from));
    }
  }
}
