package dev.jagt.orchestrator.guard.tree;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The whole reads a session and its agents made: a Read with {@code offset} or {@code limit} opens
 * a file, it does not read it. Only the bytes a transcript gained since the last call are scanned;
 * the answer comes from an index kept in the state directory, so a call costs the same whatever a
 * transcript weighs.
 */
public final class ReadIndex {

  private static final int CHUNK = 8 * 1024 * 1024;
  private static final String MARKER = "\"file_path\"";
  private static final Pattern READ =
      Pattern.compile(
          "\"name\": ?\"Read\", ?\"input\": ?"
              + "(\\{[^{}\\n]*\"file_path\": ?\"([^\"]*)\"[^{}\\n]*\\})");

  private final Path state;

  public ReadIndex(Path state) {
    this.state = state;
  }

  public List<String> wholeReads(Path transcript) throws IOException {
    Files.createDirectories(state);
    String key = transcript.getFileName().toString();
    Path offsetsFile = state.resolve(key + ".offsets");
    Path readsFile = state.resolve(key + ".reads");
    Map<String, Long> offsets = loadOffsets(offsetsFile);
    List<Path> sources = sources(transcript);
    if (shrunk(offsets, sources)) {
      offsets.clear();
      Files.deleteIfExists(readsFile);
    }
    List<String> gained = new ArrayList<>();
    for (Path source : sources) {
      long from = offsets.getOrDefault(source.toString(), 0L);
      offsets.put(source.toString(), scan(source, from, gained));
    }
    if (!gained.isEmpty()) {
      Files.write(
          readsFile,
          gained,
          StandardCharsets.UTF_8,
          StandardOpenOption.CREATE,
          StandardOpenOption.APPEND);
    }
    saveOffsets(offsetsFile, offsets);
    return Files.isReadable(readsFile) ? Files.readAllLines(readsFile) : List.of();
  }

  private static List<Path> sources(Path transcript) throws IOException {
    List<Path> sources = new ArrayList<>(List.of(transcript));
    String name = transcript.getFileName().toString();
    Path agents = transcript.resolveSibling(name.replaceAll("\\.jsonl$", "")).resolve("subagents");
    if (Files.isDirectory(agents)) {
      try (DirectoryStream<Path> files = Files.newDirectoryStream(agents, "*.jsonl")) {
        files.forEach(sources::add);
      }
    }
    return sources;
  }

  private static boolean shrunk(Map<String, Long> offsets, List<Path> sources) throws IOException {
    for (Path source : sources) {
      if (offsets.getOrDefault(source.toString(), 0L) > Files.size(source)) {
        return true;
      }
    }
    return false;
  }

  private static long scan(Path source, long start, List<String> gained) throws IOException {
    long size = Files.size(source);
    long from = start;
    try (RandomAccessFile file = new RandomAccessFile(source.toFile(), "r")) {
      while (from < size) {
        String text = chunk(file, from, size);
        int lastLine = text.lastIndexOf('\n');
        if (lastLine < 0 && from + text.length() >= size) {
          break;
        }
        collect(text.substring(0, lastLine + 1), gained);
        from += lastLine < 0 ? text.length() : lastLine + 1;
      }
    }
    return from;
  }

  private static String chunk(RandomAccessFile file, long from, long size) throws IOException {
    byte[] bytes = new byte[(int) Math.min(CHUNK, size - from)];
    file.seek(from);
    file.readFully(bytes);
    return StandardCharsets.ISO_8859_1.decode(ByteBuffer.wrap(bytes)).toString();
  }

  private static void collect(String lines, List<String> gained) {
    for (String line : (Iterable<String>) lines.lines()::iterator) {
      if (!line.contains(MARKER)) {
        continue;
      }
      Matcher read = READ.matcher(line);
      while (read.find()) {
        boolean ranged =
            read.group(1).contains("\"offset\"") || read.group(1).contains("\"limit\"");
        if (!ranged) {
          gained.add(
              new String(
                  read.group(2).getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8));
        }
      }
    }
  }

  private static Map<String, Long> loadOffsets(Path file) throws IOException {
    Map<String, Long> offsets = new LinkedHashMap<>();
    if (!Files.isReadable(file)) {
      return offsets;
    }
    for (String line : Files.readAllLines(file)) {
      int tab = line.indexOf('\t');
      if (tab > 0) {
        offsets.put(line.substring(tab + 1), Long.parseLong(line.substring(0, tab)));
      }
    }
    return offsets;
  }

  private static void saveOffsets(Path file, Map<String, Long> offsets) throws IOException {
    List<String> lines = new ArrayList<>();
    offsets.forEach((source, offset) -> lines.add(offset + "\t" + source));
    Files.write(file, lines, StandardCharsets.UTF_8);
  }
}
