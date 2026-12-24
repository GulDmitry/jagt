package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.service.worktree.FileIo;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Files given as text by their path in a repository; a path leaving it is refused. */
record GivenFiles(Map<String, String> contents) {

  GivenFiles {
    contents.keySet().forEach(GivenFiles::inside);
  }

  List<String> names() {
    return List.copyOf(contents.keySet());
  }

  void writeInto(Path checkout) {
    try {
      for (Map.Entry<String, String> file : contents.entrySet()) {
        Path target = checkout.resolve(file.getKey());
        Files.createDirectories(target.getParent());
        FileIo.write(target, file.getValue());
      }
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write the files into " + checkout, e);
    }
  }

  private static void inside(String name) {
    Path path = Path.of(name).normalize();
    if (path.isAbsolute() || path.startsWith("..") || path.toString().isEmpty()) {
      throw new PortFailure(name + " is not a path inside the repository");
    }
  }
}
