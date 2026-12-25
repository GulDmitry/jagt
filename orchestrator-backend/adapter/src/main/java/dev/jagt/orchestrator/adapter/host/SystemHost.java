package dev.jagt.orchestrator.adapter.host;

import dev.jagt.orchestrator.port.host.HostMachine;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

@Component
public class SystemHost implements HostMachine {

  private final CgroupLimits cgroup = new CgroupLimits(Path.of("/sys/fs/cgroup"));

  @Override
  public Limits limits() {
    return cgroup.limits();
  }

  @Override
  public String osName() {
    return System.getProperty("os.name", "");
  }

  @Override
  public Path home() {
    return Path.of(System.getProperty("user.home"));
  }

  @Override
  public List<Path> toolStateDirs() {
    Path home = home();
    return Stream.of(".gradle", ".m2", ".npm", ".cache", ".kube", ".docker")
        .map(home::resolve)
        .toList();
  }

  @Override
  public Path workingDir() {
    return Path.of(System.getProperty("user.dir"));
  }

  @Override
  public Path temp() {
    return Path.of(System.getProperty("java.io.tmpdir"));
  }

  @Override
  public Optional<String> env(String name) {
    return Optional.ofNullable(System.getenv(name));
  }

  @Override
  public boolean onPath(String name) {
    return Executables.onPath(name);
  }

  @Override
  public String resolve(String name) {
    return Executables.resolve(name, applicationDirs());
  }

  @Override
  public List<Path> applicationDirs() {
    return Executables.applicationDirs(System.getProperty("user.home"));
  }

  @Override
  public Optional<Path> jar() {
    return Optional.ofNullable(
        ClassPathJar.of(System.getProperty("java.class.path"), Files::isRegularFile));
  }
}
