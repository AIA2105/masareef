package com.instinct.masareef;

import android.app.AlertDialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** Custom categories: name, colour and icon, used by the add screen, filters and reports. */
public class CategoriesActivity extends BaseActivity {

    private static final String[] ICON_KEYS = {"tag", "food", "car", "bill", "shop", "health",
            "play", "book", "gift", "wallet"};
    private static final String[] ICON_NAMES = {"عام", "طعام", "مواصلات", "فاتورة", "تسوق",
            "صحة", "ترفيه", "تعليم", "هدية", "محفظة"};
    private static final int[] COLORS = {0xFF4F46E5, 0xFF0EA5E9, 0xFFF59E0B, 0xFFEC4899,
            0xFF10B981, 0xFF8B5CF6, 0xFF6366F1, 0xFF64748B};

    @Override
    protected void build() {
        setTitleText("التصنيفات");
        headerAction(IconView.PLUS, v -> edit(null));

        page.addView(Ui.muted(this, "التصنيفات دي هي اللي بتظهر في شاشة الإضافة والبحث "
                + "والتقارير. تقدر تعدّل الافتراضية أو تمسحها وتضيف بتاعتك.", 11.5f),
                Rows.blockSmall(this));

        for (String kind : new String[]{"expense", "income"}) {
            page.addView(section(kind.equals("income") ? "الدخل" : "المصروفات"));
            List<Db.Category> cats = db.categories(kind);
            for (final Db.Category c : cats) {
                LinearLayout row = Ui.horizontal(this);
                row.setBackground(Ui.round(Ui.CARD, 16, this));
                row.setPadding(Ui.dp(this, Ui.PAD_H), Ui.dp(this, Ui.PAD_V), Ui.dp(this, Ui.PAD_H), Ui.dp(this, Ui.PAD_V));

                android.widget.FrameLayout tile = Rows.iconTile(this, Rows.glyphFor(c.icon),
                        c.color == 0 ? Ui.PRIMARY : c.color);
                row.addView(tile, new LinearLayout.LayoutParams(Ui.dp(this, 34), Ui.dp(this, 34)));

                TextView name = Ui.text(this, c.name + (c.active ? "" : "  (موقوف)"), 14,
                        c.active ? Ui.TEXT : Ui.MUTED, true);
                name.setPadding(Ui.dp(this, 10), 0, 0, 0);
                row.addView(name, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(Ui.text(this, c.kind.equals("income") ? "دخل" : "مصروف", 11.5f,
                        Ui.MUTED, false));
                row.setOnClickListener(v -> edit(c));
                page.addView(row, Rows.blockSmall(this));
            }
        }
    }

    private void edit(final Db.Category existing) {
        LinearLayout box = Ui.vertical(this);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        final EditText name = input("اسم التصنيف", InputType.TYPE_CLASS_TEXT);
        if (existing != null) name.setText(existing.name);
        box.addView(name);

        final String[] icon = {existing == null ? "tag" : existing.icon};
        final int[] color = {existing == null ? COLORS[0] : (existing.color == 0 ? COLORS[0] : existing.color)};
        final String[] kind = {existing == null ? "expense" : existing.kind};

        box.addView(Ui.muted(this, "الشكل", 12));
        LinearLayout icons = Ui.horizontal(this);
        int i = 0;
        for (int k = 0; k < ICON_KEYS.length; k++) {
            final String key = ICON_KEYS[k];
            LinearLayout cell = Ui.vertical(this);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
            cell.setBackground(Ui.round(key.equals(icon[0]) ? Ui.SOFT : Ui.CARD, 12, this));
            android.widget.FrameLayout tile = Rows.iconTile(this, Rows.glyphFor(key), color[0]);
            cell.addView(tile, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
            TextView label = Ui.text(this, ICON_NAMES[k], 9, Ui.MUTED, false);
            label.setGravity(Gravity.CENTER);
            cell.addView(label);
            cell.setOnClickListener(v -> {
                icon[0] = key;
                edit(existing == null ? null : existing);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            p.leftMargin = Ui.dp(this, 2);
            p.rightMargin = Ui.dp(this, 2);
            icons.addView(cell, p);
            if (++i % 5 == 0) {
                box.addView(icons, Rows.blockSmall(this));
                icons = Ui.horizontal(this);
            }
        }
        if (icons.getChildCount() > 0) box.addView(icons, Rows.blockSmall(this));

        box.addView(Ui.muted(this, "اللون", 12));
        LinearLayout colors = Ui.horizontal(this);
        for (final int col : COLORS) {
            View dot = new View(this);
            dot.setBackground(Ui.round(col, 999, this));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    Ui.dp(this, 26), Ui.dp(this, 26));
            p.leftMargin = Ui.dp(this, 3);
            p.rightMargin = Ui.dp(this, 3);
            p.topMargin = Ui.dp(this, 6);
            colors.addView(dot, p);
            dot.setOnClickListener(v -> {
                color[0] = col;
                edit(existing);
            });
        }
        box.addView(colors, Rows.blockSmall(this));

        box.addView(Ui.seg(this, new String[]{"مصروف", "دخل"},
                existing == null ? 0 : (existing.kind.equals("income") ? 1 : 0),
                idx -> {
                    kind[0] = idx == 0 ? "expense" : "income";
                    edit(existing);
                }), Rows.block(this));

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "تصنيف جديد" : "تعديل التصنيف")
                .setView(box)
                .setPositiveButton("حفظ", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.length() == 0) {
                        toast("اكتب اسم");
                        return;
                    }
                    if (existing == null) {
                        db.addCategory(n, color[0], icon[0], kind[0]);
                    } else {
                        db.updateCategory(existing.id, n, color[0], icon[0], existing.active);
                    }
                    rebuild();
                })
                .setNegativeButton("إلغاء", null);
        if (existing != null) {
            b.setNeutralButton(existing.active ? "إيقاف" : "تنشيط", (d, w) -> {
                db.updateCategory(existing.id, existing.name, existing.color, existing.icon,
                        !existing.active);
                rebuild();
            });
        }
        b.show();
    }

    @Override
    protected int litTab() {
        return 0;
    }
}
