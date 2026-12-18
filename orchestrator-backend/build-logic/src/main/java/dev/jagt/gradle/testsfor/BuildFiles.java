package dev.jagt.gradle.testsfor;

import static dev.jagt.gradle.testsfor.Layout.like;

final class BuildFiles {

  private BuildFiles() {}

  static boolean is(String path) {
    return like(path, "*.gradle", "*/gradle/*", "build-logic/*", "*/build-logic/*");
  }
}
