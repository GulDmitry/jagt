package dev.jagt.orchestrator.stand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

final class JsonFolder {

  private final ObjectMapper mapper = JsonMapper.builder().build();
  private final Path directory;

  JsonFolder(Path directory) {
    this.directory = directory;
  }

  ObjectNode object() {
    return mapper.createObjectNode();
  }

  boolean exists(String name) {
    return Files.exists(directory.resolve(name));
  }

  ObjectNode read(String name) {
    return (ObjectNode) mapper.readTree(directory.resolve(name).toFile());
  }

  void write(String name, ObjectNode content) {
    mapper.writerWithDefaultPrettyPrinter().writeValue(directory.resolve(name).toFile(), content);
  }

  ArrayNode readAll() {
    ArrayNode all = mapper.createArrayNode();
    try (Stream<Path> files = Files.list(directory)) {
      files
          .filter(f -> f.toString().endsWith(".json"))
          .sorted()
          .forEach(f -> all.add(read(f.getFileName().toString())));
    } catch (IOException e) {
      throw new StandFailure("cannot list " + directory, e);
    }
    return all;
  }

  List<JsonNode> readAllById() {
    List<JsonNode> all = new ArrayList<>();
    readAll().forEach(all::add);
    all.sort(Comparator.comparingInt(entry -> entry.path("id").asInt()));
    return all;
  }
}
