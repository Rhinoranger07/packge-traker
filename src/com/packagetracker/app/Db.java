package com.packagetracker.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

/** All storage goes through here, so online syncing can be added in one place. */
public final class Db extends SQLiteOpenHelper {
    public Db(Context c) { super(c, "packages.db", null, Schema.VERSION); }

    @Override public void onCreate(SQLiteDatabase db) { db.execSQL(Schema.CREATE); }

    @Override public void onUpgrade(SQLiteDatabase db, int from, int to) {
        // Never guess at an older layout and never drop a table. Failing here rolls back and keeps the data.
        // To support an older version, add its ALTER TABLE steps here.
        throw new SQLiteException("No upgrade steps from database version " + from);
    }

    public List<Pkg> list(String where, String search, String order, int limit) {
        String sql = "SELECT id,barcode,received_at,sent_at,sent_to,paid,hidden,updated_at,deleted FROM packages WHERE " + where;
        String[] args = null;
        if (!search.isEmpty()) {
            sql += " AND instr(lower(barcode), lower(?)) > 0";
            args = new String[] { search };
        }
        sql += " ORDER BY " + order + (limit > 0 ? " LIMIT " + limit : "");
        List<Pkg> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(sql, args)) {
            while (c.moveToNext()) out.add(read(c));
        }
        return out;
    }

    /** Includes deleted rows. */
    public Pkg find(String barcode) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,barcode,received_at,sent_at,sent_to,paid,hidden,updated_at,deleted FROM packages WHERE barcode=?",
                new String[] { barcode })) {
            return c.moveToFirst() ? read(c) : null;
        }
    }

    private static Pkg read(Cursor c) {
        Pkg p = new Pkg();
        p.id = c.getString(0);
        p.barcode = c.getString(1);
        p.receivedAt = c.getLong(2);
        p.sentAt = c.getLong(3);
        p.sentTo = c.getString(4);
        p.paid = c.getInt(5) != 0;
        p.hidden = c.getInt(6) != 0;
        p.updatedAt = c.getLong(7);
        p.deleted = c.getInt(8) != 0;
        return p;
    }

    public void save(Pkg p) {
        ContentValues v = new ContentValues();
        v.put("id", p.id);
        v.put("barcode", p.barcode);
        v.put("received_at", p.receivedAt);
        v.put("sent_at", p.sentAt);
        v.put("sent_to", p.sentTo);
        v.put("paid", p.paid ? 1 : 0);
        v.put("hidden", p.hidden ? 1 : 0);
        v.put("updated_at", p.updatedAt);
        v.put("deleted", p.deleted ? 1 : 0);
        getWritableDatabase().insertWithOnConflict("packages", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void clearSentList(long now) {
        ContentValues v = new ContentValues();
        v.put("hidden", 1);
        v.put("updated_at", now);
        getWritableDatabase().update("packages", v, Schema.SENT_LIST, null);
    }

    public int count(String where, String... args) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM packages WHERE " + where, args)) {
            c.moveToFirst();
            return c.getInt(0);
        }
    }
}
