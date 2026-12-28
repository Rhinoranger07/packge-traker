package com.packagetracker.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.BitmapFactory;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.List;
import java.util.UUID;

public final class MainActivity extends Activity {
    private Theme theme;
    private static final String[] TABS = { "Active", "Paid", "Sent", "All packages", "Stats", "Add package", "Settings" };
    private static final int SCAN_IN = 1, SCAN_OUT = 2, PICK_WALLPAPER = 3, SAVE_CSV = 4;

    private Db db;
    private int tab = 0;
    private String search = "", pendingCsv;
    private ImageView wallpaper;
    private LinearLayout tabBar, navBar, body, list;
    private TextView heading;

    @Override protected void onCreate(Bundle state) {
        theme = new Theme(this);
        setTheme(theme.dark ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        if (state != null) {
            tab = state.getInt("tab");
            pendingCsv = state.getString("csv");
        }
        db = new Db(this);
        try {
            db.getWritableDatabase();
        } catch (RuntimeException e) {
            TextView t = text("Your saved data could not be opened by this version. Nothing was changed.\n\n"
                    + "Do not uninstall the app. Reinstall a matching version.\n\n" + e.getMessage(), 18, theme.text);
            t.setPadding(dp(24), dp(64), dp(24), dp(24));
            t.setBackgroundColor(theme.background);
            setContentView(t);
            return;
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(theme.background);
        wallpaper = new ImageView(this);
        wallpaper.setScaleType(ImageView.ScaleType.CENTER_CROP);
        root.addView(wallpaper, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout page = column();
        heading = text("", 28, theme.text);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setPadding(dp(20), dp(16), dp(20), dp(10));
        page.addView(heading);
        tabBar = new LinearLayout(this);
        tabBar.setPadding(dp(4), dp(4), dp(4), dp(4));
        tabBar.setBackground(rounded(theme.surface, 24));
        LinearLayout.LayoutParams tabs = new LinearLayout.LayoutParams(-1, -2);
        tabs.setMargins(dp(16), 0, dp(16), dp(4));
        page.addView(tabBar, tabs);
        ScrollView scroll = new ScrollView(this);
        body = column();
        body.setPadding(dp(16), dp(8), dp(16), dp(24));
        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout scanBar = new LinearLayout(this);
        scanBar.setPadding(dp(12), dp(4), dp(12), dp(8));
        scanBar.addView(button("Scan received", theme.primary, v -> scan(SCAN_IN)), weight());
        scanBar.addView(button("Scan sent", theme.green, v -> scan(SCAN_OUT)), weight());
        page.addView(scanBar);
        navBar = new LinearLayout(this);
        navBar.setBackgroundColor(theme.surface);
        page.addView(navBar);
        root.addView(page);
        // Keeps content clear of the status and navigation bars.
        root.setOnApplyWindowInsetsListener((v, in) -> {
            page.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                    in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });
        setContentView(root);
        theme.styleSystemBars(getWindow());
        loadWallpaper();
        show();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putString("csv", pendingCsv);
    }

    // ---------- screens ----------

    private void show() {
        boolean packages = tab <= 3;
        heading.setText(packages ? "Package Tracker" : TABS[tab]);
        tabBar.removeAllViews();
        tabBar.setVisibility(packages ? View.VISIBLE : View.GONE);
        for (int i = 0; i <= 3; i++) {
            final int n = i;
            Button b = button(i == 3 ? "All" : TABS[i], i == tab ? theme.primary : Color.TRANSPARENT,
                    v -> { tab = n; search = ""; show(); });
            if (i != tab) b.setTextColor(theme.muted);
            tabBar.addView(b, weight());
        }
        navBar.removeAllViews();
        navItem("Packages", R.drawable.ic_box, 0, packages);
        navItem("Add", R.drawable.ic_add, 5, tab == 5);
        navItem("Stats", R.drawable.ic_stats, 4, tab == 4);
        navItem("Settings", R.drawable.ic_settings, 6, tab == 6);
        body.removeAllViews();
        if (packages) listScreen();
        else if (tab == 4) statsScreen();
        else if (tab == 5) addScreen();
        else settingsScreen();
    }

    private void navItem(String label, int icon, int target, boolean selected) {
        int color = selected ? theme.accent : theme.muted;
        TextView t = text(label, 12, color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(10), 0, dp(8));
        Drawable d = getDrawable(icon).mutate();
        d.setTint(color);
        d.setBounds(0, 0, dp(24), dp(24));
        t.setCompoundDrawables(null, d, null, null);
        t.setBackground(ripple(null));
        t.setOnClickListener(v -> { tab = target; search = ""; show(); });
        navBar.addView(t, weight());
    }

    private void listScreen() {
        EditText box = input("Search by barcode");
        box.setText(search);
        box.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) { search = e.toString().trim(); fill(); }
        });
        body.addView(box);
        if (tab == 2) {
            body.addView(button("Clear list", theme.surfaceHigh, v -> confirm(
                    "Clear the Sent list? The packages stay stored and can still be found by searching here.",
                    () -> { db.clearSentList(System.currentTimeMillis()); show(); })));
        }
        list = column();
        body.addView(list);
        fill();
    }

