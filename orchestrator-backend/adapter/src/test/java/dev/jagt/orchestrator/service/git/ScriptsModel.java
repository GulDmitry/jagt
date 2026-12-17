package dev.jagt.orchestrator.service.git;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

public final class ScriptsModel {

  private ScriptsModel() {}

  public static void executable(Path file, String content) throws IOException {
    Files.writeString(file, content);
    Files.setPosixFilePermissions(
        file,
        Set.of(
            PosixFilePermission.OWNER_READ,
            PosixFilePermission.OWNER_WRITE,
            PosixFilePermission.OWNER_EXECUTE));
  }

  public static Process shell(Path dir, String command) throws IOException {
    return new ProcessBuilder("/bin/sh", "-c", command)
        .directory(dir.toFile())
        .redirectErrorStream(true)
        .start();
  }
}
