package dev.jagt.orchestrator.adapter.host;

import java.io.File;
import java.nio.file.Path;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

final class ClassPathJar {

  private ClassPathJar() {}

  /**
   * {@code java -jar x.jar} puts EXACTLY that jar on the classpath, the one place the path is
   * unambiguous: inside a fat jar {@code getProtectionDomain().getCodeSource()} answers a {@code
   * jar:nested:…} URL that {@code Path.of} refuses. Anything else means several entries or a
   * directory, and no single jar to watch.
   */
  static @Nullable Path of(@Nullable String classPath, Predicate<Path> isFile) {
    if (classPath == null || classPath.isBlank() || classPath.contains(File.pathSeparator)) {
      return null;
    }
    Path path = Path.of(classPath.strip()).toAbsolutePath().normalize();
    return path.getFileName().toString().endsWith(".jar") && isFile.test(path) ? path : null;
  }
}
