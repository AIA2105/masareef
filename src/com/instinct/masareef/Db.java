package com.instinct.masareef;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** All local storage. No network, no cloud. */
public class Db extends SQLiteOpenHelper {

    public static final String NAME = "masareef.db";

    /** The schema this build understands. A backup from a newer one is refused, not opened. */
    public static final int SCHEMA = 15;
    private static Db instance;

    public static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private final Context appCtx;

    /**
     * Runs body inside one database transaction: every write inside it lands, or none of it
     * does. Nested calls join the outer transaction instead of opening a second one, so the
     * public methods below can call each other freely.
     */
    private void inTx(Runnable body) {
        SQLiteDatabase d = getWritableDatabase();
        if (d.inTransaction()) {
            body.run();
            return;
        }
        d.beginTransaction();
        try {
            body.run();
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    private Db(Context c) {
        super(c, NAME, null, SCHEMA);
        appCtx = c;
    }

    // ---------- models ----------
    public static class Account {
        public long id;
        public String name = "";
        public String type = "cash";   // cash | wallet | bank | card
        public double balance;         // personal accounts
        public double limit;           // card only
        public double outstanding;     // card only, computed from opening + open items
        public double opening;         // card only, what he says he already owed
        public double openingOpen;     // card only, how much of that is still owed
        public boolean isCard() { return "card".equals(type); }
    }

    public static class Txn {
        public long id;
        public long accountId;
        public String accountName = "";
        public String kind = "expense";  // expense | income | repay
        public double amount;
        public String category = "";
        public String note = "";
        public long ts;
        public long recurringId;
        public long dueTs;      // card expenses only
        public boolean settled; // card expenses only
        public boolean accounted = true;  // false = does not touch any balance
        public long toAcc;                // transfers: destination account
        public String instGroup = "";     // installments: shared group id
        public int instNo;                // installments: 1..instTotal
        public int instTotal;
        public long catId;
        public boolean countNow = true;   // card purchases: counted now or at settlement
        public long deletedTs;            // > 0 means it sits in the trash
        public long linkAcc;              // the account this movement was paired with
        public double paid;               // card items: how much of it has been paid
        public long paidAcc;              // card items: which account the settlement came from
        public long debtId;               // the debt this settlement belongs to
        public long claimId;              // the company claim this money row belongs to

        public Txn copy() {
            Txn t = new Txn();
            t.id = id; t.accountId = accountId; t.accountName = accountName; t.kind = kind;
            t.amount = amount; t.category = category; t.note = note; t.ts = ts;
            t.recurringId = recurringId; t.dueTs = dueTs; t.settled = settled;
            t.accounted = accounted; t.toAcc = toAcc; t.instGroup = instGroup;
            t.instNo = instNo; t.instTotal = instTotal; t.catId = catId;
            t.countNow = countNow; t.deletedTs = deletedTs; t.linkAcc = linkAcc; t.paid = paid;
            t.paidAcc = paidAcc; t.debtId = debtId; t.claimId = claimId;
            return t;
        }
    }

    public static class Debt {
        public long id;
        public String direction = "in";  // in = money owed to me, out = money I owe
        public String person = "";
        public double amount;
        public double paid;
        public long dueTs;
        public String note = "";
        public boolean done;
    }

    public static class Recur {
        public long id;
        public String name = "";
        public double amount;
        public String kind = "bill";     // bill | sub
        public int dueDay = 1;
        public long accountId;
        public String note = "";
        public boolean active = true;
        public String lastPaidMonth = "";
        public String partMonth = "";
        public double partPaid;
    }

    /** A work expense the company owes him: money he paid and gets back, or money that
     *  arrives with no payment from him at all. Never spending, never income. */
    public static class Claim {
        public long id;
        public String kind = "paid";      // paid = I paid it | free = no payment from me
        public String name = "";
        public double amount;
        public long accountId;            // what it was paid from; 0 for the free kind
        public String state = "paper";    // paid: paper|waiting|settled  free: expected|settled
        public long createdTs;
        public long submittedTs;          // the day he handed the paperwork in
        public long expectedTs;           // free kind only: when it is due to come down
        public long settledTs;
        public long settleAcc;
        public String note = "";
        public long txnId;                // the money row this claim owns
        public boolean isPaid() { return !"free".equals(kind); }
        public boolean isSettled() { return "settled".equals(state); }
    }

    // ---------- schema ----------
    @Override
    public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE accounts(_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL,"
                + " type TEXT NOT NULL, balance REAL NOT NULL DEFAULT 0,"
                + " credit_limit REAL NOT NULL DEFAULT 0, outstanding REAL NOT NULL DEFAULT 0,"
                + " opening REAL NOT NULL DEFAULT 0,"
                + " hidden INTEGER NOT NULL DEFAULT 0,"
                + " sort INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE TABLE IF NOT EXISTS points(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " person TEXT NOT NULL, amount REAL NOT NULL, dir TEXT NOT NULL,"
                    + " occasion TEXT, note TEXT, ts INTEGER NOT NULL,"
                    + " deleted_ts INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE INDEX IF NOT EXISTS idx_points_person ON points(person, deleted_ts)");
        d.execSQL("CREATE TABLE txns(_id INTEGER PRIMARY KEY AUTOINCREMENT, account_id INTEGER NOT NULL,"
                + " kind TEXT NOT NULL, amount REAL NOT NULL, category TEXT, note TEXT,"
                + " ts INTEGER NOT NULL, recurring_id INTEGER NOT NULL DEFAULT 0,"
                + " link_acc INTEGER NOT NULL DEFAULT 0, due_ts INTEGER NOT NULL DEFAULT 0,"
                + " settled INTEGER NOT NULL DEFAULT 0,"
                + " accounted INTEGER NOT NULL DEFAULT 1, to_acc INTEGER NOT NULL DEFAULT 0,"
                + " inst_group TEXT, inst_no INTEGER NOT NULL DEFAULT 0,"
                + " inst_total INTEGER NOT NULL DEFAULT 0, cat_id INTEGER NOT NULL DEFAULT 0,"
                + " count_now INTEGER NOT NULL DEFAULT 1, deleted_ts INTEGER NOT NULL DEFAULT 0,"
                + " paid REAL NOT NULL DEFAULT 0, debt_id INTEGER NOT NULL DEFAULT 0,"
                + " paid_acc INTEGER NOT NULL DEFAULT 0, claim_id INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE TABLE categories(_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL,"
                + " color INTEGER NOT NULL DEFAULT 0, icon TEXT NOT NULL DEFAULT 'tag',"
                + " kind TEXT NOT NULL DEFAULT 'expense', sort INTEGER NOT NULL DEFAULT 0,"
                + " active INTEGER NOT NULL DEFAULT 1)");
        d.execSQL("CREATE TABLE budgets(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " cat_id INTEGER NOT NULL, amount REAL NOT NULL DEFAULT 0,"
                + " active INTEGER NOT NULL DEFAULT 1)");
        d.execSQL("CREATE TABLE debts(_id INTEGER PRIMARY KEY AUTOINCREMENT, direction TEXT NOT NULL,"
                + " person TEXT NOT NULL, amount REAL NOT NULL, paid REAL NOT NULL DEFAULT 0,"
                + " due_ts INTEGER NOT NULL DEFAULT 0, note TEXT, done INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE TABLE recurring(_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL,"
                + " amount REAL NOT NULL, kind TEXT NOT NULL, due_day INTEGER NOT NULL DEFAULT 1,"
                + " account_id INTEGER NOT NULL DEFAULT 0, note TEXT, active INTEGER NOT NULL DEFAULT 1,"
                + " last_paid_month TEXT, part_month TEXT, part_paid REAL NOT NULL DEFAULT 0)");
        d.execSQL("CREATE TABLE settings(k TEXT PRIMARY KEY, v TEXT)");
        d.execSQL("CREATE INDEX idx_txns_ts ON txns(ts)");
        d.execSQL("CREATE INDEX idx_txns_acc ON txns(account_id)");
        d.execSQL("CREATE INDEX idx_txns_state ON txns(kind, accounted, deleted_ts)");
        d.execSQL("CREATE TABLE claims(_id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL,"
                + " name TEXT NOT NULL, amount REAL NOT NULL, account_id INTEGER NOT NULL DEFAULT 0,"
                + " state TEXT NOT NULL, created_ts INTEGER NOT NULL DEFAULT 0,"
                + " submitted_ts INTEGER NOT NULL DEFAULT 0, expected_ts INTEGER NOT NULL DEFAULT 0,"
                + " settled_ts INTEGER NOT NULL DEFAULT 0, settle_acc INTEGER NOT NULL DEFAULT 0,"
                + " note TEXT, txn_id INTEGER NOT NULL DEFAULT 0, deleted_ts INTEGER NOT NULL DEFAULT 0)");
        d.execSQL("CREATE INDEX idx_claims_open ON claims(kind, state, deleted_ts)");
        // one item, several receipts: the item keeps the running total, the receipts carry the
        // money. A receipt is the only thing that moves an account, so the total can never
        // disagree with the rows under it.
        d.execSQL("CREATE TABLE claim_receipts(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " claim_id INTEGER NOT NULL, amount REAL NOT NULL,"
                + " account_id INTEGER NOT NULL DEFAULT 0, ts INTEGER NOT NULL DEFAULT 0,"
                + " note TEXT, txn_id INTEGER NOT NULL DEFAULT 0,"
                + " deleted_ts INTEGER NOT NULL DEFAULT 0,"
                + " kind TEXT NOT NULL DEFAULT 'bill')");
        d.execSQL("CREATE INDEX idx_claim_receipts ON claim_receipts(claim_id, deleted_ts)");

        // starter accounts so the app is usable immediately
        insertAccountRaw(d, "كاش", "cash", 0, 0, 0, 1);
        insertAccountRaw(d, "محفظة إلكترونية", "wallet", 0, 0, 0, 2);
        insertAccountRaw(d, "حساب بنكي", "bank", 0, 0, 0, 3);
        insertAccountRaw(d, "كريدت كارد", "card", 0, 0, 0, 4);
        seedCategories(d);
    }

    @Override
    public void onUpgrade(SQLiteDatabase d, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            d.execSQL("ALTER TABLE txns ADD COLUMN due_ts INTEGER NOT NULL DEFAULT 0");
            d.execSQL("ALTER TABLE txns ADD COLUMN settled INTEGER NOT NULL DEFAULT 0");
        }
        if (oldVersion < 3) {
            d.execSQL("ALTER TABLE txns ADD COLUMN accounted INTEGER NOT NULL DEFAULT 1");
            d.execSQL("ALTER TABLE txns ADD COLUMN to_acc INTEGER NOT NULL DEFAULT 0");
            d.execSQL("ALTER TABLE txns ADD COLUMN inst_group TEXT");
            d.execSQL("ALTER TABLE txns ADD COLUMN inst_no INTEGER NOT NULL DEFAULT 0");
            d.execSQL("ALTER TABLE txns ADD COLUMN inst_total INTEGER NOT NULL DEFAULT 0");
            d.execSQL("ALTER TABLE txns ADD COLUMN cat_id INTEGER NOT NULL DEFAULT 0");
            d.execSQL("CREATE TABLE IF NOT EXISTS categories(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " name TEXT NOT NULL, color INTEGER NOT NULL DEFAULT 0,"
                    + " icon TEXT NOT NULL DEFAULT 'tag', kind TEXT NOT NULL DEFAULT 'expense',"
                    + " sort INTEGER NOT NULL DEFAULT 0, active INTEGER NOT NULL DEFAULT 1)");
            d.execSQL("CREATE TABLE IF NOT EXISTS budgets(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " cat_id INTEGER NOT NULL, amount REAL NOT NULL DEFAULT 0,"
                    + " active INTEGER NOT NULL DEFAULT 1)");
            seedCategories(d);
        }
        if (oldVersion < 6) {
            // card debt becomes derived from its items, so any drifting stored figure is dropped
            d.execSQL("ALTER TABLE accounts ADD COLUMN opening REAL NOT NULL DEFAULT 0");
            d.execSQL("UPDATE accounts SET outstanding=0 WHERE type='card'");
        }
        if (oldVersion < 5) {
            d.execSQL("ALTER TABLE txns ADD COLUMN debt_id INTEGER NOT NULL DEFAULT 0");
            d.execSQL("ALTER TABLE recurring ADD COLUMN part_month TEXT");
            d.execSQL("ALTER TABLE recurring ADD COLUMN part_paid REAL NOT NULL DEFAULT 0");
        }
        if (oldVersion < 4) {
            d.execSQL("ALTER TABLE txns ADD COLUMN count_now INTEGER NOT NULL DEFAULT 1");
            d.execSQL("ALTER TABLE txns ADD COLUMN deleted_ts INTEGER NOT NULL DEFAULT 0");
            d.execSQL("ALTER TABLE txns ADD COLUMN paid REAL NOT NULL DEFAULT 0");
        }
        if (oldVersion < 7) repairCardFigures(d);
        if (oldVersion < 9) movePostedSalaryToBank(d);
        if (oldVersion < 10) {
            // an install that predates these never got them, so every path gets them here too
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_txns_ts ON txns(ts)");
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_txns_acc ON txns(account_id)");
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_txns_state ON txns(kind, accounted, deleted_ts)");
        }
        if (oldVersion < 8) {
            d.execSQL("ALTER TABLE txns ADD COLUMN paid_acc INTEGER NOT NULL DEFAULT 0");
            repairCardFigures(d);   // rebuilding also records where each settlement came from
        }
        if (oldVersion < 11) {
            d.execSQL("CREATE TABLE IF NOT EXISTS claims(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " kind TEXT NOT NULL, name TEXT NOT NULL, amount REAL NOT NULL,"
                    + " account_id INTEGER NOT NULL DEFAULT 0, state TEXT NOT NULL,"
                    + " created_ts INTEGER NOT NULL DEFAULT 0, submitted_ts INTEGER NOT NULL DEFAULT 0,"
                    + " expected_ts INTEGER NOT NULL DEFAULT 0, settled_ts INTEGER NOT NULL DEFAULT 0,"
                    + " settle_acc INTEGER NOT NULL DEFAULT 0, note TEXT,"
                    + " txn_id INTEGER NOT NULL DEFAULT 0, deleted_ts INTEGER NOT NULL DEFAULT 0)");
            d.execSQL("ALTER TABLE txns ADD COLUMN claim_id INTEGER NOT NULL DEFAULT 0");
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_claims_open ON claims(kind, state, deleted_ts)");
            // belt and braces: an install that somehow lost these still gets them here
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_txns_ts ON txns(ts)");
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_txns_acc ON txns(account_id)");
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_txns_state ON txns(kind, accounted, deleted_ts)");
        }
        if (oldVersion < 12) {
            d.execSQL("ALTER TABLE accounts ADD COLUMN hidden INTEGER NOT NULL DEFAULT 0");
        }
        if (oldVersion < 13) {
            d.execSQL("CREATE TABLE IF NOT EXISTS points(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " person TEXT NOT NULL, amount REAL NOT NULL, dir TEXT NOT NULL,"
                    + " occasion TEXT, note TEXT, ts INTEGER NOT NULL,"
                    + " deleted_ts INTEGER NOT NULL DEFAULT 0)");
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_points_person ON points(person, deleted_ts)");
        }
        if (oldVersion < 14) {
            d.execSQL("CREATE TABLE IF NOT EXISTS claim_receipts(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " claim_id INTEGER NOT NULL, amount REAL NOT NULL,"
                    + " account_id INTEGER NOT NULL DEFAULT 0, ts INTEGER NOT NULL DEFAULT 0,"
                    + " note TEXT, txn_id INTEGER NOT NULL DEFAULT 0,"
                    + " deleted_ts INTEGER NOT NULL DEFAULT 0)");
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_claim_receipts ON claim_receipts(claim_id, deleted_ts)");
            // every item that predates receipts becomes one holding the single receipt it
            // always was, so no money and no row is lost or counted twice
            d.execSQL("INSERT INTO claim_receipts(claim_id,amount,account_id,ts,note,txn_id)"
                    + " SELECT _id,amount,account_id,created_ts,note,txn_id FROM claims"
                    + " WHERE deleted_ts=0 AND amount>0");
        }
        if (oldVersion < 15) {
            // a receipt now says what paper it is: a فاتورة (bill) or a كشف (visit). Every
            // receipt that already exists was recorded without the question, and a bill is what
            // his paper mostly is, so the default answers for them and nothing else changes.
            d.execSQL("ALTER TABLE claim_receipts ADD COLUMN kind TEXT NOT NULL DEFAULT 'bill'");
        }
    }