    private void fill() {
        list.removeAllViews();
        List<Pkg> rows;
        if (tab == 2) {
            // Searching looks through every sent package, including cleared ones.
            rows = search.isEmpty() ? db.list(Schema.SENT_LIST, "", "sent_at DESC", 5)
                                    : db.list(Schema.SENT_ALL, search, "sent_at DESC", 0);
        } else {
            String where = tab == 0 ? Schema.ACTIVE : tab == 1 ? Schema.PAID : Schema.UNSENT;
            rows = db.list(where, search, "received_at DESC", 0);
        }
        if (rows.isEmpty()) {
            TextView empty = text(search.isEmpty() ? "No packages here yet" : "No matching barcode", 16, theme.muted);
            empty.setGravity(Gravity.CENTER);
            Drawable d = getDrawable(R.drawable.ic_box).mutate();
            d.setTint(theme.muted);
            d.setBounds(0, 0, dp(56), dp(56));
            empty.setCompoundDrawables(null, d, null, null);
            empty.setCompoundDrawablePadding(dp(12));
            empty.setPadding(0, dp(48), 0, 0);
            list.addView(empty);
        }
        for (Pkg p : rows) list.addView(card(p));
    }

    private View card(Pkg p) {
        LinearLayout c = column();
        c.setBackground(ripple(rounded(theme.surface, 20)));
        c.setPadding(dp(18), dp(16), dp(18), dp(12));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView code = text(p.barcode, 18, theme.text);
        code.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        top.addView(code, weight());
        if (p.paid) top.addView(stamp());
        c.addView(top);
        c.addView(text("Received " + Csv.date(p.receivedAt)
                + (p.isSent() ? "\nSent " + Csv.date(p.sentAt) + (p.sentTo.isEmpty() ? "" : " to " + p.sentTo) : ""), 14, theme.muted));
        CheckBox paid = new CheckBox(this);
        paid.setText("Paid");
        paid.setTextColor(theme.text);
        paid.setChecked(p.paid);
        paid.setOnClickListener(v -> changePaid(p, paid.isChecked(), this::show));
        c.addView(paid);
        if (p.paid && !p.isSent()) c.addView(button("Mark as sent", theme.green, v -> askLocation(p)));
        c.setOnClickListener(v -> details(p));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        c.setLayoutParams(lp);
        return c;
    }

    private void details(Pkg p) {
        LinearLayout c = column();
        c.setPadding(dp(20), dp(8), dp(20), 0);
        c.addView(text("Received: " + Csv.date(p.receivedAt)
                + "\nSent: " + (p.isSent() ? Csv.date(p.sentAt) : "not yet")
                + (p.sentTo.isEmpty() ? "" : "\nSent to: " + p.sentTo), 16, theme.text));
        if (p.paid) c.addView(stamp(), new LinearLayout.LayoutParams(-2, -2));
        CheckBox paid = new CheckBox(this);
        paid.setText("Paid");
        paid.setChecked(p.paid);
        c.addView(paid);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(p.barcode).setView(c)
                .setPositiveButton("Close", null)
                .setNeutralButton("Delete", (x, w) -> confirm("Delete " + p.barcode + "?", () -> {
                    p.delete(System.currentTimeMillis());
                    db.save(p);
                    show();
                })).show();
        paid.setOnClickListener(v -> {
            d.dismiss();
            changePaid(p, paid.isChecked(), this::show);
        });
    }

    private void statsScreen() {
        Calendar m = Calendar.getInstance();
        m.set(m.get(Calendar.YEAR), m.get(Calendar.MONTH), 1, 0, 0, 0);
        m.set(Calendar.MILLISECOND, 0);
        LinearLayout row = statRow();
        stat(row, "Total", db.count("deleted=0"), theme.text);
        stat(row, "This month", db.count("deleted=0 AND received_at>=" + m.getTimeInMillis()), theme.text);
        row = statRow();
        stat(row, "Received", db.count("deleted=0 AND received_at>0"), theme.accent);
        stat(row, "Sent", db.count(Schema.SENT_ALL), theme.accent);
        row = statRow();
        stat(row, "Paid", db.count("deleted=0 AND paid=1"), theme.green);
        stat(row, "Not paid", db.count(Schema.ACTIVE), theme.warning);
    }

