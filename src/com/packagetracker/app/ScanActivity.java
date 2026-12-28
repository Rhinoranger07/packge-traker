package com.packagetracker.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("deprecation")
public final class ScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {
    static final String CODE = "code";

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final MultiFormatReader reader = new MultiFormatReader();
    private Camera camera;
    private SurfaceView surface;
    private View overlay;
    private Button torch;
    private FrameLayout root;
    private boolean surfaceReady, torchOn, done;
    private int rotation;
    private String last = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, Arrays.asList(
                BarcodeFormat.CODE_128, BarcodeFormat.CODE_39, BarcodeFormat.CODE_93, BarcodeFormat.CODABAR,
                BarcodeFormat.ITF, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8, BarcodeFormat.UPC_A,
                BarcodeFormat.UPC_E, BarcodeFormat.QR_CODE, BarcodeFormat.DATA_MATRIX, BarcodeFormat.PDF_417));
        reader.setHints(hints);

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        surface = new SurfaceView(this);
        overlay = new Overlay(this);
        torch = new Button(this);
        torch.setText("Torch on");
        torch.setAllCaps(false);
        torch.setTextColor(Color.WHITE);
        android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
        pill.setColor(0xCC2F6FED);
        pill.setCornerRadius(28 * getResources().getDisplayMetrics().density);
        torch.setBackground(pill);
        int side = (int) (28 * getResources().getDisplayMetrics().density);
        torch.setPadding(side, 0, side, 0);
        torch.setOnClickListener(v -> toggleTorch());
        root.addView(surface, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        root.addView(overlay, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        FrameLayout.LayoutParams t = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        t.bottomMargin = (int) (64 * getResources().getDisplayMetrics().density);
        root.addView(torch, t);
        setContentView(root);
        surface.getHolder().addCallback(this);

        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] { Manifest.permission.CAMERA }, 1);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) start();
        else fail("Camera permission is needed to scan. You can type the barcode instead.");
    }

    @Override protected void onResume() { super.onResume(); start(); }
    @Override protected void onPause() { stop(); super.onPause(); }
    @Override protected void onDestroy() { worker.shutdown(); super.onDestroy(); }

    @Override public void surfaceCreated(SurfaceHolder h) { surfaceReady = true; start(); }
    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int height) {}
    @Override public void surfaceDestroyed(SurfaceHolder h) { surfaceReady = false; stop(); }

    private void start() {
        if (camera != null || !surfaceReady
                || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        try {
            int id = 0;
            Camera.CameraInfo info = new Camera.CameraInfo();
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
                Camera.getCameraInfo(i, info);
                if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { id = i; break; }
            }
            Camera.getCameraInfo(id, info);
            camera = Camera.open(id);
            // The activity is locked to portrait, so the sensor angle is the rotation needed.
            rotation = info.orientation;
            camera.setDisplayOrientation(rotation);

            Camera.Parameters p = camera.getParameters();
            Camera.Size best = p.getPreviewSize();
            long target = 1280L * 720;
            for (Camera.Size s : p.getSupportedPreviewSizes()) {
                if (Math.abs((long) s.width * s.height - target) < Math.abs((long) best.width * best.height - target)) best = s;
            }
            p.setPreviewSize(best.width, best.height);
            List<String> focus = p.getSupportedFocusModes();
            if (focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            camera.setParameters(p);
            List<String> flash = p.getSupportedFlashModes();
            torch.setVisibility(flash != null && flash.contains(Camera.Parameters.FLASH_MODE_TORCH) ? View.VISIBLE : View.GONE);
            fit(rotation % 180 == 0 ? best.width : best.height, rotation % 180 == 0 ? best.height : best.width);
            camera.setPreviewDisplay(surface.getHolder());
            camera.startPreview();
            camera.setOneShotPreviewCallback(this);
        } catch (Exception e) {
            stop();
            fail("Could not open the camera.");
        }
    }

    /** Sizes preview and overlay to the camera's shape, so the box on screen matches the pixels read. */
    private void fit(int w, int h) {
        root.post(() -> {
            float scale = Math.min(root.getWidth() / (float) w, root.getHeight() / (float) h);
            for (View v : new View[] { surface, overlay }) {
                v.setLayoutParams(new FrameLayout.LayoutParams((int) (w * scale), (int) (h * scale), Gravity.CENTER));
            }
        });
    }

    private void stop() {
        if (camera == null) return;
        camera.setOneShotPreviewCallback(null);
        camera.stopPreview();
        camera.release();
        camera = null;
        torchOn = false;
        torch.setText("Torch on");
    }

    private void toggleTorch() {
        if (camera == null) return;
        Camera.Parameters p = camera.getParameters();
        torchOn = !torchOn;
        p.setFlashMode(torchOn ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF);
        camera.setParameters(p);
        torch.setText(torchOn ? "Torch off" : "Torch on");
    }

    @Override public void onPreviewFrame(byte[] data, Camera cam) {
        if (done || worker.isShutdown()) return;
        Camera.Size s = cam.getParameters().getPreviewSize();
        int width = s.width, height = s.height, angle = rotation;
        worker.execute(() -> {
            int[] c = ScanArea.crop(width, height, angle);
            byte[] box = ScanArea.upright(data, width, c, angle);
            int w = angle % 180 == 0 ? c[2] : c[3];
            int h = angle % 180 == 0 ? c[3] : c[2];
            String found = null;
            try {
                Result r = reader.decodeWithState(new BinaryBitmap(new HybridBinarizer(
                        new PlanarYUVLuminanceSource(box, w, h, 0, 0, w, h, false))));
                found = Pkg.clean(r.getText());
            } catch (ReaderException ignored) {
            } finally {
                reader.reset();
            }
            String text = found;
            runOnUiThread(() -> result(text));
        });
    }

    private void result(String text) {
        if (camera == null || done) return;
        // Two matching reads in a row guard against misreads.
        if (text != null && !text.isEmpty()) {
            if (text.equals(last)) {
                done = true;
                setResult(RESULT_OK, new Intent().putExtra(CODE, text));
                finish();
                return;
            }
            last = text;
        }
        camera.setOneShotPreviewCallback(this);
    }

    private void fail(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        finish();
    }

    private static final class Overlay extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Overlay(Context c) { super(c); }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
            float l = w * ScanArea.LEFT, t = h * ScanArea.TOP, r = w * ScanArea.RIGHT, b = h * ScanArea.BOTTOM;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xAA000000);
            canvas.drawRect(0, 0, w, t, paint);
            canvas.drawRect(0, b, w, h, paint);
            canvas.drawRect(0, t, l, b, paint);
            canvas.drawRect(r, t, w, b, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(3 * d);
            paint.setColor(Color.WHITE);
            canvas.drawRoundRect(l, t, r, b, 16 * d, 16 * d, paint);
            paint.setStrokeWidth(2 * d);
            paint.setColor(Color.RED);
            canvas.drawLine(l + 8 * d, (t + b) / 2, r - 8 * d, (t + b) / 2, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            paint.setTextSize(16 * d);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText("Line up the barcode inside the box", w / 2, t - 20 * d, paint);
        }
    }
}