    /**
     * A salary the app posted itself into the wrong account is moved to the bank, balance and
     * all, so the account it appears in matches where the money really went. Only rows the app
     * created are touched (they carry the fixed note), never one he typed himself.
     */
    private void movePostedSalaryToBank(SQLiteDatabase d) {
        long bank = 0;
        Cursor b = null;
        try {
            b = d.rawQuery("SELECT _id FROM accounts WHERE type='bank' ORDER BY sort,_id LIMIT 1",
                    null);
            if (b.moveToFirst()) bank = b.getLong(0);
        } catch (Exception ignored) {
            return;
        } finally {
            if (b != null) b.close();
        }
        if (bank == 0) return;

        List<double[]> rows = new ArrayList<double[]>();
        Cursor c = null;
        try {
            c = d.rawQuery("SELECT _id,account_id,amount FROM txns WHERE kind='income'"
                            + " AND category='مرتب' AND note='مرتب الدورة' AND deleted_ts=0"
                            + " AND accounted=1 AND account_id<>?",
                    new String[]{String.valueOf(bank)});
            while (c.moveToNext()) {
                rows.add(new double[]{c.getLong(0), c.getLong(1), c.getDouble(2)});
            }
            c.close();
            c = null;
            for (double[] r : rows) {
                long id = (long) r[0];
                long oldAcc = (long) r[1];
                double amount = r[2];
                d.execSQL("UPDATE accounts SET balance=balance-? WHERE _id=?",
                        new Object[]{amount, oldAcc});
                d.execSQL("UPDATE accounts SET balance=balance+? WHERE _id=?",
                        new Object[]{amount, bank});
                d.execSQL("UPDATE txns SET account_id=? WHERE _id=?", new Object[]{bank, id});
            }
        } catch (Exception ignored) {
            // a failed move leaves the salary where it is; it must never stop the app opening
        } finally {
            if (c != null) c.close();
        }
    }

    /**
     * Old builds wrote the paid figure straight onto a purchase and left it there when a
     * settlement was deleted, so the number and the list could disagree. Rebuild every card from
     * its live ledger once, so the first screen after the update already reads the same rows a
     * later edit will read.
     *
     * Runs from onUpgrade, so it must use the handle it is given: asking the helper for another
     * one here re-enters getDatabaseLocked while the upgrade transaction is still open, which
     * throws SQLiteDatabaseLockedException ("database is locked") and kills the app on launch.
     * Nothing in here may throw either - a card still derives its figure from its items, so a
     * failed repair only leaves old paid figures behind. It must never stop the app opening.
     */
    private void repairCardFigures(SQLiteDatabase d) {
        try {
            // A single card: the old unaccounted settlements were booked with no account at all,
            // and with only one card they can only have been that card's.
            d.execSQL("UPDATE txns SET account_id=(SELECT _id FROM accounts WHERE type='card')"
                    + " WHERE kind='repay' AND account_id=0"
                    + " AND (SELECT COUNT(*) FROM accounts WHERE type='card')=1");
        } catch (Exception ignored) {
        }
        List<Long> cards = new ArrayList<Long>();
        Cursor c = null;
        try {
            c = d.rawQuery("SELECT _id FROM accounts WHERE type='card'", null);
            while (c.moveToNext()) cards.add(c.getLong(0));
        } catch (Exception ignored) {
            return;
        } finally {
            if (c != null) c.close();
        }
        for (Long id : cards) {
            try {
                reallocateCard(d, id);
            } catch (Exception ignored) {
            }
        }
    }

