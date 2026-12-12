package com.instinct.masareef;

import android.view.View;
import android.widget.LinearLayout;

import java.util.List;

/** Everything deleted in the last month, with restore. Reached from the settings. */
public class TrashActivity extends BaseActivity {

    private static final int KEEP_DAYS = 30;

    @Override
    protected void build() {
        setTitleText("المحذوف");

        LinearLayout note = Ui.card(this);
        note.addView(Ui.text(this, "بيفضل هنا شهر", 14, Ui.TEXT, true));
        note.addView(Ui.muted(this, "أي حركة تحذفها بتتقفل على أثرها في الأرصدة، وتنزل تحت في صفحتها"
                + " مشطوبة. تقدر ترجّعها من هنا خلال " + KEEP_DAYS + " يوم."));
        page.addView(note, Rows.blockSmall(this));

        List<Db.Txn> trash = db.trashedTxns(KEEP_DAYS);
        if (trash.isEmpty()) {
            LinearLayout e = Ui.card(this);
            e.addView(Ui.muted(this, "مفيش حاجة محذوفة."));
            page.addView(e, Rows.blockSmall(this));
            return;
        }

        for (final Db.Txn t : trash) {
            page.addView(Rows.txnDeleted(this, t, v -> new android.app.AlertDialog.Builder(this)
                    .setTitle(Util.num(t.amount))
                    .setItems(new String[]{"استرجاع", "حذف نهائي"}, (d, which) -> {
                        if (which == 0) {
                            toast(db.restoreTxn(t.id) ? "رجعت تاني"
                                    : "مش هينفع ترجّعها — فيه نسخة شغالة منها");
                        } else {
                            db.hardDeleteTxn(t.id);
                            toast("اتشالت خالص");
                        }
                        rebuild();
                    }).show()));
        }

        page.addView(Ui.softButton(this, "مسح المحذوف الأقدم من شهر", v -> {
            db.purgeTrash(KEEP_DAYS);
            toast("اتمسح");
            rebuild();
        }), Rows.blockSmall(this));
    }

    @Override
    protected int litTab() {
        return 0;
    }
}
