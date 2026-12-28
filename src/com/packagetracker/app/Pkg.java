package com.packagetracker.app;

/** One package and the rules that apply to it. No Android imports, so it can be tested with plain javac. */
public final class Pkg {
    public String id;
    public String barcode;
    public long receivedAt;
    public long sentAt;          // 0 = not sent
    public String sentTo = "";
    public boolean paid;
    public boolean hidden;       // removed from the Sent list by "Clear list"
    public long updatedAt;
    public boolean deleted;      // soft delete, kept for later syncing

    public static Pkg received(String id, String barcode, long now) {
        Pkg p = new Pkg();
        p.id = id;
        p.barcode = barcode;
        p.receivedAt = now;
        p.updatedAt = now;
        return p;
    }

    public static String clean(String raw) {
        return raw == null ? "" : raw.replaceAll("[\\p{Cntrl}]", "").trim();
    }

    public boolean isSent() { return sentAt > 0; }

    /** The only way to send. Returns false if unpaid, deleted or already sent. */
    public boolean send(long now, String location) {
        if (deleted || !paid || isSent()) return false;
        sentAt = now;
        sentTo = clean(location);
        hidden = false;
        updatedAt = now;
        return true;
    }

    /** Unticking Paid also cancels the send. */
    public void setPaid(boolean value, long now) {
        paid = value;
        if (!value) {
            sentAt = 0;
            sentTo = "";
            hidden = false;
        }
        updatedAt = now;
    }

    public void delete(long now) {
        deleted = true;
        updatedAt = now;
    }

    /** Receiving a barcode that was deleted earlier starts it again, keeping the same id. */
    public void revive(long now) {
        deleted = false;
        paid = false;
        hidden = false;
        sentAt = 0;
        sentTo = "";
        receivedAt = now;
        updatedAt = now;
    }
}
