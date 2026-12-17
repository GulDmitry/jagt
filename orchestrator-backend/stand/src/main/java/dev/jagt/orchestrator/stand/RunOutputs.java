package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

public final class RunOutputs {

  public static final String BEFORE_RESTART = ".before-restart";
  private static final List<String> OUTPUTS = List.of("jagt.out", "jagt-backend.log");

  private RunOutputs() {}

  static void keep(Path root) {
    for (String name : OUTPUTS) {
      Path file = root.resolve(name);
      if (Files.isRegularFile(file)) {
        try {
          Files.move(
              file, root.resolve(name + BEFORE_RESTART), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
          throw new StandFailure("cannot keep " + file + " before the restart", e);
        }
      }
    }
  }
}
