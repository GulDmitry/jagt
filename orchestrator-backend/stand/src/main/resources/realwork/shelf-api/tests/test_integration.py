import unittest
from datetime import date

from shelf import loans, store
from tests.shared_db import PATH


class LoanRoundTripTest(unittest.TestCase):
    def test_a_member_borrows_and_returns_a_book(self):
        db = store.connect(PATH)
        self.addCleanup(db.close)
        self.assertEqual(loans.loans_of(db, "m1"), [])

        loan = loans.lend(db, "m1", "b1", date(2026, 3, 2))
        answer = loans.give_back(db, loan["id"], date(2026, 3, 18))

        self.assertEqual(answer["fine_cents"], 100)
        self.assertEqual(loans.loans_of(db, "m1"), [])


if __name__ == "__main__":
    unittest.main()
