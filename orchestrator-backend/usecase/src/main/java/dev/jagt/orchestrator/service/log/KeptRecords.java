package dev.jagt.orchestrator.service.log;

import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.text.AtomicFiles;
import java.io.IOException;
import java.nio.file.Path;

/** The one place a record jagt keeps is written: whole or not at all, and the answer says which. */
public final class KeptRecords {

  private KeptRecords() {}

  public static Writing write(Path file, String content) {
    try {
      AtomicFiles.write(file, content);
      return new Writing.Written();
    } catch (IOException unwritable) {
      return new Writing.Unwritten(unwritable.toString());
    }
  }

  public static Writing write(Path file, byte[] content) {
    try {
      AtomicFiles.write(file, content);
      return new Writing.Written();
    } catch (IOException unwritable) {
      return new Writing.Unwritten(unwritable.toString());
    }
  }

  /** The file as it stands plus the lines, replaced whole. */
  public static Writing append(Path file, String lines) {
    try {
      AtomicFiles.append(file, lines);
      return new Writing.Written();
    } catch (IOException unwritable) {
      return new Writing.Unwritten(unwritable.toString());
    }
  }
}
