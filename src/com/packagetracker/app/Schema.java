package com.packagetracker.app;

/** Database layout and queries. */
public final class Schema {
    public static final int VERSION = 4;

    public static final String CREATE =
        "CREATE TABLE packages ("
        + "id TEXT PRIMARY KEY NOT NULL,"
        + "barcode TEXT NOT NULL UNIQUE,"
        + "received_at INTEGER NOT NULL,"
        + "sent_at INTEGER NOT NULL DEFAULT 0,"
        + "sent_to TEXT NOT NULL DEFAULT '',"
        + "paid INTEGER NOT NULL DEFAULT 0,"
        + "hidden INTEGER NOT NULL DEFAULT 0,"
        + "updated_at INTEGER NOT NULL,"
        + "deleted INTEGER NOT NULL DEFAULT 0,"
        + "CHECK (sent_at = 0 OR paid = 1))";

    public static final String ACTIVE = "deleted=0 AND paid=0";
    public static final String PAID = "deleted=0 AND paid=1 AND sent_at=0";
    public static final String SENT_LIST = "deleted=0 AND sent_at>0 AND hidden=0";
    public static final String SENT_ALL = "deleted=0 AND sent_at>0";
    public static final String UNSENT = "deleted=0 AND sent_at=0";

    private Schema() {}
}
