package technical.maintainability.testability;

interface FakeShelves {

  interface Shelf {}

  interface Crate {}

  final class FakeShelf implements Shelf {}

  final class FakeCrate implements Crate {}

  final class FakeLoose {}

  abstract class ShelfContractTest {
    abstract Shelf shelf();
  }

  final class ShelfRun extends ShelfContractTest {
    @Override
    Shelf shelf() {
      return new FakeShelf();
    }
  }
}
