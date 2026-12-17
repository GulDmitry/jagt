package dev.jagt.orchestrator.adapter.agent;

import java.util.Optional;
import java.util.Set;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * What one line of a Claude session log says: who typed it, what was spoken, whether it ends a
 * turn.
 */
public final class TranscriptEntries {

  private static final String TEXT_BLOCK = "text";
  private static final JsonMapper JSON = new JsonMapper();

  private TranscriptEntries() {}

  public static boolean endsTurn(String line) {
    if (!line.contains("end_turn") && !line.contains("turn_duration")) {
      return false;
    }
    JsonNode entry = JSON.readTree(line);
    String type = entry.path("type").asString("");
    return ("assistant".equals(type)
            && "end_turn".equals(entry.path("message").path("stop_reason").asString("")))
        || ("system".equals(type) && "turn_duration".equals(entry.path("subtype").asString("")));
  }

  public static Optional<String> spoken(String line, Set<String> typedByJagt) {
    Optional<String> human = typed(line);
    if (human.isPresent()) {
      return human
          .map(text -> cut(text, typedByJagt))
          .filter(text -> !text.isEmpty())
          .map(text -> "human: " + oneLine(text));
    }
    if (!line.contains("\"assistant\"")) {
      return Optional.empty();
    }
    try {
      JsonNode entry = JSON.readTree(line);
      if (!"assistant".equals(entry.path("type").asString(""))) {
        return Optional.empty();
      }
      StringBuilder text = new StringBuilder();
      entry
          .path("message")
          .path("content")
          .forEach(block -> {
            if (TEXT_BLOCK.equals(block.path("type").asString(""))) {
              text.append(block.path("text").asString(""));
            }
          });
      return text.toString().isBlank()
          ? Optional.empty()
          : Optional.of("assistant: " + oneLine(text.toString()));
    } catch (JacksonException _) {
      return Optional.empty();
    }
  }

  private static String oneLine(String text) {
    return text.strip().replaceAll("\\s*\\R\\s*", " / ");
  }

  public static Optional<String> typed(String line) {
    if (!line.contains("\"human\"")) {
      return Optional.empty();
    }
    JsonNode entry;
    try {
      entry = JSON.readTree(line);
    } catch (JacksonException _) {
      return Optional.empty();
    }
    if (!"cli".equals(entry.path("entrypoint").asString(""))) {
      return Optional.empty();
    }
    String type = entry.path("type").asString("");
    if ("user".equals(type) && byHuman(entry)) {
      return Optional.of(text(entry.path("message").path("content")));
    }
    return queuedPrompt(entry, type);
  }

  private static Optional<String> queuedPrompt(JsonNode entry, String type) {
    JsonNode queued = entry.path("attachment");
    if ("attachment".equals(type)
        && "queued_command".equals(queued.path("type").asString(""))
        && "prompt".equals(queued.path("commandMode").asString(""))
        && byHuman(queued)) {
      return Optional.of(text(queued.path("prompt")));
    }
    return Optional.empty();
  }

  private static boolean byHuman(JsonNode entry) {
    return "human".equals(entry.path("origin").path("kind").asString(""));
  }

  private static String text(JsonNode content) {
    if (content.isString()) {
      return content.asString();
    }
    StringBuilder text = new StringBuilder();
    content.forEach(block -> text.append(block.path("text").asString("")));
    return text.toString();
  }

  public static String cut(String text, Set<String> typedByJagt) {
    String left = text;
    for (String line : typedByJagt) {
      left = line == null || line.isEmpty() ? left : left.replace(line, "");
    }
    return left.strip();
  }
}
