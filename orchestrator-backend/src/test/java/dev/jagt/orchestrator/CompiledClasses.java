package dev.jagt.orchestrator;

import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class CompiledClasses {

  private CompiledClasses() {}

  static List<Path> directories(List<Path> roots) {
    return roots.stream()
        .map(root ->
            SourceRoots.moduleOf(root)
                .resolve("build/classes/java")
                .resolve(SourceRoots.sourceSetOf(root)))
        .filter(Files::isDirectory)
        .toList();
  }

  static ClassLoader loader(List<Path> roots) {
    URL[] urls =
        directories(roots).stream()
            .map(directory -> directory.toAbsolutePath().normalize())
            .map(directory -> {
              try {
                return directory.toUri().toURL();
              } catch (MalformedURLException e) {
                throw new IllegalStateException("malformed url of " + directory, e);
              }
            })
            .toArray(URL[]::new);
    return new URLClassLoader(urls, Thread.currentThread().getContextClassLoader());
  }
}
