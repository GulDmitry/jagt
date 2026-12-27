package dev.jagt.orchestrator.surface.board.files;

import java.nio.file.Path;

/**
 * A folder as a resource location, which Spring reads as a folder only with its trailing slash;
 * {@link Path#toUri()} adds it for a folder that exists alone.
 */
final class FolderLocation {

  private FolderLocation() {}

  static String of(Path folder) {
    String uri = folder.toUri().toString();
    return uri.endsWith("/") ? uri : uri + "/";
  }
}
