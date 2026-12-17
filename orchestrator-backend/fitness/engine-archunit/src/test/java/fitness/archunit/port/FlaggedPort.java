package fitness.archunit.port;

@FunctionalInterface
interface FlaggedPort {

  void launch(boolean planMode);
}
