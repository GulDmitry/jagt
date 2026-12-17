package fitness.archunit.port.inner;

@FunctionalInterface
interface FlaggedInnerPort {

  void launch(boolean loud);
}
