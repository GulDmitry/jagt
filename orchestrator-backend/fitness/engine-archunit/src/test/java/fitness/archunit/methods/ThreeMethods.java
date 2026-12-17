package fitness.archunit.methods;

import java.util.List;

public interface ThreeMethods {

  default List<String> names() {
    return List.of(String.valueOf(hidden()));
  }

  void rename(String name);

  private int hidden() {
    return List.of(1).stream().map(n -> n + 1).findFirst().orElse(0);
  }
}
