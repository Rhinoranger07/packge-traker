package com.packagetracker.app;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class Csv {
    /** Start of the day, the given number of days and months before now. */
    public static long since(long now, int days, int months) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.add(Calendar.DAY_OF_MONTH, -days);
        c.add(Calendar.MONTH, -months);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static String date(long millis) {
        return millis <= 0 ? "" : new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(millis));
    }

    static String cell(String s) {
        // Stop spreadsheets running a barcode or location as a formula.
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    /** Includes a package if it was received or sent on or after 'from'. */
    public static String build(List<Pkg> all, long from) {
        StringBuilder b = new StringBuilder("barcode,date received,date sent,sent to,paid\r\n");
        for (Pkg p : all) {
            if (p.deleted || (p.receivedAt < from && p.sentAt < from)) continue;
            b.append(cell(p.barcode)).append(',')
             .append(date(p.receivedAt)).append(',')
             .append(date(p.sentAt)).append(',')
             .append(cell(p.sentTo)).append(',')
             .append(p.paid ? "yes" : "no").append("\r\n");
        }
        return b.toString();
    }

    private Csv() {}
}
