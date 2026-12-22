package dev.jagt.gradle.quick;

import org.gradle.api.provider.ProviderFactory;
import org.jspecify.annotations.Nullable;

/** Whether the build got `-Pquick`, which leaves the slow gates to the release gate. */
public final class QuickRun {

  private QuickRun() {}

  public static boolean requested(ProviderFactory providers) {
    return isOn(providers.gradleProperty("quick").getOrNull());
  }

  static boolean isOn(@Nullable String property) {
    return property != null && !"false".equals(property);
  }
}
