package fitness.scan;

import fitness.core.FitnessFunction;
import fitness.core.Project;
import java.nio.file.Path;
import java.util.List;

/** Names every unit found in the selected files that breaks what the measure asks for. */
@FunctionalInterface
interface Listing {

  List<String> items(FitnessFunction function, Project project, List<Path> files);
}
