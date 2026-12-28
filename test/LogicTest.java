import com.packagetracker.app.*;
import java.util.Arrays;

public class LogicTest {
    static int n;
    static void check(boolean ok, String what) {
        n++;
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        Pkg p = Pkg.received("1", "ABC", 1000);
        check(!p.send(2000, "x") && !p.isSent(), "unpaid cannot be sent");
        p.setPaid(true, 2000);
        check(p.send(3000, "  Durban "), "paid can be sent");
        check(p.sentTo.equals("Durban") && p.sentAt == 3000, "send details");
        check(!p.send(4000, "y") && p.sentAt == 3000, "cannot send twice");
        p.hidden = true;
        p.setPaid(false, 5000);
        check(!p.isSent() && p.sentTo.isEmpty() && !p.hidden && p.updatedAt == 5000, "untick cancels send");
        p.setPaid(true, 6000);
        p.delete(7000);
        check(!p.send(8000, ""), "deleted cannot be sent");
        p.revive(9000);
        check(!p.deleted && !p.paid && p.id.equals("1") && p.receivedAt == 9000, "revive");
        check(Pkg.clean(" 12\n34\u001d ").equals("1234"), "clean barcode");

        long now = 1_800_000_000_000L;
        long week = Csv.since(now, 7, 0);
        check(week <= now - 7L * 86400000 && week > now - 9L * 86400000, "week start");
        Pkg old = Pkg.received("2", "OLD", week - 1);
        Pkg fresh = Pkg.received("3", "=1+1", now);
        Pkg oldSentNow = Pkg.received("4", "a\"b", week - 1);
        oldSentNow.setPaid(true, now);
        oldSentNow.send(now, "Cape Town, CBD");
        String csv = Csv.build(Arrays.asList(old, fresh, oldSentNow), week);
        check(csv.startsWith("barcode,date received,date sent,sent to,paid\r\n"), "header");
        check(!csv.contains("OLD"), "old left out");
        check(csv.contains("\"'=1+1\""), "formula guarded");
        check(csv.contains("\"a\"\"b\"") && csv.contains("\"Cape Town, CBD\",yes"), "quoting");
        check(Csv.build(Arrays.asList(old), 0).contains("OLD"), "everything");

        // Every pixel inside the box must land in the right place after rotation.
        int w = 100, h = 60;
        for (int rot : new int[] {0, 90, 180, 270}) {
            int vw = rot % 180 == 0 ? w : h, vh = rot % 180 == 0 ? h : w;
            byte[] frame = new byte[w * h];
            // Mark the pixel that appears just inside the top-left corner of the on-screen box.
            int sx = Math.round(ScanArea.LEFT * vw), sy = Math.round(ScanArea.TOP * vh);
            int fx = rot == 0 ? sx : rot == 90 ? sy : rot == 180 ? w - 1 - sx : w - 1 - sy;
            int fy = rot == 0 ? sy : rot == 90 ? h - 1 - sx : rot == 180 ? h - 1 - sy : sx;
            frame[fy * w + fx] = 7;
            byte[] out = ScanArea.upright(frame, w, ScanArea.crop(w, h, rot), rot);
            check(out[0] == 7, "box mapping at rotation " + rot);
        }
        System.out.println("All " + n + " checks passed.");
    }
}
