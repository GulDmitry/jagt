package dev.jagt.orchestrator.stand.realwork.home;

import dev.jagt.orchestrator.stand.StandShell;
import dev.jagt.orchestrator.stand.realwork.ExampleProject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.stream.Stream;

/**
 * One example project as a repository of its own: its seed tree with a case's overlay as the first
 * commit, a bare remote of it and a checkout of that remote.
 */
record SeedRepository(Path seeds, HomePaths paths) {

  private static final String OVERLAYS = "overlays";
  private static final String SCRIPT = ".sh";

  void create(ExampleProject project, String caseId) throws IOException {
    Path tree = paths.seed(project);
    copy(seeds.resolve(project.folder()), tree);
    Path overlay = seeds.resolve(OVERLAYS).resolve(caseId).resolve(project.folder());
    if (Files.isDirectory(overlay)) {
      copy(overlay, tree);
    }
    StandShell.git(tree, "init", "-q", "-b", "main");
    StandShell.git(tree, "add", ".");
    StandShell.git(
        tree,
        "-c",
        "user.name=seed",
        "-c",
        "user.email=seed@example.invalid",
        "commit",
        "-qm",
        "The seed");
    Files.createDirectories(paths.remote(project).getParent());
    StandShell.git(tree, "clone", "-q", "--bare", ".", paths.remote(project).toString());
    Files.createDirectories(paths.checkout(project).getParent());
    StandShell.git(
        tree, "clone", "-q", paths.remote(project).toString(), paths.checkout(project).toString());
  }

  private static void copy(Path from, Path to) throws IOException {
    List<Path> files;
    try (Stream<Path> walked = Files.walk(from)) {
      files = walked.filter(Files::isRegularFile).toList();
    }
    for (Path file : files) {
      Path placed = to.resolve(from.relativize(file).toString());
      Files.createDirectories(placed.getParent());
      Files.copy(file, placed, StandardCopyOption.REPLACE_EXISTING);
      if (file.getFileName().toString().endsWith(SCRIPT)) {
        Files.setPosixFilePermissions(placed, PosixFilePermissions.fromString("rwxr-xr-x"));
      }
    }
  }
}
