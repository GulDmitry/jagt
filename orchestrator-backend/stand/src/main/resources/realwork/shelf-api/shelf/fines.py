RATE_CENTS = 50
CAP_CENTS = 1000
CAP_DAYS = CAP_CENTS // RATE_CENTS


def fine_cents(days_overdue):
    if days_overdue < CAP_DAYS:
        return max(days_overdue, 0) * RATE_CENTS
    if days_overdue > CAP_DAYS:
        return CAP_CENTS
    return 0
