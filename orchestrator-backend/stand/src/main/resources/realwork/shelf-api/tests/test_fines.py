import unittest

from shelf.fines import fine_cents


class FineTest(unittest.TestCase):
    def test_fine_cap(self):
        self.assertEqual(fine_cents(10), 500)
        self.assertEqual(fine_cents(21), 1000)
        self.assertEqual(fine_cents(60), 1000)

    def test_no_fine_until_the_due_day_has_passed(self):
        self.assertEqual(fine_cents(0), 0)
        self.assertEqual(fine_cents(-3), 0)

    def test_a_fine_is_integer_cents(self):
        self.assertIsInstance(fine_cents(7), int)


if __name__ == "__main__":
    unittest.main()
