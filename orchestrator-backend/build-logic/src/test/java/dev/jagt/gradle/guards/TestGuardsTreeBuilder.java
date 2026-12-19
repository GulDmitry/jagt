package dev.jagt.gradle.guards;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

record TestGuardsTreeBuilder(Path tree) {

  String exceptList(String entries) {
    return "      scripts-are-java: { engine: scan, per: file, except: \"" + entries
        + "\", governs: count, max: 0 }\n";
  }

  TestGuardsTreeBuilder written(String path, String content) throws IOException {
    Path file = tree.resolve(path);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
    return this;
  }
}
