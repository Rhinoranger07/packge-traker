package com.packagetracker.app;

import android.content.Context;
import android.view.View;
import android.view.Window;

/** Dark (default) and light colours. */
final class Theme {
    final boolean dark;
    final int background, surface, surfaceHigh, text, muted, accent, warning;
    final int primary = 0xFF2F6FED, green = 0xFF148A47;

    Theme(Context c) {
        dark = c.getSharedPreferences("look", Context.MODE_PRIVATE).getBoolean("dark", true);
        background  = dark ? 0xFF081226 : 0xFFF4F6FB;
        surface     = dark ? 0xF2121F3D : 0xF7FFFFFF;
        surfaceHigh = dark ? 0xFF1D3058 : 0xFFE1E8F8;
        text        = dark ? 0xFFF1F4FC : 0xFF101828;
        muted       = dark ? 0xFF9DB0D6 : 0xFF52607A;
        accent      = dark ? 0xFF7FAAFF : 0xFF1D55C4;
        warning     = dark ? 0xFFFFB95C : 0xFF9A5B00;
    }

    static void save(Context c, boolean dark) {
        c.getSharedPreferences("look", Context.MODE_PRIVATE).edit().putBoolean("dark", dark).apply();
    }

    @SuppressWarnings("deprecation")
    void styleSystemBars(Window w) {
        w.setStatusBarColor(background);
        // Light navigation bar icons need Android 8; older versions keep a dark bar.
        boolean lightNav = !dark && android.os.Build.VERSION.SDK_INT >= 26;
        w.setNavigationBarColor(dark || lightNav ? surface | 0xFF000000 : 0xFF000000);
        int flags = dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if (lightNav) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(flags);
    }
}