    private LinearLayout statRow() {
        LinearLayout row = new LinearLayout(this);
        body.addView(row);
        return row;
    }

    private void stat(LinearLayout row, String name, int value, int color) {
        LinearLayout tile = column();
        tile.setBackground(rounded(theme.surface, 20));
        tile.setPadding(dp(18), dp(16), dp(18), dp(16));
        TextView number = text(String.valueOf(value), 34, color);
        number.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tile.addView(number);
        tile.addView(text(name, 14, theme.muted));
        LinearLayout.LayoutParams lp = weight();
        lp.setMargins(dp(6), dp(6), dp(6), dp(6));
        row.addView(tile, lp);
    }

    private void addScreen() {
        EditText box = input("Type a barcode");
        body.addView(box);
        body.addView(button("Add as received", theme.primary, v -> { receive(box.getText().toString()); box.setText(""); }));
        body.addView(button("Mark as sent", theme.green, v -> { send(box.getText().toString()); box.setText(""); }));
        body.addView(text("Or use the Scan buttons below.", 14, theme.muted));
    }

    private void settingsScreen() {
        body.addView(text("Appearance", 20, theme.text));
        Switch mode = new Switch(this);
        mode.setText("Dark mode");
        mode.setTextSize(16);
        mode.setTextColor(theme.text);
        mode.setPadding(dp(4), dp(12), dp(4), dp(12));
        mode.setChecked(theme.dark);
        mode.setOnCheckedChangeListener((v, on) -> {
            Theme.save(this, on);
            recreate();
        });
        body.addView(mode);
        body.addView(text("Wallpaper", 20, theme.text));
        body.addView(button("Default background", theme.surfaceHigh, v -> {
            new File(getFilesDir(), "wallpaper").delete();
            loadWallpaper();
        }));
        body.addView(button("Choose picture", theme.surfaceHigh, v -> open(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICK_WALLPAPER)));
        body.addView(text("Backup (CSV)", 20, theme.text));
        long now = System.currentTimeMillis();
        body.addView(button("Past week", theme.surfaceHigh, v -> export(Csv.since(now, 7, 0))));
        body.addView(button("Past month", theme.surfaceHigh, v -> export(Csv.since(now, 0, 1))));
        body.addView(button("Past 3 months", theme.surfaceHigh, v -> export(Csv.since(now, 0, 3))));
        body.addView(button("From a chosen date", theme.surfaceHigh, v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(this, (picker, y, m, d) -> {
                Calendar from = Calendar.getInstance();
                from.clear();
                from.set(y, m, d);
                export(from.getTimeInMillis());
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        }));
        body.addView(button("Everything", theme.surfaceHigh, v -> export(0)));
    }

    // ---------- actions ----------

    private void receive(String raw) {
        String code = Pkg.clean(raw);
        if (code.isEmpty()) { toast("No barcode entered."); return; }
        long now = System.currentTimeMillis();
        Pkg p = db.find(code);
        if (p == null) p = Pkg.received(UUID.randomUUID().toString(), code, now);
        else if (p.deleted) p.revive(now);
        else { toast(code + " is already listed (received " + Csv.date(p.receivedAt) + ")."); return; }
        db.save(p);
        toast("Received " + code);
        show();
    }

    private void send(String raw) {
        String code = Pkg.clean(raw);
        if (code.isEmpty()) { toast("No barcode entered."); return; }
        Pkg p = db.find(code);
        if (p == null || p.deleted) message(code + " is not in the list. Receive it first.");
        else if (p.isSent()) message(code + " was already sent on " + Csv.date(p.sentAt) + ".");
        else if (!p.send(System.currentTimeMillis(), "")) message(code + " is not paid, so it cannot be sent.");
        else {
            db.save(p);
            toast("Sent " + code);
            show();
        }
    }

    private void changePaid(Pkg p, boolean value, Runnable after) {
        Runnable apply = () -> {
            p.setPaid(value, System.currentTimeMillis());
            db.save(p);
            after.run();
        };
        if (value || !p.isSent()) { apply.run(); return; }
        new AlertDialog.Builder(this).setMessage("Unticking Paid will also cancel the send. Continue?")
                .setPositiveButton("Yes", (d, w) -> apply.run())
                .setNegativeButton("No", null)
                .setOnDismissListener(d -> after.run())
                .show();
    }

    private void askLocation(Pkg p) {
        EditText box = new EditText(this);
        box.setHint("Location (optional)");
        box.setSingleLine(true);
        new AlertDialog.Builder(this).setTitle("Mark as sent").setView(box)
                .setPositiveButton("Sent", (d, w) -> {
                    if (p.send(System.currentTimeMillis(), box.getText().toString())) db.save(p);
                    show();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void scan(int request) { startActivityForResult(new Intent(this, ScanActivity.class), request); }

    private void open(Intent i, int request) {
        try {
            startActivityForResult(i, request);
        } catch (RuntimeException e) {
            toast("No app on this phone can do that.");
        }
    }

    private void export(long from) {
        String csv = Csv.build(db.list("deleted=0", "", "received_at", 0), from);
        String name = "packages-" + Csv.date(System.currentTimeMillis()).replaceAll("[^0-9]", "") + ".csv";
        new AlertDialog.Builder(this).setTitle("Backup ready")
                .setPositiveButton("Send", (d, w) -> {
                    try (OutputStream out = new FileOutputStream(new File(getCacheDir(), name))) {
                        out.write(csv.getBytes(StandardCharsets.UTF_8));
                    } catch (Exception e) { toast("Could not write the backup."); return; }
                    Uri uri = Uri.parse("content://" + CsvProvider.AUTHORITY + "/" + name);
                    Intent i = new Intent(Intent.ACTION_SEND).setType("text/csv")
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.setClipData(ClipData.newRawUri(name, uri));
                    startActivity(Intent.createChooser(i, "Send backup"));
                })
                .setNegativeButton("Save to phone", (d, w) -> {
                    pendingCsv = csv;
                    open(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("text/csv").putExtra(Intent.EXTRA_TITLE, name), SAVE_CSV);
                }).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || tabBar == null) return;
        if (request == SCAN_IN) receive(data.getStringExtra(ScanActivity.CODE));
        else if (request == SCAN_OUT) send(data.getStringExtra(ScanActivity.CODE));
        else if (request == SAVE_CSV && pendingCsv != null) {
            try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                out.write(pendingCsv.getBytes(StandardCharsets.UTF_8));
                toast("Backup saved.");
            } catch (Exception e) { toast("Could not save the backup."); }
            pendingCsv = null;
        } else if (request == PICK_WALLPAPER) {
            File tmp = new File(getFilesDir(), "wallpaper.tmp");
            try (InputStream in = getContentResolver().openInputStream(data.getData());
                 OutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[8192];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            } catch (Exception e) { toast("Could not read that picture."); return; }
            tmp.renameTo(new File(getFilesDir(), "wallpaper"));
            loadWallpaper();
        }
    }

    private void loadWallpaper() {
        String path = new File(getFilesDir(), "wallpaper").getPath();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 2048) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap b = new File(path).exists() ? BitmapFactory.decodeFile(path, o) : null;
        wallpaper.setImageBitmap(b);
        // A wash of the background colour keeps text readable over any picture.
        wallpaper.setColorFilter(b == null ? 0 : (theme.background & 0x00FFFFFF) | 0x99000000, PorterDuff.Mode.SRC_ATOP);
    }

    // ---------- small view helpers ----------

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        return lp;
    }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    /** Adds a touch ripple over a background. */
    private RippleDrawable ripple(Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(0x336EA0FF), content,
                content == null ? new ColorDrawable(Color.WHITE) : null);
    }

    private Button button(String label, int color, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(color == theme.surfaceHigh ? theme.text : Color.WHITE);
        b.setBackground(ripple(rounded(color, 24)));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(48));
        b.setMinimumHeight(dp(48));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setOnClickListener(click);
        ViewGroup.MarginLayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        b.setLayoutParams(lp);
        return b;
    }

    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setTextColor(theme.text);
        e.setHintTextColor(theme.muted);
        e.setBackground(rounded(theme.surface, 16));
        e.setPadding(dp(18), dp(14), dp(18), dp(14));
        return e;
    }

    private TextView stamp() {
        TextView t = text("PAID", 26, theme.green);
        t.setTypeface(null, Typeface.BOLD);
        GradientDrawable g = new GradientDrawable();
        g.setStroke(dp(4), theme.green);
        g.setCornerRadius(dp(8));
        t.setBackground(g);
        t.setPadding(dp(12), dp(2), dp(12), dp(2));
        t.setRotation(-8);
        return t;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void message(String s) {
        new AlertDialog.Builder(this).setMessage(s).setPositiveButton("OK", null).show();
    }

    private void confirm(String s, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(s)
                .setPositiveButton("Yes", (d, w) -> yes.run())
                .setNegativeButton("No", null).show();
    }
}
