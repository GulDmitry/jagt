package dev.jagt.orchestrator.surface.board.files;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FolderLocationTest {

  @TempDir private Path root;

  @Test
  @Tag("scenario:board-app/a-root-without-an-i18n-folder")
  void endsInSlashWhereTheFolderDoesNotExistYet() {
    String location = FolderLocation.of(root.resolve("i18n"));

    assertThat(location).startsWith("file:").endsWith("/i18n/");
  }

  @Test
  void endsInOneSlashWhereTheFolderExists() throws Exception {
    Files.createDirectory(root.resolve("i18n"));

    String location = FolderLocation.of(root.resolve("i18n"));

    assertThat(location).endsWith("/i18n/").doesNotEndWith("//");
  }
}