    private static void insertAccountRaw(SQLiteDatabase d, String name, String type,
                                        double balance, double limit, double outstanding, int sort) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("type", type);
        v.put("balance", balance);
        v.put("credit_limit", limit);
        v.put("outstanding", outstanding);
        v.put("sort", sort);
        d.insert("accounts", null, v);
    }

    // ---------- settings ----------
    public String setting(String key, String def) {
        Cursor c = getReadableDatabase().rawQuery("SELECT v FROM settings WHERE k=?", new String[]{key});
        String out = def;
        if (c.moveToFirst()) out = c.getString(0);
        c.close();
        return out;
    }

    public void setSetting(String key, String value) {
        ContentValues v = new ContentValues();
        v.put("k", key);
        v.put("v", value);
        getWritableDatabase().insertWithOnConflict("settings", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public String currency() {
        return setting("currency", "ج.م");
    }

    // ---------- accounts ----------
    public List<Account> accounts(boolean personalOnly) {
        List<Account> out = new ArrayList<Account>();
        String where = personalOnly ? " WHERE type<>'card' AND hidden=0" : " WHERE hidden=0";
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,name,type,balance,credit_limit,outstanding,opening FROM accounts"
                        + where + " ORDER BY sort,_id", null);
        while (c.moveToNext()) out.add(readAccount(c));
        c.close();
        return out;
    }

    public Account account(long id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,name,type,balance,credit_limit,outstanding,opening FROM accounts"
                        + " WHERE _id=?",
                new String[]{String.valueOf(id)});
        Account a = null;
        if (c.moveToFirst()) a = readAccount(c);
        c.close();
        return a;
    }

    public Account card() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,name,type,balance,credit_limit,outstanding,opening FROM accounts"
                        + " WHERE type='card' ORDER BY _id LIMIT 1", null);
        Account a = null;
        if (c.moveToFirst()) a = readAccount(c);
        c.close();
        return a;
    }

    private Account readAccount(Cursor c) {
        Account a = new Account();
        a.id = c.getLong(0);
        a.name = c.getString(1);
        a.type = c.getString(2);
        a.balance = c.getDouble(3);
        a.limit = c.getDouble(4);
        a.outstanding = c.getDouble(5);
        a.opening = c.getColumnCount() > 6 ? c.getDouble(6) : 0;
        if (a.isCard()) {
            // never trust the stored figure: the debt is what is left of the opening balance
            // plus what is still unpaid on the real items, so the number and the list cannot disagree
            double paidToOpening = cardOpeningPaid(a.id, a.opening);
            a.openingOpen = Math.max(0, a.opening - paidToOpening);
            a.outstanding = a.openingOpen + openCardTotal(a.id);
        }
        return a;
    }

    public long addAccount(String name, String type, double balance, double limit, double opening) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("type", type);
        v.put("balance", balance);
        v.put("credit_limit", limit);
        v.put("opening", opening);
        v.put("outstanding", 0);
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM accounts", null);
        int sort = 10;
        if (c.moveToFirst()) sort = c.getInt(0) + 1;
        c.close();
        v.put("sort", sort);
        return getWritableDatabase().insert("accounts", null, v);
    }

    public void updateAccount(long id, String name, double balance, double limit, double opening) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("balance", balance);
        v.put("credit_limit", limit);
        v.put("opening", opening);
        v.put("outstanding", 0);
        getWritableDatabase().update("accounts", v, "_id=?", new String[]{String.valueOf(id)});
    }

    /**
     * The card's deliberate starting debt: visible, editable, and removable. The value is what
     * he still owes, so any part a settlement already covered is added back to the stored base.
     */
    public void setCardOpening(long id, double stillOwed) {
        Account a = account(id);
        double base = Math.max(0, a == null ? 0 : a.opening);
        double alreadyPaid = a == null ? 0 : cardOpeningPaid(id, base);
        ContentValues v = new ContentValues();
        v.put("opening", Math.max(0, stillOwed) + alreadyPaid);
        getWritableDatabase().update("accounts", v, "_id=?", new String[]{String.valueOf(id)});
    }

    /** A delete is only allowed on an account with nothing on it: a movement keeps its history. */
    public void deleteAccount(long id) {
        if (movementCount(id) > 0) return;
        getWritableDatabase().delete("accounts", "_id=?", new String[]{String.valueOf(id)});
    }

    /** How many movements still point at this account. A soft-deleted movement does not count. */
    /** When money last moved on this account, or 0 when nothing ever has. */
    public long lastMoveTs(long accountId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MAX(ts) FROM txns WHERE account_id=? AND deleted_ts=0",
                new String[]{String.valueOf(accountId)});
        long v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getLong(0);
        c.close();
        return v;
    }

    public int movementCount(long accountId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM txns WHERE account_id=? AND deleted_ts=0",
                new String[]{String.valueOf(accountId)});
        int n = 0;
        if (c.moveToFirst()) n = c.getInt(0);
        c.close();
        return n;
    }

    /** Hides the account: it leaves every list and picker, its movements keep counting. */
    public void hideAccount(long id) {
        ContentValues v = new ContentValues();
        v.put("hidden", 1);
        getWritableDatabase().update("accounts", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void showAccount(long id) {
        ContentValues v = new ContentValues();
        v.put("hidden", 0);
        getWritableDatabase().update("accounts", v, "_id=?", new String[]{String.valueOf(id)});
    }

    /** Personal accounts the user has hidden, newest schema only; never the card. */
    public List<Account> hiddenAccounts() {
        List<Account> out = new ArrayList<Account>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,name,type,balance,credit_limit,outstanding,opening FROM accounts"
                        + " WHERE hidden=1 AND type<>'card' ORDER BY sort,_id", null);
        while (c.moveToNext()) out.add(readAccount(c));
        c.close();
        return out;
    }

    /** Sum of personal balances (cash + wallet + bank). */
    public double totalPersonal() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(balance) FROM accounts WHERE type<>'card' AND hidden=0", null);
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }


    // ---------- points (النقط) ----------
    /** A point is money between two people on an occasion. It never touches an account. */
    public static final String POINT_GAVE = "gave";   // he gave them: they owe him
    public static final String POINT_GOT = "got";     // they gave him: he owes them

    static final String POINTS_TABLE =
            "CREATE TABLE IF NOT EXISTS points(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + " person TEXT NOT NULL, amount REAL NOT NULL, dir TEXT NOT NULL,"
                    + " occasion TEXT, note TEXT, ts INTEGER NOT NULL,"
                    + " deleted_ts INTEGER NOT NULL DEFAULT 0)";

    public static class Point {
        public long id;
        public String person = "";
        public double amount;
        public String dir = POINT_GAVE;
        public String occasion = "";
        public long ts;
        public boolean isGave() {
            return POINT_GAVE.equals(dir);
        }
    }

    /** One person on the points list: what is left between them, and what the last occasion was. */
    public static class PointRow {
        public String person = "";
        public double net;
        public String lastOccasion = "";
        public long lastTs;
    }

    public long addPoint(String person, double amount, String dir, String occasion, long ts) {
        ContentValues v = new ContentValues();
        v.put("person", person.trim());
        v.put("amount", Math.max(0, amount));
        v.put("dir", POINT_GAVE.equals(dir) ? POINT_GAVE : POINT_GOT);
        v.put("occasion", occasion == null ? "" : occasion.trim());
        v.put("ts", ts);
        v.put("deleted_ts", 0);
        return getWritableDatabase().insert("points", null, v);
    }

    /** Rewrites one point: its amount, direction, occasion and day. It never touches a balance. */
    public void updatePoint(long id, String person, double amount, String dir, String occasion,
                            long ts) {
        ContentValues v = new ContentValues();
        v.put("person", person == null ? "" : person.trim());
        v.put("amount", Math.max(0, amount));
        v.put("dir", POINT_GAVE.equals(dir) ? POINT_GAVE : POINT_GOT);
        v.put("occasion", occasion == null ? "" : occasion.trim());
        v.put("ts", ts);
        getWritableDatabase().update("points", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void deletePoint(long id) {
        ContentValues v = new ContentValues();
        v.put("deleted_ts", System.currentTimeMillis());
        getWritableDatabase().update("points", v, "_id=?", new String[]{String.valueOf(id)});
    }

    /** Everyone he has a point with, biggest difference first; the even ones stay at the end. */
    public List<PointRow> pointPeople() {
        List<PointRow> out = new ArrayList<PointRow>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT p.person, SUM(CASE WHEN p.dir='gave' THEN p.amount ELSE -p.amount END),"
                        + " MAX(p.ts),"
                        + " (SELECT occasion FROM points q WHERE q.person=p.person AND q.deleted_ts=0"
                        + "   ORDER BY q.ts DESC, q._id DESC LIMIT 1)"
                        + " FROM points p WHERE p.deleted_ts=0 GROUP BY p.person"
                        + " ORDER BY ABS(SUM(CASE WHEN p.dir='gave' THEN p.amount ELSE -p.amount END)) DESC,"
                        + " p.person", null);
        while (c.moveToNext()) {
            PointRow r = new PointRow();
            r.person = c.getString(0);
            r.net = c.getDouble(1);
            r.lastTs = c.getLong(2);
            r.lastOccasion = c.isNull(3) ? "" : c.getString(3);
            out.add(r);
        }
        c.close();
        return out;
    }

    public List<Point> pointsFor(String person) {
        List<Point> out = new ArrayList<Point>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,person,amount,dir,occasion,ts FROM points"
                        + " WHERE person=? AND deleted_ts=0 ORDER BY ts DESC, _id DESC",
                new String[]{person});
        while (c.moveToNext()) {
            Point p = new Point();
            p.id = c.getLong(0);
            p.person = c.getString(1);
            p.amount = c.getDouble(2);
            p.dir = c.getString(3);
            p.occasion = c.isNull(4) ? "" : c.getString(4);
            p.ts = c.getLong(5);
            out.add(p);
        }
        c.close();
        return out;
    }

    /** The last point that person gave him, so the form can say what it was. */
    public Point lastFrom(String person) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,person,amount,dir,occasion,ts FROM points"
                        + " WHERE person=? AND dir=? AND deleted_ts=0 ORDER BY ts DESC, _id DESC LIMIT 1",
                new String[]{person, POINT_GOT});
        Point p = null;
        if (c.moveToFirst()) {
            p = new Point();
            p.id = c.getLong(0);
            p.person = c.getString(1);
            p.amount = c.getDouble(2);
            p.dir = c.getString(3);
            p.occasion = c.isNull(4) ? "" : c.getString(4);
            p.ts = c.getLong(5);
        }
        c.close();
        return p;
    }

    public double pointNet(String person) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(CASE WHEN dir='gave' THEN amount ELSE -amount END) FROM points"
                        + " WHERE person=? AND deleted_ts=0", new String[]{person});
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    // ---------- transactions ----------
    private static final String TXN_COLS =
            "t._id,t.account_id,t.kind,t.amount,t.category,t.note,t.ts,t.recurring_id,a.name,"
                    + "t.accounted,t.to_acc,t.inst_group,t.inst_no,t.inst_total,t.cat_id,"
                    + "t.settled,t.due_ts,t.count_now,t.deleted_ts,t.link_acc,t.paid,t.debt_id,"
                    + "t.paid_acc,t.claim_id";
    /**
     * Adds a movement and updates balances.
     * kind: expense (money out of a personal account, or a charge on the card),
     *       income  (money into a personal account),
     *       repay   (card debt paid down; account_id = the card, paidFrom handled by caller)
     */
    public long addTxn(long accountId, String kind, double amount, String category, String note, long ts) {
        return addTxn(accountId, kind, amount, category, note, ts, 0);
    }

    public long addTxn(long accountId, String kind, double amount, String category, String note,
                       long ts, long recurringId) {
        return insertTxn(accountId, kind, amount, category, note, ts, recurringId, 0, true, 0, "", 0, 0, 0);
    }

    /** Adds a movement with the accounted flag and an optional transfer target. */
    public long addTxnFull(long accountId, String kind, double amount, String category, String note,
                           long ts, boolean accounted, long toAcc, long catId) {
        return insertTxn(accountId, kind, amount, category, note, ts, 0, 0, accounted, toAcc, "", 0, 0, catId);
    }

    private long insertTxn(long accountId, String kind, double amount, String category, String note,
                           long ts, long recurringId, long linkAcc) {
        return insertTxn(accountId, kind, amount, category, note, ts, recurringId, linkAcc, true, 0, "", 0, 0, 0);
    }

    private long insertTxn(long accountId, String kind, double amount, String category, String note,
                           long ts, long recurringId, long linkAcc, boolean accounted, long toAcc,
                           String instGroup, int instNo, int instTotal, long catId) {
        return insertTxn(accountId, kind, amount, category, note, ts, recurringId, linkAcc, accounted,
                toAcc, instGroup, instNo, instTotal, catId, true);
    }

    private long insertTxn(long accountId, String kind, double amount, String category, String note,
                           long ts, long recurringId, long linkAcc, boolean accounted, long toAcc,
                           String instGroup, int instNo, int instTotal, long catId, boolean countNow) {
        return insertTxn(accountId, kind, amount, category, note, ts, recurringId, linkAcc, accounted,
                toAcc, instGroup, instNo, instTotal, catId, countNow, 0);
    }

    private long insertTxn(long accountId, String kind, double amount, String category, String note,
                           long ts, long recurringId, long linkAcc, boolean accounted, long toAcc,
                           String instGroup, int instNo, int instTotal, long catId, boolean countNow,
                           long debtId) {
        final long[] id = {0};
        inTx(() -> id[0] = insertTxnRow(accountId, kind, amount, category, note, ts, recurringId,
                linkAcc, accounted, toAcc, instGroup, instNo, instTotal, catId, countNow, debtId));
        return id[0];
    }

    /** The insert itself: the row and the balance it moves, inside the caller's transaction. */
    private long insertTxnRow(long accountId, String kind, double amount, String category,
                              String note, long ts, long recurringId, long linkAcc,
                              boolean accounted, long toAcc, String instGroup, int instNo,
                              int instTotal, long catId, boolean countNow, long debtId) {
        Account acc = account(accountId);
        long dueTs = 0;
        if (acc != null && acc.isCard() && "expense".equals(kind)) {
            dueTs = Credit.dueDateFor(ts);
        }
        ContentValues v = new ContentValues();
        v.put("due_ts", dueTs);
        v.put("account_id", accountId);
        v.put("kind", kind);
        v.put("amount", amount);
        v.put("category", category);
        v.put("note", note);
        v.put("ts", ts);
        v.put("recurring_id", recurringId);
        v.put("link_acc", linkAcc);
        v.put("accounted", accounted ? 1 : 0);
        v.put("to_acc", toAcc);
        v.put("inst_group", instGroup);
        v.put("inst_no", instNo);
        v.put("inst_total", instTotal);
        v.put("cat_id", catId);
        v.put("count_now", countNow ? 1 : 0);
        v.put("debt_id", debtId);
        long id = getWritableDatabase().insert("txns", null, v);
        applyRow(accountId, kind, amount, linkAcc, toAcc, accounted, 1);
        return id;
    }

    /** Anything charged to the card: counted when it is settled unless he says otherwise. */
    public long addCardCharge(long cardId, double amount, String category, String note, long ts) {
        return insertTxn(cardId, "expense", amount, category, note, ts, 0, 0, true, 0,
                "", 0, 0, 0, false);
    }

    /** A card purchase: counted as spending now, or left to count when it is settled. */
    public long addCardExpense(long cardId, double amount, String category, String note, long ts,
                               long catId, boolean countNow) {
        return insertTxn(cardId, "expense", amount, category, note, ts, 0, 0, true, 0,
                "", 0, 0, catId, countNow);
    }

    /** Money moving between two of his own accounts. Never an expense, never income. */
    public long addTransfer(long fromId, long toId, double amount, String note, long ts) {
        return insertTxn(fromId, "transfer", amount, "تحويل", note, ts, 0, 0, true, toId, "", 0, 0, 0);
    }

    /**
     * The single place that applies (sign 1) or reverses (sign -1) a movement's effect.
     * linkAcc carries the linked account: the paying account on a card repayment, and the card
     * on the settlement entry that pays for a deferred card purchase.
     */
    private void applyRow(long accountId, String kind, double amount, long linkAcc, long toAcc,
                          boolean accounted, int sign) {
        if (!accounted) return;
        if ("transfer".equals(kind)) {
            bumpBalance(accountId, -sign * amount);
            if (toAcc > 0) bumpBalance(toAcc, sign * amount);
            return;
        }
        // personal accounts carry a stored balance; a card's debt is derived from its items,
        // so nothing here ever writes a card figure
        if (accountId > 0) {
            Account a = account(accountId);
            if (a != null && !a.isCard()) {
                // a claim takes his money out of the account without ever being spending,
                // and brings it back without ever being income
                if ("expense".equals(kind) || "claim".equals(kind)) bumpBalance(accountId, -sign * amount);
                else if ("income".equals(kind) || "claim_in".equals(kind)) bumpBalance(accountId, sign * amount);
            }
        }
        if (linkAcc > 0) {
            Account l = account(linkAcc);
            if (l != null && !l.isCard()) {
                if ("repay".equals(kind) || "expense".equals(kind)) {
                    bumpBalance(linkAcc, -sign * amount);
                }
            }
        }
    }

    private void bumpBalance(long accountId, double delta) {
        Account a = account(accountId);
        if (a == null || a.isCard()) return;
        ContentValues up = new ContentValues();
        up.put("balance", a.balance + delta);
        getWritableDatabase().update("accounts", up, "_id=?", new String[]{String.valueOf(accountId)});
    }

    /** Deleting keeps the row for a month so it can be restored, and reverses its effect. */
    public boolean deleteTxn(long id) {
        return setDeleted(id, true);
    }

    private boolean setDeleted(long id, boolean deleted) {
        final boolean[] ok = {false};
        inTx(() -> ok[0] = setDeletedRow(id, deleted));
        return ok[0];
    }

    /** The flip itself, inside the caller's transaction. */
    private boolean setDeletedRow(long id, boolean deleted) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT account_id,kind,amount,link_acc,accounted,to_acc,deleted_ts,paid,debt_id,"
                        + "recurring_id FROM txns WHERE _id=?", new String[]{String.valueOf(id)});
        if (!c.moveToFirst()) {
            c.close();
            return false;
        }
        long accId = c.getLong(0);
        String kind = c.getString(1);
        double amount = c.getDouble(2);
        long linkAcc = c.getLong(3);
        boolean accounted = c.getInt(4) != 0;
        long toAcc = c.getLong(5);
        boolean wasDeleted = c.getLong(6) > 0;
        double paid = c.getDouble(7);
        long debtId = c.getLong(8);
        long recurringId = c.getLong(9);
        c.close();
        if (wasDeleted == deleted) return false;

        // restoring a debt settlement that is already recorded would count the money twice
        if (!deleted && debtId > 0) {
            Cursor d = getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM txns WHERE debt_id=? AND deleted_ts=0 AND _id<>?"
                            + " AND kind=? AND ABS(amount-?)<0.005",
                    new String[]{String.valueOf(debtId), String.valueOf(id), kind,
                            String.valueOf(amount)});
            boolean dup = d.moveToFirst() && d.getInt(0) > 0;
            d.close();
            if (dup) return false;
        }

        // claim the flip first: only the caller that actually changes the row applies the effect
        ContentValues v = new ContentValues();
        v.put("deleted_ts", deleted ? System.currentTimeMillis() : 0);
        int rows = getWritableDatabase().update("txns", v,
                "_id=? AND " + (deleted ? "deleted_ts=0" : "deleted_ts>0"),
                new String[]{String.valueOf(id)});
        if (rows == 0) return false;

        applyRow(accId, kind, amount, linkAcc, toAcc, accounted, deleted ? -1 : 1);

        // a payment that touched the card changes which items are covered, so redo the split
        Account acc = account(accId);
        boolean cardPayment = acc != null && acc.isCard() && "repay".equals(kind);
        if (!cardPayment && linkAcc > 0 && "expense".equals(kind)) {
            Account l = account(linkAcc);
            cardPayment = l != null && l.isCard();
        }
        if (cardPayment) {
            reallocateCard(acc != null && acc.isCard() ? accId : linkAcc);
        }
        // a settlement that leaves or comes back changes what the debt still owes, and a bill
        // payment that leaves or comes back changes which month the bill says it covered
        if (debtId > 0) recalcDebtPaid(debtId);
        if (recurringId > 0) recalcRecurMonth(recurringId);
        return true;
    }

    /** True when the movement was actually restored (false for a duplicate or an already-live row). */
    public boolean restoreTxn(long id) {
        return setDeleted(id, false);
    }

    /**
     * Rewrites a movement in place: its amount, account, category, note and day. The old row's
     * effect on every balance is reversed and the new one applied inside one transaction, and the
     * figures that are derived from the row - a card's split, a debt's paid total - are rebuilt, so
     * no screen can keep the old amount. link_acc (where a repayment took its money from) is left
     * as it was: the editor never changes it.
     */
    public boolean updateTxn(final long id, final long accountId, final String kind,
                             final double amount, final String category, final String note,
                             final long ts, final long catId, final boolean accounted,
                             final long toAcc, final boolean countNow) {
        final boolean[] ok = {false};
        inTx(() -> ok[0] = updateTxnRow(id, accountId, kind, amount, category, note, ts, catId,
                accounted, toAcc, countNow));
        return ok[0];
    }

    private boolean updateTxnRow(long id, long accountId, String kind, double amount,
                                 String category, String note, long ts, long catId,
                                 boolean accounted, long toAcc, boolean countNow) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT account_id,kind,amount,link_acc,accounted,to_acc,debt_id,recurring_id"
                        + " FROM txns WHERE _id=? AND deleted_ts=0",
                new String[]{String.valueOf(id)});
        if (!c.moveToFirst()) {
            c.close();
            return false;
        }
        long oldAcc = c.getLong(0);
        String oldKind = c.getString(1);
        double oldAmount = c.getDouble(2);
        long linkAcc = c.getLong(3);
        boolean oldAccounted = c.getInt(4) != 0;
        long oldTo = c.getLong(5);
        long debtId = c.getLong(6);
        long recurringId = c.getLong(7);
        c.close();

        applyRow(oldAcc, oldKind, oldAmount, linkAcc, oldTo, oldAccounted, -1);

        ContentValues v = new ContentValues();
        v.put("account_id", accountId);
        v.put("kind", kind);
        v.put("amount", amount);
        v.put("category", category == null ? "" : category);
        v.put("note", note == null ? "" : note);
        v.put("ts", ts);
        v.put("to_acc", toAcc);
        v.put("accounted", accounted ? 1 : 0);
        v.put("cat_id", catId);
        v.put("count_now", countNow ? 1 : 0);
        // a card charge falls due on the cycle its own day belongs to
        Account acc = account(accountId);
        v.put("due_ts", acc != null && acc.isCard() && "expense".equals(kind)
                ? Credit.dueDateFor(ts) : 0);
        getWritableDatabase().update("txns", v, "_id=?", new String[]{String.valueOf(id)});

        applyRow(accountId, kind, amount, linkAcc, toAcc, accounted, 1);

        // derived figures: the card's allocation, and the debt's own paid total
        Account was = account(oldAcc);
        if (was != null && was.isCard() && oldAcc != accountId) reallocateCard(oldAcc);
        if (acc != null && acc.isCard()) reallocateCard(accountId);
        if (debtId > 0) recalcDebtPaid(debtId);
        if (recurringId > 0) recalcRecurMonth(recurringId);
        return true;
    }

    /**
     * A debt's paid figure is the sum of the settlements that still exist, so it can never drift
     * from them: deleting, restoring or editing one of them recomputes it instead of guessing.
     */
    public void recalcDebtPaid(final long debtId) {
        if (debtId <= 0) return;
        inTx(() -> {
            Debt d = debt(debtId);
            if (d == null) return;
            Cursor c = getReadableDatabase().rawQuery(
                    "SELECT SUM(amount) FROM txns WHERE debt_id=? AND deleted_ts=0"
                            + " AND kind IN ('expense','income')",
                    new String[]{String.valueOf(debtId)});
            double paid = 0;
            if (c.moveToFirst() && !c.isNull(0)) paid = c.getDouble(0);
            c.close();
            paid = Math.min(d.amount, paid);
            ContentValues v = new ContentValues();
            v.put("paid", paid);
            v.put("done", paid >= d.amount - 0.004 ? 1 : 0);
            getWritableDatabase().update("debts", v, "_id=?", new String[]{String.valueOf(debtId)});
        });
    }

    /** Everything deleted in the last `days` days, newest deletion first. */
    public List<Txn> trashedTxns(int days) {
        List<Txn> out = new ArrayList<Txn>();
        long since = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + TXN_COLS + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        + " WHERE t.deleted_ts>0 AND t.deleted_ts>=?"
                        + " ORDER BY t.deleted_ts DESC", new String[]{String.valueOf(since)});
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();
        return out;
    }

    /** Recently deleted movements that belong on the page the user is looking at. */
    public List<Txn> trashedTxnsFor(long accountId, int days) {
        List<Txn> out = new ArrayList<Txn>();
        long since = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L;
        String where = accountId > 0 ? " AND t.account_id=" + accountId : "";
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + TXN_COLS + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        + " WHERE t.deleted_ts>0 AND t.deleted_ts>=?" + where
                        + " ORDER BY t.deleted_ts DESC LIMIT 30", new String[]{String.valueOf(since)});
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();
        return out;
    }

    /** Drops trash older than the restore window. */
    /** Removes a trashed row for good. Its effect was already reversed when it was deleted. */
    public void hardDeleteTxn(long id) {
        getWritableDatabase().delete("txns", "_id=? AND deleted_ts>0", new String[]{String.valueOf(id)});
    }

    public void purgeTrash(int days) {
        long before = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L;
        getWritableDatabase().delete("txns", "deleted_ts>0 AND deleted_ts<?",
                new String[]{String.valueOf(before)});
    }

    /** Pays card debt from a personal account: money leaves the account, the card outstanding drops. */
    public void repayCard(long cardId, long fromAccountId, double amount, long ts) {
        settleCard(cardId, fromAccountId, amount, ts, 0);
    }

    public List<Txn> txns(long accountId, int limit) {
        List<Txn> out = new ArrayList<Txn>();
        String sql = "SELECT " + TXN_COLS
                + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                + (accountId > 0 ? " WHERE t.deleted_ts=0 AND t.account_id=" + accountId
                        : " WHERE t.deleted_ts=0")
                + " ORDER BY t.ts DESC, t._id DESC" + (limit > 0 ? " LIMIT " + limit : "");
        Cursor c = getReadableDatabase().rawQuery(sql, null);
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();
        return out;
    }

    public List<Txn> txnsBetween(long from, long to) {
        List<Txn> out = new ArrayList<Txn>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + TXN_COLS
                        + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        + " WHERE t.deleted_ts=0 AND t.ts>=? AND t.ts<? ORDER BY t.ts DESC, t._id DESC",
                new String[]{String.valueOf(from), String.valueOf(to)});
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();
        return out;
    }

    /** One live movement by id, or null. Used by the editor to prefill its own screen. */
    public Txn txn(long id) {
        Txn t = null;
        Cursor c = getReadableDatabase().rawQuery("SELECT " + TXN_COLS + " FROM txns t"
                + " LEFT JOIN accounts a ON a._id=t.account_id"
                + " WHERE t._id=? AND t.deleted_ts=0", new String[]{String.valueOf(id)});
        if (c.moveToFirst()) t = readTxn(c);
        c.close();
        return t;
    }

    private Txn readTxn(Cursor c) {
        Txn t = new Txn();
        t.id = c.getLong(0);
        t.accountId = c.getLong(1);
        t.kind = c.getString(2);
        t.amount = c.getDouble(3);
        t.category = c.isNull(4) ? "" : c.getString(4);
        t.note = c.isNull(5) ? "" : c.getString(5);
        t.ts = c.getLong(6);
        t.recurringId = c.getLong(7);
        t.accountName = c.isNull(8) ? "" : c.getString(8);
        t.accounted = c.getInt(9) != 0;
        t.toAcc = c.getLong(10);
        t.instGroup = c.isNull(11) ? "" : c.getString(11);
        t.instNo = c.getInt(12);
        t.instTotal = c.getInt(13);
        t.catId = c.getLong(14);
        t.settled = c.getInt(15) != 0;
        t.dueTs = c.getLong(16);
        t.countNow = c.getInt(17) != 0;
        t.deletedTs = c.getLong(18);
        t.linkAcc = c.getLong(19);
        t.paid = c.getDouble(20);
        t.debtId = c.getLong(21);
        t.paidAcc = c.getColumnCount() > 22 ? c.getLong(22) : 0;
        t.claimId = c.getColumnCount() > 23 ? c.getLong(23) : 0;
        return t;
    }

    public boolean hasExpenseOn(long dayStart, long dayEnd) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM txns WHERE kind='expense' AND ts>=? AND ts<?",
                new String[]{String.valueOf(dayStart), String.valueOf(dayEnd)});
        boolean has = false;
        if (c.moveToFirst()) has = c.getInt(0) > 0;
        c.close();
        return has;
    }

    /** category -> total, for expenses in a range. */
    public List<String[]> expensesByCategory(long from, long to) {
        List<String[]> out = new ArrayList<String[]>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(NULLIF(category,''),'بدون تصنيف') AS cat, SUM(amount) FROM txns"
                        + " WHERE kind='expense' AND accounted=1 AND deleted_ts=0 AND count_now=1"
                        + " AND ts>=? AND ts<? GROUP BY cat ORDER BY 2 DESC",
                new String[]{String.valueOf(from), String.valueOf(to)});
        while (c.moveToNext()) out.add(new String[]{c.getString(0), String.valueOf(c.getDouble(1))});
        c.close();
        return out;
    }

    /**
     * Spending split for the credit toggle: [0] money that left a personal account,
     * [1] card purchases counted now, [2] the two together.
     */
    /**
     * Spending in a period: [from his own accounts, on the card, both].
     *
     * A card purchase counts here whether or not it has since been settled. What he spent in a
     * day cannot change later because he paid the card, and it must not: the period figure and
     * the period's own card figure have to be the same number in every screen.
     */
    public double[] spendSplit(long from, long to) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT a.type, SUM(t.amount)"
                        + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        // count_now=1: a card purchase counts when it is settled, not when it
                        // is bought. Without this the home card counted the purchase and then the
                        // settlement row too, and it disagreed with the reports about the month.
                        + " WHERE t.accounted=1 AND t.deleted_ts=0 AND t.count_now=1"
                        + " AND t.kind='expense' AND t.ts>=? AND t.ts<? GROUP BY a.type",
                new String[]{String.valueOf(from), String.valueOf(to)});
        double pocket = 0;
        double card = 0;
        while (c.moveToNext()) {
            String type = c.isNull(0) ? "" : c.getString(0);
            if ("card".equals(type)) card += c.getDouble(1);
            else pocket += c.getDouble(1);
        }
        c.close();
        return new double[]{pocket, card, pocket + card};
    }

    /** Every expense in the period, newest first. The expenses screen and its totals share this. */
    public List<Txn> expensesBetween(long from, long to) {
        List<Txn> out = new ArrayList<Txn>();
        Cursor c = getReadableDatabase().rawQuery("SELECT " + TXN_COLS
                        + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        + " WHERE t.deleted_ts=0 AND t.kind='expense' AND t.ts>=? AND t.ts<?"
                        + " ORDER BY t.ts DESC LIMIT 400",
                new String[]{String.valueOf(from), String.valueOf(to)});
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();
        return out;
    }

    public double total(long from, long to, String kind) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount) FROM txns WHERE accounted=1 AND deleted_ts=0 AND count_now=1"
                        + " AND kind=? AND ts>=? AND ts<?",
                new String[]{kind, String.valueOf(from), String.valueOf(to)});
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    /** Free text + date search across transactions and debts. */
    public List<Object> search(String q, long from, long to) {
        List<Object> out = new ArrayList<Object>();
        String like = "%" + q + "%";
        String sql = "SELECT " + TXN_COLS
                + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                + " WHERE t.deleted_ts=0 AND t.ts>=? AND t.ts<=?";
        List<String> args = new ArrayList<String>();
        args.add(String.valueOf(from));
        args.add(String.valueOf(to));
        if (q.length() > 0) {
            sql += " AND (t.note LIKE ? OR t.category LIKE ? OR a.name LIKE ? OR CAST(t.amount AS TEXT) LIKE ?)";
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
        sql += " ORDER BY t.ts DESC LIMIT 300";
        Cursor c = getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();

        String dsql = "SELECT _id,direction,person,amount,paid,due_ts,note,done FROM debts WHERE 1=1";
        List<String> dargs = new ArrayList<String>();
        if (q.length() > 0) {
            dsql += " AND (person LIKE ? OR note LIKE ?)";
            dargs.add(like);
            dargs.add(like);
        }
        dsql += " ORDER BY due_ts DESC LIMIT 200";
        Cursor d = getReadableDatabase().rawQuery(dsql, dargs.toArray(new String[0]));
        while (d.moveToNext()) out.add(readDebt(d));
        d.close();
        return out;
    }

    // ---------- debts ----------
    public List<Debt> debts(String direction) {
        List<Debt> out = new ArrayList<Debt>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,direction,person,amount,paid,due_ts,note,done FROM debts"
                        + (direction == null ? "" : " WHERE direction='" + direction + "'")
                        + " ORDER BY done ASC, due_ts ASC", null);
        while (c.moveToNext()) out.add(readDebt(c));
        c.close();
        return out;
    }

    public Debt debt(long id) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,direction,person,amount,paid,due_ts,note,done FROM debts WHERE _id=?",
                new String[]{String.valueOf(id)});
        Debt d = null;
        if (c.moveToFirst()) d = readDebt(c);
        c.close();
        return d;
    }

    private Debt readDebt(Cursor c) {
        Debt d = new Debt();
        d.id = c.getLong(0);
        d.direction = c.getString(1);
        d.person = c.getString(2);
        d.amount = c.getDouble(3);
        d.paid = c.getDouble(4);
        d.dueTs = c.getLong(5);
        d.note = c.isNull(6) ? "" : c.getString(6);
        d.done = c.getInt(7) != 0;
        return d;
    }

    public long addDebt(String direction, String person, double amount, long dueTs, String note) {
        ContentValues v = new ContentValues();
        v.put("direction", direction);
        v.put("person", person);
        v.put("amount", amount);
        v.put("due_ts", dueTs);
        v.put("note", note);
        v.put("done", 0);
        return getWritableDatabase().insert("debts", null, v);
    }

    public void updateDebt(long id, String person, double amount, long dueTs, String note, boolean done) {
        ContentValues v = new ContentValues();
        v.put("person", person);
        v.put("amount", amount);
        v.put("due_ts", dueTs);
        v.put("note", note);
        v.put("done", done ? 1 : 0);
        getWritableDatabase().update("debts", v, "_id=?", new String[]{String.valueOf(id)});
    }

    /**
     * Records a payment against a debt (in either direction) and keeps the debt's own paid
     * figure in step. The movement carries the debt's id so it can be reversed exactly once.
     */
    public long payDebt(final long id, final double amount, final long accountId,
                        final boolean accounted, final long ts) {
        final long[] out = {0};
        inTx(() -> out[0] = payDebtRow(id, amount, accountId, accounted, ts));
        return out[0];
    }

    private long payDebtRow(long id, double amount, long accountId, boolean accounted, long ts) {
        Debt d = debt(id);
        if (d == null || amount <= 0) return 0;
        boolean incoming = "in".equals(d.direction);
        String cat = incoming ? "تحصيل دين" : "سداد دين";
        Account acc = accountId > 0 ? account(accountId) : null;
        boolean onCard = acc != null && acc.isCard();
        long txnId = insertTxn(accountId, incoming ? "income" : "expense", amount, cat,
                d.person, ts, 0, 0, accounted, 0, "", 0, 0, 0, !onCard, id);
        double paid = Math.min(d.amount, d.paid + amount);
        ContentValues v = new ContentValues();
        v.put("paid", paid);
        v.put("done", paid >= d.amount - 0.004 ? 1 : 0);
        getWritableDatabase().update("debts", v, "_id=?", new String[]{String.valueOf(id)});
        return txnId;
    }

    /**
     * Rebuilds which card items are paid from the payments that still exist. Used whenever a
     * payment movement is deleted or restored, so the item list and the debt stay one story.
     */
    public void reallocateCard(final long cardId) {
        if (cardId <= 0) return;
        inTx(() -> reallocateCard(getWritableDatabase(), cardId));
    }

    /**
     * Takes the open database on purpose: this runs from onUpgrade too, and asking the helper
     * for another handle while it is still upgrading re-opens the database inside its own
     * upgrade and kills the app on first launch.
     *
     * The rule itself lives in Maths.allocate so it can be tested on a JVM: payments cover the
     * oldest purchase first, and a purchase is settled only when it is fully covered.
     */
    private void reallocateCard(SQLiteDatabase d, long cardId) {
        if (cardId <= 0) return;
        ContentValues reset = new ContentValues();
        reset.put("paid", 0);
        reset.put("settled", 0);
        reset.put("paid_acc", 0);
        d.update("txns", reset, "account_id=? AND kind='expense' AND deleted_ts=0",
                new String[]{String.valueOf(cardId)});

        List<double[]> payments = new ArrayList<double[]>();
        Cursor c = d.rawQuery(
                "SELECT amount, CASE WHEN kind='repay' THEN link_acc ELSE account_id END"
                        + " FROM txns WHERE deleted_ts=0 AND ("
                        + " (account_id=? AND kind='repay')"
                        + " OR (link_acc=? AND kind='expense' AND accounted=1)) ORDER BY ts ASC",
                new String[]{String.valueOf(cardId), String.valueOf(cardId)});
        while (c.moveToNext()) payments.add(new double[]{c.getDouble(0), c.getLong(1)});
        c.close();

        List<Txn> items = cardItemsInOrder(d, cardId);
        if (items.isEmpty()) return;

        double[] pay = new double[payments.size()];
        long[] from = new long[payments.size()];
        for (int i = 0; i < payments.size(); i++) {
            pay[i] = payments.get(i)[0];
            from[i] = (long) payments.get(i)[1];
        }
        double[] amounts = new double[items.size()];
        for (int i = 0; i < items.size(); i++) amounts[i] = items.get(i).amount;
        long[] paidAcc = new long[items.size()];
        double[] paid = Maths.allocate(pay, from, amounts, paidAcc);

        for (int i = 0; i < items.size(); i++) {
            Txn it = items.get(i);
            ContentValues v = new ContentValues();
            v.put("paid", paid[i]);
            v.put("paid_acc", paidAcc[i]);
            if (it.amount - paid[i] <= Maths.EPS) v.put("settled", 1);
            d.update("txns", v, "_id=?", new String[]{String.valueOf(it.id)});
        }
    }

    /**
     * The card's purchases in the order a payment must cover them: oldest due first, regardless
     * of whether they are currently settled. cardItems() lists unsettled first for the screen,
     * which is the wrong order for allocating money.
     */
    private List<Txn> cardItemsInOrder(SQLiteDatabase d, long cardId) {
        List<Txn> out = new ArrayList<Txn>();
        Cursor c = d.rawQuery(
                "SELECT " + TXN_COLS + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        + " WHERE t.account_id=? AND t.kind='expense' AND t.deleted_ts=0"
                        + " ORDER BY t.due_ts ASC, t.ts ASC, t._id ASC LIMIT 500",
                new String[]{String.valueOf(cardId)});
        while (c.moveToNext()) {
            Txn t = readTxn(c);
            if (t.dueTs <= 0) t.dueTs = Credit.dueDateFor(t.ts);
            out.add(t);
        }
        c.close();
        return out;
    }

    /** Live settlements recorded against this debt. */
    public List<Txn> debtSettlements(long debtId) {
        List<Txn> out = new ArrayList<Txn>();
        Cursor c = getReadableDatabase().rawQuery("SELECT " + TXN_COLS
                + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                + " WHERE t.debt_id=? AND t.deleted_ts=0 ORDER BY t.ts ASC",
                new String[]{String.valueOf(debtId)});
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();
        return out;
    }

    public void setDebtDone(long id, boolean done) {
        ContentValues v = new ContentValues();
        v.put("done", done ? 1 : 0);
        getWritableDatabase().update("debts", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void deleteDebt(long id) {
        getWritableDatabase().delete("debts", "_id=?", new String[]{String.valueOf(id)});
    }

    public double debtsTotal(String direction, boolean openOnly) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount-paid) FROM debts WHERE direction=?"
                        + (openOnly ? " AND done=0" : ""),
                new String[]{direction});
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    // ---------- recurring ----------
    public List<Recur> recurring() {
        List<Recur> out = new ArrayList<Recur>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,name,amount,kind,due_day,account_id,note,active,last_paid_month,"
                        + "part_month,part_paid FROM recurring ORDER BY active DESC, due_day ASC", null);
        while (c.moveToNext()) {
            Recur r = new Recur();
            r.id = c.getLong(0);
            r.name = c.getString(1);
            r.amount = c.getDouble(2);
            r.kind = c.getString(3);
            r.dueDay = c.getInt(4);
            r.accountId = c.getLong(5);
            r.note = c.isNull(6) ? "" : c.getString(6);
            r.active = c.getInt(7) != 0;
            r.lastPaidMonth = c.isNull(8) ? "" : c.getString(8);
            r.partMonth = c.isNull(9) ? "" : c.getString(9);
            r.partPaid = c.getDouble(10);
            out.add(r);
        }
        c.close();
        return out;
    }

    public Recur recur(long id) {
        for (Recur r : recurring()) if (r.id == id) return r;
        return null;
    }

    public long addRecur(String name, double amount, String kind, int dueDay, long accountId, String note) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("amount", amount);
        v.put("kind", kind);
        v.put("due_day", dueDay);
        v.put("account_id", accountId);
        v.put("note", note);
        v.put("active", 1);
        v.put("last_paid_month", "");
        return getWritableDatabase().insert("recurring", null, v);
    }

    /** Editing a bill can also change whether it is a bill or a subscription. */
    public void updateRecur(long id, String name, double amount, String kind, int dueDay,
                            long accountId, String note, boolean active) {
        ContentValues k = new ContentValues();
        k.put("kind", kind);
        getWritableDatabase().update("recurring", k, "_id=?", new String[]{String.valueOf(id)});
        updateRecur(id, name, amount, dueDay, accountId, note, active);
    }

    public void updateRecur(long id, String name, double amount, int dueDay, long accountId, String note, boolean active) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("amount", amount);
        v.put("due_day", dueDay);
        v.put("account_id", accountId);
        v.put("note", note);
        v.put("active", active ? 1 : 0);
        getWritableDatabase().update("recurring", v, "_id=?", new String[]{String.valueOf(id)});
    }

    /** What has already been paid towards this bill in the given month. */
    public double recurPaidIn(Recur r, String monthKey) {
        if (r == null) return 0;
        if (monthKey.equals(r.lastPaidMonth)) return r.amount;
        if (monthKey.equals(r.partMonth)) return Math.min(r.partPaid, r.amount);
        return 0;
    }

    public boolean recurSettledIn(Recur r, String monthKey) {
        return recurPaidIn(r, monthKey) >= r.amount - 0.004;
    }

    /** Every payment recorded against this bill, newest first. A top-up is its own row. */
    public List<Txn> recurPayments(long recurId) {
        List<Txn> out = new ArrayList<Txn>();
        Cursor c = getReadableDatabase().rawQuery("SELECT " + TXN_COLS
                        + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        + " WHERE t.recurring_id=? AND t.deleted_ts=0"
                        + " ORDER BY t.ts DESC, t._id DESC",
                new String[]{String.valueOf(recurId)});
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();
        return out;
    }

    /** What he actually paid on this bill inside one month, top-ups included. */
    public double recurPaidTotalIn(long recurId, String monthKey) {
        double sum = 0;
        for (Txn t : recurPayments(recurId)) {
            if (monthKey.equals(Util.monthKey(t.ts))) sum += t.amount;
        }
        return sum;
    }

    /**
     * A payment towards a bill, linked to the bill so it can show its own history. The row
     * carries the amount he really paid, which is what صرفت and the report count: a bill that
     * came in higher than expected puts the whole payment into the month, not the estimate.
     */
    public long addRecurPayment(long accountId, double amount, String category, String note,
                                long ts, long recurId, boolean accounted) {
        return insertTxn(accountId, "expense", amount, category, note, ts, recurId, 0,
                accounted, 0, "", 0, 0, 0);
    }

    /** The same payment when the bill went on the card. */
    public long addRecurCardPayment(long cardId, double amount, String category, String note,
                                    long ts, long recurId) {
        return insertTxn(cardId, "expense", amount, category, note, ts, recurId, 0, true, 0,
                "", 0, 0, 0, false);
    }

    /** A part payment towards this month's bill. The rest stays due. */
    public void payRecurPart(long id, double amount, String monthKey) {
        Recur r = recur(id);
        if (r == null || amount <= 0) return;
        double already = recurPaidIn(r, monthKey);
        double total = already + amount;
        ContentValues v = new ContentValues();
        if (total >= r.amount - 0.004) {
            v.put("last_paid_month", monthKey);
            v.put("part_month", "");
            v.put("part_paid", 0);
        } else {
            v.put("part_month", monthKey);
            v.put("part_paid", total);
        }
        getWritableDatabase().update("recurring", v, "_id=?", new String[]{String.valueOf(id)});
    }

    /**
     * A bill's month state (paid in full, or part paid) is derived from the payments that still
     * exist, so editing or deleting one of them cannot leave the bill claiming a figure the rows
     * no longer carry.
     */
    public void recalcRecurMonth(final long recurId) {
        if (recurId <= 0) return;
        inTx(() -> {
            Recur r = recur(recurId);
            if (r == null) return;
            List<Txn> pays = recurPayments(recurId);
            String month = "";
            long newest = 0;
            for (Txn t : pays) {
                if (t.ts > newest) {
                    newest = t.ts;
                    month = Util.monthKey(t.ts);
                }
            }
            ContentValues v = new ContentValues();
            double paid = 0;
            for (Txn t : pays) {
                if (month.length() > 0 && month.equals(Util.monthKey(t.ts))) paid += t.amount;
            }
            if (month.length() > 0 && paid >= r.amount - 0.004) {
                v.put("last_paid_month", month);
                v.put("part_month", "");
                v.put("part_paid", 0);
            } else {
                v.put("last_paid_month", "");
                v.put("part_month", month);
                v.put("part_paid", paid);
            }
            getWritableDatabase().update("recurring", v, "_id=?", new String[]{String.valueOf(recurId)});
        });
    }

    public void markRecurPaid(long id, String monthKey) {
        ContentValues v = new ContentValues();
        v.put("last_paid_month", monthKey);
        getWritableDatabase().update("recurring", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void deleteRecur(long id) {
        getWritableDatabase().delete("recurring", "_id=?", new String[]{String.valueOf(id)});
    }

    public double recurringMonthlyTotal() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount) FROM recurring WHERE active=1", null);
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    // ---------- credit card items (each purchase is its own debt) ----------
    public List<Txn> cardItems(long cardId) {
        return cardItems(getReadableDatabase(), cardId);
    }

    private List<Txn> cardItems(SQLiteDatabase d, long cardId) {
        List<Txn> out = new ArrayList<Txn>();
        Cursor c = d.rawQuery(
                "SELECT " + TXN_COLS + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        + " WHERE t.account_id=? AND t.kind='expense' AND t.deleted_ts=0"
                        + " ORDER BY t.settled ASC, t.due_ts ASC, t.ts DESC LIMIT 300",
                new String[]{String.valueOf(cardId)});
        while (c.moveToNext()) {
            Txn t = readTxn(c);
            if (t.dueTs <= 0) t.dueTs = Credit.dueDateFor(t.ts);
            out.add(t);
        }
        c.close();
        return out;
    }

    /**
     * Every settlement recorded against a card: a repayment booked on the card itself, or a
     * purchase that was paid off when it was recorded (an expense linked to the card).
     * This is the ledger the card's paid figures are rebuilt from.
     */
    private double cardPaymentsTotal(long cardId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount) FROM txns WHERE deleted_ts=0 AND ("
                        + " (account_id=? AND kind='repay')"
                        + " OR (link_acc=? AND kind='expense' AND accounted=1))",
                new String[]{String.valueOf(cardId), String.valueOf(cardId)});
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    /** Everything ever charged on the card, settled or not. */
    private double cardItemsTotal(long cardId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount) FROM txns WHERE accounted=1 AND deleted_ts=0"
                        + " AND account_id=? AND kind='expense'",
                new String[]{String.valueOf(cardId)});
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    /**
     * How much of the opening balance his settlements have already covered. Payments go to the
     * purchases first, so only what is left over after every purchase can touch the opening.
     * Derived, never stored: deleting a settlement puts the debt back by itself.
     */
    private double cardOpeningPaid(long cardId, double opening) {
        if (opening <= 0.004) return 0;
        double leftover = cardPaymentsTotal(cardId) - cardItemsTotal(cardId);
        if (leftover <= 0.004) return 0;
        return Math.min(leftover, opening);
    }

    /** What is still unpaid on the card's real items. The only source of the card's debt. */
    private double openCardTotal(long cardId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount-paid) FROM txns WHERE accounted=1 AND deleted_ts=0"
                        + " AND account_id=? AND kind='expense' AND settled=0",
                new String[]{String.valueOf(cardId)});
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    public double cardUnsettledTotal(long cardId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount-paid) FROM txns WHERE accounted=1 AND deleted_ts=0"
                        + " AND account_id=? AND kind='expense' AND settled=0",
                new String[]{String.valueOf(cardId)});
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    public int cardUnsettledCount(long cardId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM txns WHERE accounted=1 AND deleted_ts=0"
                        + " AND account_id=? AND kind='expense' AND settled=0",
                new String[]{String.valueOf(cardId)});
        int v = 0;
        if (c.moveToFirst()) v = c.getInt(0);
        c.close();
        return v;
    }

    /** Earliest due date among unsettled card purchases, or 0. */
    public long cardNextDue(long cardId) {
        long best = 0;
        for (Txn t : cardItems(cardId)) {
            if (t.settled) continue;
            if (best == 0 || t.dueTs < best) best = t.dueTs;
        }
        return best;
    }

    /**
     * How a settlement touches the accounts.
     * mode 0 = deduct from an account, 1 = add to an account, 2 = unaccounted (touches nothing).
     */
    /** Kept for callers that settle one item with an explicit mode. */
    public boolean settleCardItemAs(long txnId, long fromAccountId, long ts, int mode) {
        return settleCardItem(txnId, fromAccountId, ts, mode);
    }

    public double settleCardAllAs(long cardId, long fromAccountId, long ts, int mode) {
        Account card = account(cardId);
        if (card == null || card.outstanding <= 0) return 0;
        return settleCard(cardId, fromAccountId, card.outstanding, ts, mode);
    }

    /**
     * Pays `amount` off the card, oldest item first, splitting the payment between purchases that
     * were counted when recorded and purchases that were waiting for settlement.
     * Returns how much was actually applied. mode: 0 deduct from an account, 2 unaccounted.
     */
    /**
     * Pays any amount off the card: the oldest items first, then the opening balance he entered.
     * The card's debt is derived from those two, so paying can never leave a stray figure behind.
     */
    public double settleCard(final long cardId, final long fromAccountId, final double amount,
                             final long ts, final int mode) {
        Account card = account(cardId);
        if (card == null || amount <= 0) return 0;
        double itemsOpen = cardUnsettledTotal(cardId);
        double openingOpen = Math.max(0, card.opening - cardOpeningPaid(cardId, card.opening));
        double totalOpen = itemsOpen + openingOpen;
        if (totalOpen <= Maths.EPS) return 0;

        final double pay = Math.min(amount, totalOpen);
        // which purchases this payment covers, and whether each of them was already counted as
        // spending when it was recorded (it was not, for a purchase waiting for settlement)
        double deferred = 0;
        double counted = 0;
        double remaining = pay;
        for (Txn t : cardItems(cardId)) {
            if (t.settled || remaining <= Maths.EPS) continue;
            double left = t.amount - t.paid;
            if (left <= Maths.EPS) continue;
            double take = Math.min(remaining, left);
            // a claim charged to the card was never counted as spending when it was recorded
            // and must never be counted when it is paid off, so it settles like a counted item
            if (t.countNow || t.claimId > 0) counted += take;
            else deferred += take;
            remaining -= take;
        }
        // anything left over goes against the opening balance, and counts as money out now
        if (remaining > Maths.EPS) {
            double toOpening = Math.min(remaining, openingOpen);
            if (toOpening > Maths.EPS) deferred += toOpening;
        }

        final double deferredPay = deferred;
        final double countedPay = counted;
        final String who = fromAccountId > 0 && account(fromAccountId) != null
                ? " — من " + account(fromAccountId).name : "";

        // The only writer of a card item's paid state is reallocateCard: this method records the
        // payment movements and then lets the rebuild derive every item from them.
        inTx(() -> {
            if (mode == 2) {
                // settlement without touching another account changes only the card record
                insertTxn(cardId, "repay", pay, "سداد كريدت كارد", "سداد غير محسوب" + who, ts,
                        0, 0, false, 0, "", 0, 0, 0, false);
            } else {
                if (deferredPay > Maths.EPS) {
                    // counted now, in the month of settlement, paid out of the chosen account
                    insertTxn(fromAccountId, "expense", deferredPay, "سداد كارت",
                            "سداد مستحق كارت" + who, ts, 0, cardId, true, 0, "", 0, 0, 0, true);
                }
                if (countedPay > Maths.EPS) {
                    // already counted when it was recorded, so this only moves the account's money
                    insertTxn(cardId, "repay", countedPay, "سداد كريدت كارد", "سداد" + who, ts, 0,
                            fromAccountId, true, 0, "", 0, 0, 0, false);
                }
            }
            reallocateCard(cardId);
        });
        return pay;
    }

    /** Moves a movement in or out of the balances, reversing or applying its effect once. */
    public void setAccounted(long id, final boolean accounted) {
        inTx(() -> setAccountedRow(id, accounted));
    }

    private void setAccountedRow(long id, boolean accounted) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT account_id,kind,amount,link_acc,accounted,to_acc FROM txns WHERE _id=?",
                new String[]{String.valueOf(id)});
        if (!c.moveToFirst()) {
            c.close();
            return;
        }
        long accId = c.getLong(0);
        String kind = c.getString(1);
        double amount = c.getDouble(2);
        long linkAcc = c.getLong(3);
        boolean was = c.getInt(4) != 0;
        long toAcc = c.getLong(5);
        c.close();
        if (was == accounted) return;

        applyRow(accId, kind, amount, linkAcc, toAcc, true, was ? -1 : 1);
        ContentValues v = new ContentValues();
        v.put("accounted", accounted ? 1 : 0);
        getWritableDatabase().update("txns", v, "_id=?", new String[]{String.valueOf(id)});

        Account acc = account(accId);
        boolean cardTouched = acc != null && acc.isCard();
        if (!cardTouched && linkAcc > 0) {
            Account l = account(linkAcc);
            cardTouched = l != null && l.isCard();
        }
        if (cardTouched) reallocateCard(acc != null && acc.isCard() ? accId : linkAcc);
    }

    public void repayFromPublic(long cardId, long fromAccountId, double amount, long ts, int mode) {
        settleCard(cardId, fromAccountId, amount, ts, mode);
    }

    public boolean settleCardItem(final long txnId, final long fromAccountId, final long ts,
                                  final int mode) {
        final boolean[] ok = {false};
        inTx(() -> ok[0] = settleCardItemRow(txnId, fromAccountId, ts, mode));
        return ok[0];
    }

    private boolean settleCardItemRow(long txnId, long fromAccountId, long ts, int mode) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT account_id,kind,amount,settled,count_now,claim_id FROM txns WHERE _id=?",
                new String[]{String.valueOf(txnId)});
        if (!c.moveToFirst()) {
            c.close();
            return false;
        }
        long cardId = c.getLong(0);
        String kind = c.getString(1);
        double amount = c.getDouble(2);
        int settled = c.getInt(3);
        boolean countNow = c.getInt(4) != 0;
        boolean claimItem = c.getInt(5) != 0;
        c.close();
        if (!"expense".equals(kind) || settled == 1) return false;
        ContentValues v = new ContentValues();
        v.put("paid", amount);
        v.put("settled", 1);
        v.put("paid_acc", mode == 2 ? 0 : fromAccountId);
        getWritableDatabase().update("txns", v, "_id=?", new String[]{String.valueOf(txnId)});
        String who = fromAccountId > 0 && account(fromAccountId) != null
                ? " — من " + account(fromAccountId).name : "";
        if (mode == 2) {
            insertTxn(cardId, "repay", amount, "سداد كريدت كارد", "سداد غير محسوب" + who, ts, 0, 0,
                    false, 0, "", 0, 0, 0, false);
        } else if (countNow || claimItem) {
            insertTxn(cardId, "repay", amount, "سداد كريدت كارد", "سداد بند كارت" + who, ts, 0,
                    fromAccountId, true, 0, "", 0, 0, 0, false);
        } else {
            insertTxn(fromAccountId, "expense", amount, "سداد كارت", "سداد بند كارت" + who, ts, 0,
                    cardId, true, 0, "", 0, 0, 0, true);
        }
        return true;
    }

    /** True when this movement is a card settlement: the repay row on the card, or its pair. */
    public boolean isCardSettlement(Txn t) {
        if (t == null || t.deletedTs > 0) return false;
        if ("repay".equals(t.kind)) {
            Account a = account(t.accountId);
            return a != null && a.isCard();
        }
        if ("expense".equals(t.kind) && t.linkAcc > 0) {
            Account l = account(t.linkAcc);
            return l != null && l.isCard();
        }
        return false;
    }

    /**
     * Takes a settlement back to "no settlement": removes the movement and its pair, and the
     * card's items are rebuilt from the payments that are left, so the open items come back by
     * themselves. A pair that was edited (so it no longer matches on amount) or already deleted
     * is handled too: the card is always recomputed from what still exists, never patched.
     */
    public int undoSettlement(final Txn t) {
        final int[] out = {0};
        inTx(() -> out[0] = undoSettlementRow(t));
        return out[0];
    }

    private int undoSettlementRow(Txn t) {
        if (t == null) return 0;
        Account acc = account(t.accountId);
        long cardId = acc != null && acc.isCard() ? acc.id : t.linkAcc;
        List<Txn> rows = new ArrayList<Txn>();
        rows.add(t);
        for (Txn o : sameSettlement(t)) rows.add(o);
        if (cardId > 0) {
            Cursor c = getReadableDatabase().rawQuery("SELECT " + TXN_COLS
                            + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                            + " WHERE t.deleted_ts=0 AND t._id<>? AND ABS(t.ts-?)<1500"
                            + " AND (t.account_id=? OR t.link_acc=?)"
                            + " AND (t.kind='repay' OR t.kind='expense')",
                    new String[]{String.valueOf(t.id), String.valueOf(t.ts),
                            String.valueOf(cardId), String.valueOf(cardId)});
            while (c.moveToNext()) {
                Txn o = readTxn(c);
                boolean known = false;
                for (Txn k : rows) if (k.id == o.id) known = true;
                if (!known && isCardSettlement(o)) rows.add(o);
            }
            c.close();
        }
        int n = 0;
        for (Txn r : rows) if (deleteTxn(r.id)) n++;
        if (cardId > 0) reallocateCard(cardId);
        return n;
    }

    /** Fills in due dates for card purchases recorded before this version. */
    /** The counterpart recorded in the same settlement, if there is one. */
    public List<Txn> sameSettlement(Txn t) {
        List<Txn> out = new ArrayList<Txn>();
        if (t.linkAcc <= 0 || t.ts <= 0) return out;
        Cursor c = getReadableDatabase().rawQuery("SELECT " + TXN_COLS
                        + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        + " WHERE t.deleted_ts=0 AND t._id<>? AND t.ts=? AND ABS(t.amount-?)<0.005"
                        + " AND (t.link_acc=? OR t.account_id=?)",
                new String[]{String.valueOf(t.id), String.valueOf(t.ts),
                        String.valueOf(t.amount), String.valueOf(t.linkAcc),
                        String.valueOf(t.linkAcc)});
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();
        return out;
    }

    public void backfillCardDue() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT t._id,t.ts FROM txns t JOIN accounts a ON a._id=t.account_id"
                        + " WHERE a.type='card' AND t.kind='expense' AND t.due_ts=0", null);
        List<long[]> rows = new ArrayList<long[]>();
        while (c.moveToNext()) rows.add(new long[]{c.getLong(0), c.getLong(1)});
        c.close();
        for (long[] r : rows) {
            ContentValues v = new ContentValues();
            v.put("due_ts", Credit.dueDateFor(r[1]));
            getWritableDatabase().update("txns", v, "_id=?", new String[]{String.valueOf(r[0])});
        }
    }

    // ---------- salary cycle ----------
    public int cycleStartDay() {
        return parseInt(setting("cycle_start", "1"), 1);
    }

    public double salary() {
        String raw = setting("salary", "0");
        try {
            return Double.parseDouble(raw.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    public boolean salaryAuto() {
        return "auto".equals(setting("salary_mode", "auto"));
    }

    public void setSalaryAuto(boolean on) {
        setSetting("salary_mode", on ? "auto" : "manual");
    }

    /** Which account the salary lands in. 0 means "the first personal account". */
    public long salaryAccId() {
        long id = parseInt(setting("salary_acc", "0"), 0);
        if (id > 0) {
            Account a = account(id);
            if (a != null && !a.isCard()) return id;
        }
        return 0;
    }

    public void setSalaryAccId(long id) {
        setSetting("salary_acc", String.valueOf(id));
    }

    /** The salary lands in the bank: that is where a salary actually goes. */
    public Account salaryAccount() {
        long id = salaryAccId();
        Account a = id > 0 ? account(id) : null;
        if (a != null) return a;
        for (Account p : accounts(true)) {
            if ("bank".equals(p.type)) return p;
        }
        long first = firstPersonalAccountId();
        return first > 0 ? account(first) : null;
    }

    /** True when no account was chosen and the bank is being used because it is the bank. */
    public boolean salaryAccountIsDefault() {
        return salaryAccId() == 0;
    }

    public boolean hasBankAccount() {
        for (Account p : accounts(true)) {
            if ("bank".equals(p.type)) return true;
        }
        return false;
    }

    /**
     * True when this cycle already has the salary in it, however it got there: a posted salary,
     * or one he typed in himself under any category. Compared on the amount as well as the name
     * so a salary entered by hand can never be joined by a second one.
     */
    public boolean salaryPosted(long cycleStart, long cycleEnd) {
        double s = salary();
        if (s <= 0) return false;
        double near = Math.max(1, s * 0.01);
        Cursor c = getReadableDatabase().rawQuery(
                // both conditions: the salary is the app's own salary row. An income that only
                // happens to equal the salary, in another category, must not hide the button.
                "SELECT COUNT(*) FROM txns WHERE kind='income' AND accounted=1 AND deleted_ts=0"
                        + " AND ts>=? AND ts<? AND category='مرتب' AND ABS(amount-?)<=?",
                new String[]{String.valueOf(cycleStart), String.valueOf(cycleEnd),
                        String.valueOf(s), String.valueOf(near)});
        boolean posted = false;
        if (c.moveToFirst()) posted = c.getInt(0) > 0;
        c.close();
        return posted;
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    public long firstPersonalAccountId() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id FROM accounts WHERE type<>'card' ORDER BY sort,_id LIMIT 1", null);
        long id = 0;
        if (c.moveToFirst()) id = c.getLong(0);
        c.close();
        return id;
    }

    /** In auto mode, posts the salary once per cycle. Returns true when it posted now. */
    public boolean ensureSalaryPosted() {
        return salaryAuto() && postSalary();
    }

    /** The manual route: post this cycle's salary now, whatever the setting says. */
    public boolean postSalaryNow() {
        return postSalary();
    }

    /** Posts the salary as a real income movement dated at the start of the cycle, once. */
    private boolean postSalary() {
        final boolean[] ok = {false};
        inTx(() -> ok[0] = postSalaryRow());
        return ok[0];
    }

    private boolean postSalaryRow() {
        double s = salary();
        if (s <= 0) return false;
        long start = Util.cycleStart(System.currentTimeMillis(), cycleStartDay());
        long end = Util.cycleEnd(start, cycleStartDay());
        if (salaryPosted(start, end)) return false;
        Account target = salaryAccount();
        long acc = target == null ? 0 : target.id;
        if (acc == 0) return false;
        // dated at the start of the cycle so the expenses it covers fall inside the same period
        addTxn(acc, "income", s, "مرتب", "مرتب الدورة", start + 9L * 60 * 60 * 1000);
        return true;
    }

    // ---------- categories ----------
    private static void seedCategories(SQLiteDatabase d) {
        String[][] rows = {
                {"طعام", "0xFF4F46E5", "food", "expense"},
                {"مواصلات", "0xFF0EA5E9", "car", "expense"},
                {"فواتير", "0xFFF59E0B", "bill", "expense"},
                {"تسوق", "0xFFEC4899", "shop", "expense"},
                {"صحة", "0xFF10B981", "health", "expense"},
                {"ترفيه", "0xFF8B5CF6", "play", "expense"},
                {"تعليم", "0xFF6366F1", "book", "expense"},
                {"أخرى", "0xFF64748B", "tag", "expense"},
                {"مرتب", "0xFF059669", "wallet", "income"},
                {"شغل حر", "0xFF0EA5E9", "wallet", "income"},
                {"هدية", "0xFFEC4899", "gift", "income"},
        };
        for (int i = 0; i < rows.length; i++) {
            ContentValues v = new ContentValues();
            v.put("name", rows[i][0]);
            v.put("color", (int) Long.parseLong(rows[i][1].substring(2), 16));
            v.put("icon", rows[i][2]);
            v.put("kind", rows[i][3]);
            v.put("sort", i);
            v.put("active", 1);
            d.insert("categories", null, v);
        }
    }

    public static class Category {
        public long id;
        public String name = "";
        public int color;
        public String icon = "tag";
        public String kind = "expense";
        public int sort;
        public boolean active = true;
    }

    private Category readCategory(Cursor c) {
        Category k = new Category();
        k.id = c.getLong(0);
        k.name = c.getString(1);
        k.color = c.getInt(2);
        k.icon = c.isNull(3) ? "tag" : c.getString(3);
        k.kind = c.isNull(4) ? "expense" : c.getString(4);
        k.sort = c.getInt(5);
        k.active = c.getInt(6) != 0;
        return k;
    }

    public List<Category> categories(String kind) {
        List<Category> out = new ArrayList<Category>();
        String where = kind == null ? "" : " WHERE kind='" + kind + "'";
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT _id,name,color,icon,kind,sort,active FROM categories" + where
                        + " ORDER BY active DESC, sort, _id", null);
        while (c.moveToNext()) out.add(readCategory(c));
        c.close();
        return out;
    }

    public Category category(long id) {
        for (Category k : categories(null)) if (k.id == id) return k;
        return null;
    }

    public long categoryIdByName(String name) {
        if (name == null) return 0;
        for (Category k : categories(null)) if (k.name.equals(name)) return k.id;
        return 0;
    }

    public long addCategory(String name, int color, String icon, String kind) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("color", color);
        v.put("icon", icon);
        v.put("kind", kind);
        v.put("sort", categories(kind).size() + 1);
        v.put("active", 1);
        return getWritableDatabase().insert("categories", null, v);
    }

    public void updateCategory(long id, String name, int color, String icon, boolean active) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("color", color);
        v.put("icon", icon);
        v.put("active", active ? 1 : 0);
        getWritableDatabase().update("categories", v, "_id=?", new String[]{String.valueOf(id)});
    }

    /** Removes the category. Movements that used it keep their name and become uncategorised. */
    public void deleteCategory(long id) {
        Category k = category(id);
        getWritableDatabase().delete("categories", "_id=?", new String[]{String.valueOf(id)});
        if (k != null) {
            getWritableDatabase().delete("budgets", "cat_id=?", new String[]{String.valueOf(id)});
        }
    }

    // ---------- budgets ----------
    /** Category id -> monthly cap. */
    public List<Object[]> budgets() {
        List<Object[]> out = new ArrayList<Object[]>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT b._id,b.cat_id,b.amount,k.name,k.color,k.icon FROM budgets b"
                        + " LEFT JOIN categories k ON k._id=b.cat_id"
                        + " WHERE b.active=1 ORDER BY b._id", null);
        while (c.moveToNext()) {
            out.add(new Object[]{c.getLong(0), c.getLong(1), c.getDouble(2),
                    c.isNull(3) ? "بدون تصنيف" : c.getString(3), c.getInt(4),
                    c.isNull(5) ? "tag" : c.getString(5)});
        }
        c.close();
        return out;
    }

    public double budgetFor(long catId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT amount FROM budgets WHERE cat_id=? AND active=1 LIMIT 1",
                new String[]{String.valueOf(catId)});
        double v = 0;
        if (c.moveToFirst()) v = c.getDouble(0);
        c.close();
        return v;
    }

    public void setBudget(long catId, double amount) {
        getWritableDatabase().delete("budgets", "cat_id=?", new String[]{String.valueOf(catId)});
        if (amount <= 0) return;
        ContentValues v = new ContentValues();
        v.put("cat_id", catId);
        v.put("amount", amount);
        v.put("active", 1);
        getWritableDatabase().insert("budgets", null, v);
    }

    /** What was spent in a category in a range. Unaccounted entries and transfers never count. */
    public double spentInCategory(long catId, long from, long to) {
        Category k = category(catId);
        String name = k == null ? "" : k.name;
        Cursor c = getReadableDatabase().rawQuery(
                // deleted_ts=0: an expense in the trash is not spending, and a budget that
                // counted it would disagree with every other screen the moment he deleted one
                "SELECT SUM(amount) FROM txns WHERE kind='expense' AND accounted=1"
                        + " AND deleted_ts=0 AND ts>=? AND ts<?"
                        + " AND (cat_id=? OR (cat_id=0 AND category=?))",
                new String[]{String.valueOf(from), String.valueOf(to),
                        String.valueOf(catId), name});
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    // ---------- installments ----------
    /** Records a card purchase as N monthly installments, each its own due item. */
    public int addInstallments(final long cardId, final double total, final int count,
                               final String category, final String note, final long ts,
                               final long catId, final boolean countNow) {
        final int[] n = {0};
        inTx(() -> n[0] = addInstallmentsRow(cardId, total, count, category, note, ts, catId,
                countNow));
        return n[0];
    }

    private int addInstallmentsRow(long cardId, double total, int count, String category,
                                   String note, long ts, long catId, boolean countNow) {
        if (count < 2) return 0;
        double per = Math.floor(total / count * 100 + 0.5) / 100;
        double last = total - per * (count - 1);
        String group = "ins" + ts + "-" + (int) (Math.random() * 100000);
        long due = Credit.dueDateFor(ts);
        for (int i = 0; i < count; i++) {
            double amount = i == count - 1 ? last : per;
            long dueTs = Util.addMonths(due, i);
            Account acc = account(cardId);
            ContentValues v = new ContentValues();
            v.put("account_id", cardId);
            v.put("kind", "expense");
            v.put("amount", amount);
            v.put("category", category);
            v.put("note", note);
            v.put("ts", ts);
            v.put("recurring_id", 0);
            v.put("link_acc", 0);
            v.put("due_ts", dueTs);
            v.put("settled", 0);
            v.put("accounted", 1);
            v.put("to_acc", 0);
            v.put("inst_group", group);
            v.put("inst_no", i + 1);
            v.put("inst_total", count);
            v.put("cat_id", catId);
            v.put("count_now", countNow ? 1 : 0);
            getWritableDatabase().insert("txns", null, v);
            applyRow(cardId, "expense", amount, 0, 0, true, 1);
        }
        return count;
    }

    public int countInstallments(String group) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM txns WHERE inst_group=?", new String[]{group});
        int n = 0;
        if (c.moveToFirst()) n = c.getInt(0);
        c.close();
        return n;
    }

    // ---------- company claims (ليا عند الشركة) ----------
    /** How long a reimbursement usually takes. A habit, not a promise, so it is his to set. */
    public int claimUsualDays() {
        return Math.max(1, parseInt(setting("claim_usual_days", "15"), 15));
    }

    public void setClaimUsualDays(int days) {
        setSetting("claim_usual_days", String.valueOf(Math.max(1, days)));
    }

    // Two different things live in one list and are never added together:
    //   paid  - his own money is out with the company until it comes back
    //   free  - money arrives without him paying anything first
    // Neither is spending and neither is income, so neither ever touches صرفت.
    private static final String CLAIM_COLS =
            "_id,kind,name,amount,account_id,state,created_ts,submitted_ts,expected_ts,"
                    + "settled_ts,settle_acc,note,txn_id";

    /** Open claims oldest first; settled ones after them, newest first. */
    public List<Claim> claims(boolean includeSettled) {
        List<Claim> out = new ArrayList<Claim>();
        Cursor c = getReadableDatabase().rawQuery("SELECT " + CLAIM_COLS + " FROM claims"
                + " WHERE deleted_ts=0"
                + " ORDER BY (state='settled') ASC,"
                + " CASE WHEN state='settled' THEN -settled_ts"
                + " ELSE CASE WHEN submitted_ts>0 THEN submitted_ts ELSE created_ts END END ASC",
                null);
        while (c.moveToNext()) {
            Claim k = readClaim(c);
            if (!includeSettled && k.isSettled()) continue;
            out.add(k);
        }
        c.close();
        return out;
    }

    public Claim claim(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + CLAIM_COLS + " FROM claims"
                + " WHERE _id=? AND deleted_ts=0", new String[]{String.valueOf(id)});
        Claim k = null;
        if (c.moveToFirst()) k = readClaim(c);
        c.close();
        return k;
    }

    private Claim readClaim(Cursor c) {
        Claim k = new Claim();
        k.id = c.getLong(0);
        k.kind = c.getString(1);
        k.name = c.getString(2);
        k.amount = c.getDouble(3);
        k.accountId = c.getLong(4);
        k.state = c.getString(5);
        k.createdTs = c.getLong(6);
        k.submittedTs = c.getLong(7);
        k.expectedTs = c.getLong(8);
        k.settledTs = c.getLong(9);
        k.settleAcc = c.getLong(10);
        k.note = c.getString(11) == null ? "" : c.getString(11);
        k.txnId = c.getLong(12);
        return k;
    }

    /** His own money that is out with the company right now. */
    public double claimsOut() {
        return claimSum("paid");
    }

    /** What is expected to come in without him having paid anything. */
    public double claimsIn() {
        return claimSum("free");
    }

    /** The two totals the work screen carries, and the fiscal year they cover. */
    public static class ClaimTotals {
        public double cameBack;   // paid items that settled: money that really arrived
        public double expenses;   // every مصروف he recorded, settled or not
        public long fromTs;       // first day of the fiscal year the figures cover
        public long toTs;         // its last day
    }

    /**
     * What has come back to him, and everything he has recorded as a مصروف, inside the fiscal year
     * that holds today. The year runs 1 July to 30 June and the money is counted in the year the
     * item was recorded in, so one year's amounts never carry into the next: a total without its
     * period, and a period that never ends, are both numbers he cannot place.
     */
    public ClaimTotals claimTotals() {
        return claimTotals(Util.fiscalStart(System.currentTimeMillis()));
    }

    /** The two totals for one fiscal year, the one that starts on the day given. */
    public ClaimTotals claimTotals(long fiscalStartTs) {
        ClaimTotals t = new ClaimTotals();
        t.fromTs = Util.fiscalStart(fiscalStartTs);
        long next = Util.fiscalNext(t.fromTs);
        t.toTs = next - 1;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(CASE WHEN kind='paid' AND state='settled' THEN amount ELSE 0 END),"
                        + " SUM(CASE WHEN kind='free' THEN amount ELSE 0 END)"
                        + " FROM claims WHERE deleted_ts=0 AND created_ts>=? AND created_ts<?",
                new String[]{String.valueOf(t.fromTs), String.valueOf(next)});
        if (c.moveToFirst()) {
            if (!c.isNull(0)) t.cameBack = c.getDouble(0);
            if (!c.isNull(1)) t.expenses = c.getDouble(1);
        }
        c.close();
        return t;
    }

    /**
     * Every fiscal year he has a record in, newest first, and always the year that holds today so
     * there is somewhere to land even before anything is recorded in it.
     */
    public List<Long> claimYears() {
        List<Long> out = new ArrayList<Long>();
        out.add(Util.fiscalStart(System.currentTimeMillis()));
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT created_ts FROM claims WHERE deleted_ts=0", null);
        while (c.moveToNext()) {
            long y = Util.fiscalStart(c.getLong(0));
            boolean seen = false;
            for (int i = 0; i < out.size(); i++) {
                if (out.get(i) == y) { seen = true; break; }
            }
            if (!seen) out.add(y);
        }
        c.close();
        // newest first: a year he is more likely to want is nearer the top of the sheet
        for (int i = 1; i < out.size(); i++) {
            long v = out.get(i);
            int j = i - 1;
            while (j >= 0 && out.get(j) < v) {
                out.set(j + 1, out.get(j));
                j--;
            }
            out.set(j + 1, v);
        }
        return out;
    }

    /**
     * The claims the screen shows for one fiscal year: that year's records, plus every item that is
     * still open whatever year it was recorded in. The open ones are the money he is still chasing,
     * and the band above the list counts them, so a year choice must never hide them.
     */
    public List<Claim> claimsForYear(long fiscalStartTs) {
        long from = Util.fiscalStart(fiscalStartTs);
        long to = Util.fiscalNext(from);
        List<Claim> out = new ArrayList<Claim>();
        for (Claim k : claims(true)) {
            if (!k.isSettled() || (k.createdTs >= from && k.createdTs < to)) out.add(k);
        }
        return out;
    }

    private double claimSum(String kind) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount) FROM claims WHERE deleted_ts=0 AND kind=?"
                        + " AND state<>'settled'", new String[]{kind});
        double v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getDouble(0);
        c.close();
        return v;
    }

    /** The day the longest-waiting claim was submitted, or 0 when nothing is waiting. */
    public long oldestWaiting() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MIN(submitted_ts) FROM claims WHERE deleted_ts=0 AND state='waiting'"
                        + " AND submitted_ts>0", null);
        long v = 0;
        if (c.moveToFirst() && !c.isNull(0)) v = c.getLong(0);
        c.close();
        return v;
    }

    public int openClaimCount() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM claims WHERE deleted_ts=0 AND state<>'settled'", null);
        int v = 0;
        if (c.moveToFirst()) v = c.getInt(0);
        c.close();
        return v;
    }

    public boolean isClaimTxn(Txn t) {
        return t != null && t.claimId > 0;
    }

    private void tagClaim(long txnId, long claimId) {
        if (txnId <= 0) return;
        ContentValues v = new ContentValues();
        v.put("claim_id", claimId);
        getWritableDatabase().update("txns", v, "_id=?", new String[]{String.valueOf(txnId)});
    }

    /**
     * Records a claim and the money it moves, in one transaction.
     * Paid from a personal account: the balance drops now, and صرفت is not touched.
     * Paid from the card: it becomes a card item, so the debt rises exactly as it does for any
     * purchase, and it is flagged so paying the card off can never turn it into spending.
     * The free kind moves no money at all.
     */
    public long addClaim(final String kind, final String name, final double amount,
                         final long accountId, final long dateTs, final long expectedTs,
                         final String note) {
        final long[] id = {0};
        inTx(() -> {
            final String k = "free".equals(kind) ? "free" : "paid";
            ContentValues v = new ContentValues();
            v.put("kind", k);
            v.put("name", name == null ? "" : name);
            v.put("amount", Math.max(0, amount));
            v.put("account_id", "free".equals(k) ? 0 : accountId);
            v.put("state", "free".equals(k) ? "expected" : "paper");
            v.put("created_ts", dateTs);
            v.put("expected_ts", Math.max(0, expectedTs));
            v.put("note", note == null ? "" : note);
            long cid = getWritableDatabase().insert("claims", null, v);
            long tid = 0;
            if (!"free".equals(k) && amount > 0 && accountId > 0) {
                Account acc = account(accountId);
                if (acc != null && acc.isCard()) {
                    tid = insertTxnRow(accountId, "expense", amount, "ليا عند الشركة",
                            v.getAsString("name"), dateTs, 0, 0, true, 0, "", 0, 0, 0, false, 0);
                } else if (acc != null) {
                    tid = insertTxnRow(accountId, "claim", amount, "ليا عند الشركة",
                            v.getAsString("name"), dateTs, 0, 0, true, 0, "", 0, 0, 0, false, 0);
                }
                tagClaim(tid, cid);
            }
            ContentValues up = new ContentValues();
            up.put("txn_id", tid);
            getWritableDatabase().update("claims", up, "_id=?", new String[]{String.valueOf(cid)});
            // the amount he typed is the item's first receipt, so the two can never drift apart
            if (amount > 0) {
                ContentValues r = new ContentValues();
                r.put("claim_id", cid);
                r.put("amount", Math.max(0, amount));
                r.put("account_id", "free".equals(k) ? 0 : accountId);
                r.put("ts", dateTs);
                r.put("note", note == null ? "" : note);
                r.put("txn_id", tid);
                r.put("kind", KIND_BILL);
                getWritableDatabase().insert("claim_receipts", null, r);
            }
            id[0] = cid;
        });
        return id[0];
    }

    // ---------- receipts inside one item ----------
    public static class ClaimReceipt {
        public long id, claimId, accountId, ts, txnId;
        public double amount;
        public String note = "";
        public String kind = KIND_BILL;   // bill = فاتورة | visit = كشف
    }

    /** The two papers a receipt can be: a bill of any kind, or the doctor's own fee. */
    public static final String KIND_BILL = "bill";
    public static final String KIND_VISIT = "visit";

    /** Anything unrecognised is a bill: the column never carries a third value. */
    private static String kindOf(String kind) {
        return KIND_VISIT.equals(kind) ? KIND_VISIT : KIND_BILL;
    }

    /** The receipts of one item, oldest first: the order he added them in. */
    public List<ClaimReceipt> claimReceipts(long claimId) {
        List<ClaimReceipt> out = new ArrayList<ClaimReceipt>();
        Cursor c = getReadableDatabase().rawQuery("SELECT _id,claim_id,amount,account_id,ts,note,txn_id,kind"
                        + " FROM claim_receipts"
                        + " WHERE claim_id=? AND deleted_ts=0 ORDER BY ts ASC, _id ASC",
                new String[]{String.valueOf(claimId)});
        while (c.moveToNext()) {
            ClaimReceipt r = new ClaimReceipt();
            r.id = c.getLong(0);
            r.claimId = c.getLong(1);
            r.amount = c.getDouble(2);
            r.accountId = c.getLong(3);
            r.ts = c.getLong(4);
            r.note = c.getString(5) == null ? "" : c.getString(5);
            r.txnId = c.getLong(6);
            r.kind = c.getString(7) == null ? KIND_BILL : c.getString(7);
            out.add(r);
        }
        c.close();
        return out;
    }

    public int claimReceiptCount(long claimId) {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM claim_receipts"
                + " WHERE claim_id=? AND deleted_ts=0", new String[]{String.valueOf(claimId)});
        int v = 0;
        if (c.moveToFirst()) v = c.getInt(0);
        c.close();
        return v;
    }

    /**
     * Which accounts the money came out of, for one item: account id to the sum that left it,
     * biggest first. An item paid in one go has one entry, so the caller can name the account
     * without printing a figure that is already on the screen.
     */
    public LinkedHashMap<Long, Double> claimSources(long claimId) {
        return sources("r.claim_id=?", new String[]{String.valueOf(claimId)});
    }

    /** The same split across every open paid item, for the band at the top. */
    public LinkedHashMap<Long, Double> openClaimSources() {
        return sources("k.deleted_ts=0 AND k.kind='paid' AND k.state<>'settled'", null);
    }

    private LinkedHashMap<Long, Double> sources(String where, String[] args) {
        LinkedHashMap<Long, Double> out = new LinkedHashMap<Long, Double>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT r.account_id,SUM(r.amount) FROM claim_receipts r"
                        + " JOIN claims k ON k._id=r.claim_id"
                        + " WHERE r.deleted_ts=0 AND r.account_id>0 AND " + where
                        + " GROUP BY r.account_id ORDER BY SUM(r.amount) DESC", args);
        while (c.moveToNext()) out.put(c.getLong(0), c.getDouble(1));
        c.close();
        return out;
    }

    /**
     * One more receipt in an item. The money leaves the account exactly as it did when the item
     * was first recorded - cash, wallet or bank as a claim row, the card as a card item - so the
     * account, the card's debt and the item's total all move together, in one transaction.
     */
    public long addClaimReceipt(final long claimId, final double amount, final String note,
                                final long accountId, final long ts, final String kind) {
        final long[] id = {0};
        inTx(() -> {
            Claim k = claim(claimId);
            if (k == null || k.isSettled() || amount <= 0) return;
            final long acc = k.isPaid() ? accountId : 0;
            long tid = 0;
            if (acc > 0) {
                Account a = account(acc);
                if (a != null && a.isCard()) {
                    tid = insertTxnRow(acc, "expense", amount, "ليا عند الشركة", k.name,
                            ts, 0, 0, true, 0, "", 0, 0, 0, false, 0);
                } else if (a != null) {
                    tid = insertTxnRow(acc, "claim", amount, "ليا عند الشركة", k.name,
                            ts, 0, 0, true, 0, "", 0, 0, 0, false, 0);
                }
                tagClaim(tid, claimId);
            }
            ContentValues v = new ContentValues();
            v.put("claim_id", claimId);
            v.put("amount", amount);
            v.put("account_id", acc);
            v.put("ts", ts);
            v.put("note", note == null ? "" : note);
            v.put("txn_id", tid);
            v.put("kind", kindOf(kind));
            id[0] = getWritableDatabase().insert("claim_receipts", null, v);
            recomputeClaimAmount(claimId);
        });
        return id[0];
    }

    /** Corrects a receipt in place: the old money row goes and a new one is written for the change. */
    public void updateClaimReceipt(final long receiptId, final double amount, final String note,
                                   final long accountId, final long ts, final String kind) {
        inTx(() -> {
            long claimId = 0, oldTxn = 0;
            Cursor c = getReadableDatabase().rawQuery(
                    "SELECT claim_id,txn_id FROM claim_receipts WHERE _id=?",
                    new String[]{String.valueOf(receiptId)});
            if (c.moveToFirst()) {
                claimId = c.getLong(0);
                oldTxn = c.getLong(1);
            }
            c.close();
            Claim k = claim(claimId);
            if (k == null) return;
            if (oldTxn > 0) {
                deleteTxn(oldTxn);
                hardDeleteTxn(oldTxn);
            }
            final long acc = k.isPaid() ? accountId : 0;
            long tid = 0;
            if (acc > 0 && amount > 0) {
                Account a = account(acc);
                if (a != null && a.isCard()) {
                    tid = insertTxnRow(acc, "expense", amount, "ليا عند الشركة", k.name,
                            ts, 0, 0, true, 0, "", 0, 0, 0, false, 0);
                } else if (a != null) {
                    tid = insertTxnRow(acc, "claim", amount, "ليا عند الشركة", k.name,
                            ts, 0, 0, true, 0, "", 0, 0, 0, false, 0);
                }
                tagClaim(tid, claimId);
            }
            ContentValues v = new ContentValues();
            v.put("amount", amount);
            v.put("account_id", acc);
            v.put("ts", ts);
            v.put("note", note == null ? "" : note);
            v.put("txn_id", tid);
            v.put("kind", kindOf(kind));
            getWritableDatabase().update("claim_receipts", v, "_id=?",
                    new String[]{String.valueOf(receiptId)});
            recomputeClaimAmount(claimId);
        });
    }

    /** Takes a receipt out and puts its money back where it came from. */
    public void deleteClaimReceipt(final long receiptId) {
        inTx(() -> {
            long claimId = 0, tid = 0;
            Cursor c = getReadableDatabase().rawQuery(
                    "SELECT claim_id,txn_id FROM claim_receipts WHERE _id=?",
                    new String[]{String.valueOf(receiptId)});
            if (c.moveToFirst()) {
                claimId = c.getLong(0);
                tid = c.getLong(1);
            }
            c.close();
            if (tid > 0) {
                deleteTxn(tid);
                hardDeleteTxn(tid);
            }
            getWritableDatabase().delete("claim_receipts", "_id=?",
                    new String[]{String.valueOf(receiptId)});
            if (claimId > 0) recomputeClaimAmount(claimId);
        });
    }

    /** The item's figure is its receipts, added up. Nothing else ever writes it. */
    private void recomputeClaimAmount(long claimId) {
        double sum = 0;
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT SUM(amount) FROM claim_receipts WHERE claim_id=? AND deleted_ts=0",
                new String[]{String.valueOf(claimId)});
        if (c.moveToFirst() && !c.isNull(0)) sum = c.getDouble(0);
        c.close();
        ContentValues v = new ContentValues();
        v.put("amount", sum);
        getWritableDatabase().update("claims", v, "_id=?", new String[]{String.valueOf(claimId)});
    }

    /** Renaming an item, and its note. The money lives in the receipts, not here. */
    public void renameClaim(final long id, final String name, final String note) {
        ContentValues v = new ContentValues();
        v.put("name", name == null ? "" : name);
        v.put("note", note == null ? "" : note);
        getWritableDatabase().update("claims", v, "_id=?", new String[]{String.valueOf(id)});
    }

    /** He handed the paperwork in: the clock starts here. */
    public void submitClaim(final long id, final long ts) {
        inTx(() -> {
            ContentValues v = new ContentValues();
            v.put("state", "waiting");
            v.put("submitted_ts", ts);
            getWritableDatabase().update("claims", v, "_id=? AND state='paper'",
                    new String[]{String.valueOf(id)});
        });
    }

    /**
     * The money came down. It lands in a personal account and is never income: it is his own
     * money coming back. The card is not touched here - what he owes the bank is a separate
     * question that his own card payment answers.
     */
    public void settleClaim(final long id, final long toAccountId, final long ts) {
        inTx(() -> {
            Claim k = claim(id);
            if (k == null || k.isSettled()) return;
            Account to = toAccountId > 0 ? account(toAccountId) : null;
            long into = to != null && !to.isCard() ? toAccountId : 0;
            ContentValues v = new ContentValues();
            v.put("state", "settled");
            v.put("settled_ts", ts);
            v.put("settle_acc", into);
            getWritableDatabase().update("claims", v, "_id=?", new String[]{String.valueOf(id)});
            if (into > 0 && k.amount > 0) {
                // A reimbursement is his own money coming back, so it is never income. Money
                // from a no-payment claim is new money, so that one is income in the month it
                // lands. The two paths are separate on purpose: one pound, one entry.
                // count_now is what makes a row count as income, so only the no-payment
                // arrival carries it: the reimbursement must never show up as a gain
                long t = k.isPaid()
                        ? insertTxnRow(into, "claim_in", k.amount, "ليا عند الشركة", k.name, ts,
                        0, 0, true, 0, "", 0, 0, 0, false, 0)
                        : insertTxnRow(into, "income", k.amount, "ليا عند الشركة", k.name, ts,
                        0, 0, true, 0, "", 0, 0, 0, true, 0);
                tagClaim(t, id);
            }
        });
    }

    /** Takes a settled claim back to waiting, and takes the money row with it. */
    public void unsettleClaim(final long id) {
        inTx(() -> {
            Claim k = claim(id);
            if (k == null || !k.isSettled()) return;
            // only the arrival row goes: the money that left when he recorded it stays where
            // it is, so the claim simply goes back to waiting
            for (Txn t : claimTxns(id, null)) {
                if (!"claim_in".equals(t.kind) && !"income".equals(t.kind)) continue;
                deleteTxn(t.id);
                hardDeleteTxn(t.id);
            }
            ContentValues v = new ContentValues();
            v.put("state", k.isPaid() ? (k.submittedTs > 0 ? "waiting" : "paper") : "expected");
            v.put("settled_ts", 0);
            v.put("settle_acc", 0);
            getWritableDatabase().update("claims", v, "_id=?", new String[]{String.valueOf(id)});
        });
    }

    /** Removes the claim and every money row it owns, so no balance is left behind. */
    public void deleteClaim(final long id) {
        inTx(() -> {
            for (Txn t : claimTxns(id, null)) {
                deleteTxn(t.id);
                hardDeleteTxn(t.id);
            }
            getWritableDatabase().delete("claim_receipts", "claim_id=?",
                    new String[]{String.valueOf(id)});
            getWritableDatabase().delete("claims", "_id=?", new String[]{String.valueOf(id)});
        });
    }

    private List<Txn> claimTxns(long claimId, String kind) {
        List<Txn> out = new ArrayList<Txn>();
        Cursor c = getReadableDatabase().rawQuery("SELECT " + TXN_COLS
                        + " FROM txns t LEFT JOIN accounts a ON a._id=t.account_id"
                        + " WHERE t.claim_id=? AND t.deleted_ts=0"
                        + (kind == null ? "" : " AND t.kind=?")
                        + " ORDER BY t.ts ASC",
                kind == null ? new String[]{String.valueOf(claimId)}
                        : new String[]{String.valueOf(claimId), kind});
        while (c.moveToNext()) out.add(readTxn(c));
        c.close();
        return out;
    }

    // ---------- headline number ----------
    /** Personal accounts minus what the card owes. Unaccounted entries are already excluded. */
    public double netAvailable() {
        Account card = card();
        double owed = card == null ? 0 : card.outstanding;
        return totalPersonal() - owed;
    }

    // ---------- backup / restore ----------
    public File dbFile() {
        return appCtx.getDatabasePath(NAME);
    }

    /** Copies the whole database to dest. Safe to call while the app is running. */
    public void exportTo(File dest) throws java.io.IOException {
        try {
            getWritableDatabase().execSQL("PRAGMA wal_checkpoint(FULL)");
        } catch (RuntimeException ignored) {
        }
        close();
        java.io.InputStream in = new java.io.FileInputStream(dbFile());
        java.io.OutputStream out = new java.io.FileOutputStream(dest);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            in.close();
            out.close();
        }
    }

    /** Replaces everything with the backup file. Caller must confirm with the user first. */
    public void importFrom(File src) throws java.io.IOException {
        close();
        File target = dbFile();
        File parent = target.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        java.io.InputStream in = new java.io.FileInputStream(src);
        java.io.OutputStream out = new java.io.FileOutputStream(target);
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            in.close();
            out.close();
        }
        File wal = new File(target.getPath() + "-wal");
        File shm = new File(target.getPath() + "-shm");
        if (wal.exists()) wal.delete();
        if (shm.exists()) shm.delete();
    }

    /** The schema version a backup file was written by, or -1 when it cannot be read. */
    public static int backupVersion(File f) {
        SQLiteDatabase d = null;
        try {
            d = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            Cursor c = d.rawQuery("PRAGMA user_version", null);
            int v = c.moveToFirst() ? c.getInt(0) : -1;
            c.close();
            return v;
        } catch (RuntimeException e) {
            return -1;
        } finally {
            if (d != null) {
                try {
                    d.close();
                } catch (RuntimeException ignored) {
                }
            }
        }
    }

    /** True when the file is a database SQLite itself considers intact. */
    public static boolean backupIsSound(File f) {
        SQLiteDatabase d = null;
        try {
            d = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            Cursor c = d.rawQuery("PRAGMA integrity_check", null);
            boolean ok = c.moveToFirst() && "ok".equalsIgnoreCase(c.getString(0));
            c.close();
            return ok;
        } catch (RuntimeException e) {
            return false;
        } finally {
            if (d != null) {
                try {
                    d.close();
                } catch (RuntimeException ignored) {
                }
            }
        }
    }

    /** Reads what a backup file holds, without touching the live database. */
    public static String describeBackup(File f) {
        SQLiteDatabase d = null;
        try {
            d = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            int txns = count(d, "txns");
            int accs = count(d, "accounts");
            int debts = count(d, "debts");
            int bills = count(d, "recurring");
            int cats = count(d, "categories");
            return "حركات: " + txns + " · حسابات: " + accs + " · ديون: " + debts
                    + " · فواتير: " + bills + " · تصنيفات: " + cats;
        } catch (RuntimeException e) {
            return null;
        } finally {
            if (d != null) {
                try {
                    d.close();
                } catch (RuntimeException ignored) {
                }
            }
        }
    }

    private static int count(SQLiteDatabase d, String table) {
        Cursor c = null;
        try {
            c = d.rawQuery("SELECT COUNT(*) FROM " + table, null);
            if (c.moveToFirst()) return c.getInt(0);
            return 0;
        } catch (RuntimeException e) {
            return -1;
        } finally {
            if (c != null) c.close();
        }
    }
}
