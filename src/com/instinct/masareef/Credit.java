package com.instinct.masareef;

/**
 * Credit-card billing cycle. Everything about the rule lives here so it can be swapped
 * when the billing cycle changes.
 *
 * Current billing rule: a purchase in month M is due on DUE_DAY of M+1.
 * If CUTOFF_DAY is set to a day of month, a purchase after that day rolls one more month.
 */
public final class Credit {

    /** Day of the month the payment is due (in the following month). */
    public static final int DUE_DAY = 25;

    /** -1 = the statement closes on the last day of the month (NBE rule, max 55 days). */
    public static final int STATEMENT_DAY = -1;

    /** 0 = no cutoff: every purchase rolls to the next month's due day. */
    public static final int CUTOFF_DAY = 0;

    private Credit() {}

    public static long dueDateFor(long purchaseTs) {
        return Maths.dueDateFor(purchaseTs, DUE_DAY, CUTOFF_DAY);
    }

    /** Human description of the rule, shown in the app. */
    public static String ruleText() {
        return "كشف الحساب بيقفل آخر الشهر، والسداد قبل يوم " + DUE_DAY + " الشهر اللي بعده";
    }
}
