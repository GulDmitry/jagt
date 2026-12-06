package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class ContainerInspection implements UnitInspection {

  private final Path root;
  private final ComposeProject compose;
  private final Path dataDir;
  private final Path stateFile;

  ContainerInspection(Path root, ComposeProject compose) {
    this.root = root;
    this.compose = compose;
    this.dataDir = root.resolve("jagt");
    this.stateFile = dataDir.resolve("state.json");
  }

  @Override
  public Path data() {
    return root;
  }

  @Override
  public StandShell.Result exec(String... command) {
    return compose.exec(command);
  }

  @Override
  public String log() {
    return compose.run("logs", "--no-color").output();
  }

  @Override
  public void logs() {
    try {
      Files.writeString(root.resolve("jagt.out"), compose.run("logs", "--no-color").output());
    } catch (IOException e) {
      throw new StandFailure("cannot write the container log under " + root, e);
    }
  }

  @Override
  public String state() {
    StandShell.Result copied = copyState();
    if (copied.exit() != 0) {
      throw new StandFailure("cannot read state.json of " + root + ": " + copied.output());
    }
    try {
      return Files.readString(stateFile);
    } catch (IOException e) {
      throw new StandFailure("cannot read " + stateFile + " of " + root, e);
    }
  }

  @Override
  public void harvest() {
    copyState();
  }

  StandShell.Result prepareData() {
    makeDataDir();
    String data = dataDir.toString();
    return compose.run(
        "run",
        "--rm",
        "--no-deps",
        "-T",
        "--user",
        "0",
        "--entrypoint",
        "sh",
        "jagt",
        "-c",
        "mkdir -p " + data + " && chmod 0777 " + data);
  }

  private void makeDataDir() {
    try {
      Files.createDirectories(dataDir);
    } catch (IOException e) {
      throw new StandFailure("cannot make " + dataDir + " for " + root, e);
    }
  }

  private StandShell.Result copyState() {
    makeDataDir();
    return compose.run("cp", "jagt:" + stateFile, stateFile.toString());
  }
}
