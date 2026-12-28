package com.packagetracker.app;

/** Maps the on-screen aiming box to camera frame pixels and turns the crop upright. */
public final class ScanArea {
    public static final float LEFT = 0.08f, TOP = 0.35f, RIGHT = 0.92f, BOTTOM = 0.65f;

    /** Returns {left, top, width, height} in frame pixels. rotation is 0, 90, 180 or 270. */
    public static int[] crop(int frameW, int frameH, int rotation) {
        float l, t, r, b;
        switch (rotation) {
            case 90:  l = TOP;        t = 1 - RIGHT;  r = BOTTOM;     b = 1 - LEFT;  break;
            case 180: l = 1 - RIGHT;  t = 1 - BOTTOM; r = 1 - LEFT;   b = 1 - TOP;   break;
            case 270: l = 1 - BOTTOM; t = LEFT;       r = 1 - TOP;    b = RIGHT;     break;
            default:  l = LEFT;       t = TOP;        r = RIGHT;      b = BOTTOM;    break;
        }
        int x = Math.round(l * frameW), y = Math.round(t * frameH);
        return new int[] { x, y, Math.round(r * frameW) - x, Math.round(b * frameH) - y };
    }

    /** Copies the box out of the brightness plane and rotates it clockwise by 'rotation'. */
    public static byte[] upright(byte[] frame, int frameW, int[] c, int rotation) {
        int x = c[0], y = c[1], w = c[2], h = c[3];
        int outW = rotation % 180 == 0 ? w : h;
        byte[] out = new byte[w * h];
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int ox, oy;
                if (rotation == 90)       { ox = h - 1 - j; oy = i; }
                else if (rotation == 180) { ox = w - 1 - i; oy = h - 1 - j; }
                else if (rotation == 270) { ox = j;         oy = w - 1 - i; }
                else                      { ox = i;         oy = j; }
                out[oy * outW + ox] = frame[(y + j) * frameW + x + i];
            }
        }
        return out;
    }

    private ScanArea() {}
}
