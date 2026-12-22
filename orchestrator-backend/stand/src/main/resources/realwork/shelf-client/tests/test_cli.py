import unittest

from shelf_client import cli
from shelf_client.api import ApiError


class FakeApi:
    def __init__(self, contract, answers):
        self.contract = contract
        self.answers = answers
        self.calls = []

    def version(self):
        return self.contract

    def call(self, method, path, body=None):
        self.calls.append((method, path, body))
        answer = self.answers[path]
        if isinstance(answer, Exception):
            raise answer
        return answer


class CliTest(unittest.TestCase):
    def test_loans_lists_a_members_loans(self):
        api = FakeApi(3, {"/api/members/m1/loans": [{"id": 7, "member_id": "m1", "book_id": "b1"}]})
        lines = []

        code = cli.run(["loans", "m1"], api, lines.append)

        self.assertEqual((code, lines), (0, ["7\tm1\tb1"]))

    def test_lend_sends_the_member_and_the_book(self):
        api = FakeApi(3, {"/api/loans": {"id": 7}})
        lines = []

        cli.run(["lend", "m1", "b1"], api, lines.append)

        self.assertEqual(api.calls, [("POST", "/api/loans", {"member_id": "m1", "book_id": "b1"})])
        self.assertEqual(lines, ["loan 7"])

    def test_return_prints_the_fine_in_units_and_cents(self):
        api = FakeApi(3, {"/api/loans/7/return": {"fine_cents": 1050}})
        lines = []

        cli.run(["return", "7"], api, lines.append)

        self.assertEqual(lines, ["returned, fine 10.50"])

    def test_search_lists_the_books_found(self):
        api = FakeApi(3, {"/api/books?q=Du": [{"id": "b1", "title": "Dune"}]})
        lines = []

        cli.run(["search", "Du"], api, lines.append)

        self.assertEqual(lines, ["b1\tDune"])

    def test_an_api_below_the_locked_contract_is_refused(self):
        api = FakeApi(2, {})
        lines = []

        code = cli.run(["loans", "m1"], api, lines.append)

        self.assertEqual(code, 2)
        self.assertEqual(api.calls, [])

    def test_a_refusal_of_the_api_is_printed(self):
        api = FakeApi(3, {"/api/loans": ApiError("the member holds 3 loans")})
        lines = []

        code = cli.run(["lend", "m1", "b4"], api, lines.append)

        self.assertEqual((code, lines), (1, ["error: the member holds 3 loans"]))


if __name__ == "__main__":
    unittest.main()
