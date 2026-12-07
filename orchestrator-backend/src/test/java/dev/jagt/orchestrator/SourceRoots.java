package dev.jagt.orchestrator;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class SourceRoots {

  public static final String BASE_PACKAGE = "dev.jagt.orchestrator";
  public static final String BASE_PATH = BASE_PACKAGE.replace('.', '/');

  private static final Path BACKEND = Path.of(".");

  public static final List<Path> ROOTS = roots();

  public static final JavaClasses ALL = new ClassFileImporter().importPaths(classDirectories());

  static final ClassLoader LOADER = loader();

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

  public static boolean isFixture(Path root) {
    Path module = moduleOf(root);
    boolean harness =
        !module.equals(Path.of(".")) && !consumedModules().contains(module.toString());
    return isTest(root) || harness;
  }

  public static boolean isTest(Path root) {
    return !"main".equals(sourceSetOf(root));
  }

  private static Set<String> consumedModules() {
    Pattern project = Pattern.compile("project\\(':(\\w+)'\\)");
    try (Stream<Path> tree = Files.walk(BACKEND, 2)) {
      return tree.filter(path -> "build.gradle".equals(path.getFileName().toString()))
          .flatMap(path -> project.matcher(read(path)).results())
          .map(match -> match.group(1))
          .collect(Collectors.toSet());
    } catch (IOException e) {
      throw new UncheckedIOException("cannot walk " + BACKEND, e);
    }
  }

  private static String sourceSetOf(Path root) {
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

  private static List<Path> classDirectories() {
    return roots().stream()
        .map(root -> moduleOf(root).resolve("build/classes/java").resolve(sourceSetOf(root)))
        .filter(Files::isDirectory)
        .toList();
  }

  private static ClassLoader loader() {
    URL[] urls =
        classDirectories().stream()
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
