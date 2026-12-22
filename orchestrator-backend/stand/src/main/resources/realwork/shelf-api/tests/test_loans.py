import unittest
from datetime import date, datetime, timedelta

from shelf import loans, store


class LoanTest(unittest.TestCase):
    def setUp(self):
        self.db = store.reset(":memory:")
        self.addCleanup(self.db.close)

    def test_a_book_is_on_loan_to_one_member(self):
        loans.lend(self.db, "m1", "b1", date(2026, 3, 2))

        with self.assertRaises(loans.Refused):
            loans.lend(self.db, "m2", "b1", date(2026, 3, 2))

    def test_a_member_holds_at_most_three_loans(self):
        loans.lend(self.db, "m1", "b1", date(2026, 3, 2))
        loans.lend(self.db, "m1", "b2", date(2026, 3, 2))
        loans.lend(self.db, "m1", "b3", date(2026, 3, 2))

        with self.assertRaises(loans.Refused):
            loans.lend(self.db, "m1", "b4", date(2026, 3, 2))

    def test_search_matches_a_title_prefix_in_its_case(self):
        self.assertEqual([book["id"] for book in loans.search(self.db, "Du")], ["b2", "b1"])
        self.assertEqual(loans.search(self.db, "du"), [])

    def test_search_answers_one_page(self):
        for number in range(30):
            loans.add_book(self.db, f"x{number}", f"Zen {number:02d}", "9780000000000")

        self.assertEqual(len(loans.search(self.db, "Zen")), 20)

    def test_a_loan_made_today_is_due_in_fourteen_days(self):
        loan = loans.lend(self.db, "m1", "b1", date.today())

        due = datetime.fromtimestamp(loan["due_at"]).date()
        self.assertEqual(due, date.today() + timedelta(days=14))

    def test_a_loan_is_renewed_once_for_another_period(self):
        loan = loans.lend(self.db, "m1", "b1", date(2026, 3, 2))

        renewed = loans.renew(self.db, loan["id"])

        self.assertEqual(renewed["due_at"] - loan["due_at"], 14 * 86400)
        with self.assertRaises(loans.Refused):
            loans.renew(self.db, loan["id"])

    def test_a_return_after_the_due_day_is_fined(self):
        loan = loans.lend(self.db, "m1", "b1", date(2026, 3, 2))

        answer = loans.give_back(self.db, loan["id"], date(2026, 3, 19))

        self.assertEqual(answer["fine_cents"], 150)

    def test_the_notice_names_each_overdue_loan(self):
        loans.lend(self.db, "m1", "b1", date(2026, 3, 2))

        notice = loans.notice(self.db, "m1", date(2026, 3, 18))

        self.assertEqual(notice, ["b1 is 2 days overdue, fine so far 100 cents"])

    def test_the_late_report_lists_members_with_an_overdue_loan(self):
        loans.lend(self.db, "m1", "b1", date(2026, 3, 2))
        loans.lend(self.db, "m2", "b2", date(2026, 3, 10))

        self.assertEqual(loans.late_members(self.db, date(2026, 3, 18)), ["m1"])

    def test_every_loan_renewal_and_return_adds_an_audit_row(self):
        loan = loans.lend(self.db, "m1", "b1", date(2026, 3, 2))
        loans.renew(self.db, loan["id"])
        loans.give_back(self.db, loan["id"], date(2026, 3, 3))

        actions = [row["action"] for row in self.db.execute("SELECT action FROM audit ORDER BY id")]
        self.assertEqual(actions, ["lend", "renew", "return"])


if __name__ == "__main__":
    unittest.main()
