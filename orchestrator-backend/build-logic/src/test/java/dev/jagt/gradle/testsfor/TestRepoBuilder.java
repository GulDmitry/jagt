package dev.jagt.gradle.testsfor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

record TestRepoBuilder(Path root) {

  static TestRepoBuilder in(Path root) {
    return new TestRepoBuilder(root);
  }

  TestRepoBuilder file(String path, String content) throws IOException {
    Files.createDirectories(root.resolve(path).getParent());
    Files.writeString(root.resolve(path), content);
    return this;
  }

  TestRepoBuilder settings() throws IOException {
    return file(
        "orchestrator-backend/settings.gradle",
        """
        includeBuild 'build-logic'
        includeBuild 'fitness'
        include 'statechart'
        include 'core'
        include 'usecase'
        include 'adapter'
        include 'surface'
        include 'stand'
        """);
  }

  TestsFor trackedAtTheTop() throws IOException, InterruptedException {
    new ProcessBuilder("git", "-C", root.toString(), "init", "-q").start().waitFor();
    new ProcessBuilder("git", "-C", root.toString(), "add", "-A").start().waitFor();
    return TestsFor.in(root, new Timeout("timeout"));
  }

  TestsFor committed() throws IOException, InterruptedException {
    TestsFor testsFor = tracked();
    new ProcessBuilder(
            "git",
            "-C",
            root.toString(),
            "-c",
            "user.name=t",
            "-c",
            "user.email=t@t.t",
            "commit",
            "-q",
            "-m",
            "base")
        .start()
        .waitFor();
    return testsFor;
  }

  TestsFor tracked() throws IOException, InterruptedException {
    return trackedWith(new Timeout("timeout"));
  }

  TestsFor trackedWith(Timeout timeout) throws IOException, InterruptedException {
    Files.createDirectories(root.resolve("orchestrator-backend"));
    new ProcessBuilder("git", "-C", root.toString(), "init", "-q").start().waitFor();
    new ProcessBuilder("git", "-C", root.toString(), "add", "-A").start().waitFor();
    return TestsFor.in(root.resolve("orchestrator-backend"), timeout);
  }
}
