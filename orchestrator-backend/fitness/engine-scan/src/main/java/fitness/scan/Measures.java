package fitness.scan;

import fitness.core.Direction;
import fitness.core.FitnessConfigException;
import fitness.core.FitnessFunction;
import fitness.core.Measurement;
import fitness.core.Project;
import fitness.core.Reason;
import fitness.scan.measure.Assertionless;
import fitness.scan.measure.Complexity;
import fitness.scan.measure.Duplication;
import fitness.scan.measure.Links;
import fitness.scan.measure.MockedTypes;
import fitness.scan.measure.Packages;
import fitness.scan.measure.Sentences;
import fitness.scan.measure.Texts;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.jspecify.annotations.Nullable;

final class Measures {

  private static final Map<String, Listing> LISTINGS =
      Map.of(
          "test:assertionless", Assertionless::tests,
          "link:unresolved", Links::unresolved,
          "link:nested", Links::nested);
  private static final Map<String, Sizing> SIZINGS =
      Map.of(
          "file:lines", Texts::fileLines,
          "section:lines", Texts::sectionLines,
          "line:characters", Texts::lineCharacters,
          "project:comment-percent", Texts::commentPercent,
          "sentence:words", Sentences::words,
          "method:cognitive-complexity", Complexity::cognitive,
          "duplicate:tokens", Duplication::tokens,
          "test:mocked-types", MockedTypes::perTest,
          "package:classes", Packages::classes);

  private Measures() {}

  static boolean hasListing(@Nullable Object per, String measure) {
    return LISTINGS.containsKey(per + ":" + measure);
  }

  static boolean hasSizing(@Nullable Object per, String measure) {
    return SIZINGS.containsKey(per + ":" + measure);
  }

  static Measurement measure(
      FitnessFunction function, Project project, List<Path> files, String measure) {
    Listing listing = LISTINGS.get(function.selectors().get("per") + ":" + measure);
    return listing == null
        ? sized(function, project, files, measure)
        : Measurement.of(listing.items(function, project, files));
  }

  private static Measurement sized(
      FitnessFunction function, Project project, List<Path> files, String measure) {
    if (!(function.selectors().get("per") instanceof String per)) {
      throw new FitnessConfigException(Reason.MISSING_KEY, function.id() + ".per");
    }
    Sizing sizing = SIZINGS.get(per + ":" + measure);
    if (sizing == null) {
      throw new FitnessConfigException(Reason.UNKNOWN_SELECTOR, function.id() + ".measure");
    }
    List<Sized> sizes = sizing.sizes(function, project, files);
    long limit = function.threshold().limit();
    boolean floor = function.threshold().direction() == Direction.MIN;
    List<String> flagged =
        sizes.stream()
            .filter(unit -> floor ? unit.size() < limit : unit.size() > limit)
            .map(unit -> unit.size() + " " + unit.label())
            .sorted()
            .toList();
    LongStream sizeValues = sizes.stream().mapToLong(Sized::size);
    long value = floor ? sizeValues.min().orElse(limit) : sizeValues.max().orElse(0);
    return new Measurement(value, flagged);
  }
}
