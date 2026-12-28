package dev.jagt.orchestrator.job.codereview.request;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** The short digests that name a note, an answer, a brief or a ledger file. */
public final class Digests {

  private static final int LENGTH = 16;

  private Digests() {}

  /** The short digest that makes a note, an answer or a brief the same one in a later run. */
  public static String of(String... parts) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-256")
              .digest(String.join("\u0000", parts).getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash).substring(0, LENGTH);
    } catch (NoSuchAlgorithmException missing) {
      throw new IllegalStateException(
          "SHA-256 is part of every JVM, parts: " + parts.length, missing);
    }
  }
}
