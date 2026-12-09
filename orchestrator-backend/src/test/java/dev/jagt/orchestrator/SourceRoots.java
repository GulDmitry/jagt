package dev.jagt.orchestrator;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public final class SourceRoots {

  public static final String BASE_PACKAGE = "dev.jagt.orchestrator";
  public static final String BASE_PATH = BASE_PACKAGE.replace('.', '/');

  private static final Path BACKEND = Path.of(".");

  public static final List<Path> ROOTS = roots();

  public static final JavaClasses ALL =
      new ClassFileImporter().importPaths(CompiledClasses.directories(ROOTS));

  static final ClassLoader LOADER = CompiledClasses.loader(ROOTS);

  private SourceRoots() {}

  public static Stream<Path> mainJavaFiles() {
    return ROOTS.stream().filter(root -> !isTest(root)).flatMap(SourceRoots::javaFilesUnder);
  }

  public static Stream<Path> javaFiles() {
    return ROOTS.stream().flatMap(SourceRoots::javaFilesUnder);
  }

  public static Stream<Path> javaFilesUnder(Path root) {
    try (Stream<Path> files = Files.walk(root)) {
      return files.filter(path -> path.toString().endsWith(".java")).toList().stream();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot walk " + root, e);
    }
  }

  public static String read(Path path) {
    try {
      return Files.readString(path);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + path, e);
    }
  }

  public static Path moduleOf(Path path) {
    return "src".equals(path.getName(0).toString()) ? Path.of(".") : path.getName(0);
  }

  public static boolean isTest(Path root) {
    return !"main".equals(sourceSetOf(root));
  }

  static String sourceSetOf(Path root) {
    return root.getName(root.getNameCount() - 2).toString();
  }

  private static List<Path> roots() {
    return Stream.concat(Stream.of(BACKEND), directoriesIn(BACKEND))
        .filter(module -> !module.equals(BACKEND.resolve("build-logic")))
        .flatMap(module -> directoriesIn(module.resolve("src")))
        .map(set -> set.resolve("java"))
        .filter(Files::isDirectory)
        .map(BACKEND::relativize)
        .sorted()
        .toList();
  }

  private static Stream<Path> directoriesIn(Path parent) {
    if (!Files.isDirectory(parent)) {
      return Stream.empty();
    }
    try (Stream<Path> children = Files.list(parent)) {
      return children.filter(Files::isDirectory).toList().stream();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot list " + parent, e);
    }
  }
}
