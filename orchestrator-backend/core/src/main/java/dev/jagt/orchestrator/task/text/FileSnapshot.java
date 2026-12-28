package dev.jagt.orchestrator.task.text;

import java.io.IOException;
import java.lang.ref.SoftReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import org.jspecify.annotations.Nullable;

/**
 * What one file held when last read, kept until its size or modification time changes. Heap
 * pressure may drop it: the next read then parses the file again.
 */
public final class FileSnapshot<T> {

  private @Nullable Stamp stamp;
  private SoftReference<T> value = new SoftReference<>(null);

  public synchronized T read(Path file, Reader<T> reader) throws IOException {
    Stamp now = Stamp.of(file);
    T held = value.get();
    if (held != null && now.equals(stamp)) {
      return held;
    }
    T read = reader.read(file);
    stamp = now;
    value = new SoftReference<>(read);
    return read;
  }

  public synchronized void remember(Path file, T written) throws IOException {
    stamp = Stamp.of(file);
    value = new SoftReference<>(written);
  }

  @FunctionalInterface
  public interface Reader<T> {
    T read(Path file) throws IOException;
  }

  private record Stamp(long size, FileTime modified) {

    static Stamp of(Path file) throws IOException {
      BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
      return new Stamp(attributes.size(), attributes.lastModifiedTime());
    }
  }
}
