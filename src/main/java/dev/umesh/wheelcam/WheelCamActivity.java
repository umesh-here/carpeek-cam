package dev.umesh.wheelcam;

import static dev.umesh.wheelcam.WheelCamService.TAG;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.OrientationEventListener;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.car.app.notification.CarAppExtender;
import androidx.car.app.notification.CarPendingIntent;
import androidx.core.app.NotificationCompat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Phone side: the camera runs only while this screen is visible, and the car screen mirrors it. */
public final class WheelCamActivity extends Activity implements CameraFeed.Listener, LocationListener {

    private static final int PERMISSION_REQUEST = 1;
    private static final int NOTIFICATION_ID = 1;
    private static final String CHANNEL_ID = "live";
    private static final long SPEED_STALE_MS = 5_000;
    private static final List<String> PERMISSIONS = List.of(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS);

    private final FrameHub hub = FrameHub.INSTANCE;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Object lock = new Object();

    private CameraFeed feed;
    private OrientationEventListener orientationListener;
    private TextView timerText;
    private Button torchButton;
    private Button wideButton;
    private boolean visible;
    private boolean running;
    private boolean firstFixLogged;
    private long stopAtMs;

    private volatile Settings settings;
    private volatile int deviceRotation;

    // guarded by lock
    private boolean showing;
    private boolean hiddenOnCar;
    private float speedKmh;
    private long speedAtMs = -SPEED_STALE_MS;
    private int framesThisSecond;
    private int measuredFps;
    private long secondStartedAtMs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        feed = new CameraFeed(this, this);
        orientationListener = new OrientationEventListener(this) {
            @Override
            public void onOrientationChanged(int degrees) {
                if (degrees == ORIENTATION_UNKNOWN) {
                    return;
                }
                int rounded = (degrees + 45) / 90 * 90 % 360;
                if (rounded != deviceRotation) {
                    Log.i(TAG, "phone turned, deviceRotation=" + rounded);
                    deviceRotation = rounded;
                }
            }
        };
        setContentView(buildUi());
        List<String> missing = new ArrayList<>();
        for (String permission : PERMISSIONS) {
            if (!granted(permission)) {
                missing.add(permission);
            }
        }
        if (!missing.isEmpty()) {
            Log.i(TAG, "requesting permissions " + missing);
            requestPermissions(missing.toArray(new String[0]), PERMISSION_REQUEST);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        visible = true;
        startFeed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (running) {
            Log.i(TAG, "phone screen has focus, frames flow to the car");
            synchronized (lock) {
                showing = true;
            }
        }
    }

    @Override
    protected void onPause() {
        blank("phone screen lost focus");
        super.onPause();
    }

    @Override
    protected void onStop() {
        visible = false;
        stopFeed("phone screen no longer visible");
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        feed.release();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        Log.i(TAG, "permission result " + Arrays.toString(permissions) + " -> " + Arrays.toString(results));
        if (visible) {
            startFeed();
        }
    }

    private void startFeed() {
        if (running) {
            Log.i(TAG, "feed already running, start skipped");
            return;
        }
        if (!granted(Manifest.permission.CAMERA)) {
            Log.w(TAG, "camera permission missing, feed not started");
            hub.publish(FrameHub.View.off("Allow the camera permission to start"));
            return;
        }
        Settings loaded = Settings.load(this);
        settings = loaded;
        running = true;
        synchronized (lock) {
            showing = true;
            hiddenOnCar = false;
            speedAtMs = -SPEED_STALE_MS;
            framesThisSecond = 0;
            measuredFps = 0;
        }
        stopAtMs = loaded.timerMinutes > 0 ? SystemClock.elapsedRealtime() + loaded.timerMinutes * 60_000L : 0;
        Log.i(TAG, "feed starting " + loaded);
        hub.publish(FrameHub.View.off("Starting camera"));
        hub.setControls(new FrameHub.Controls() {
            @Override
            public void toggleTorch() {
                feed.toggleTorch();
            }

            @Override
            public void toggleWide() {
                feed.toggleWide();
            }
        });
        feed.start(loaded.fps, loaded.maxPixels, loaded.wide);
        if (orientationListener.canDetectOrientation()) {
            orientationListener.enable();
        } else {
            Log.w(TAG, "no orientation sensor, automatic rotation unavailable");
        }
        startLocation();
        if (loaded.popup) {
            showLiveNotification();
        }
        tick();
    }

    private void stopFeed(String reason) {
        if (!running) {
            Log.i(TAG, "feed not running, stop skipped reason=" + reason);
            return;
        }
        running = false;
        Log.i(TAG, "feed stopping reason=" + reason);
        feed.stop();
        orientationListener.disable();
        getSystemService(LocationManager.class).removeUpdates(this);
        main.removeCallbacksAndMessages(null);
        getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
        hub.setControls(null);
        blank(reason);
    }

    /** Switches both screens to the off message at once; frames still in the decoder are dropped, not shown. */
    private void blank(String reason) {
        synchronized (lock) {
            if (!showing) {
                return;
            }
            showing = false;
            Log.i(TAG, "both screens blanked reason=" + reason);
            hub.publish(FrameHub.View.off(FrameHub.OFF_MESSAGE));
        }
    }

    private void tick() {
        if (stopAtMs == 0) {
            timerText.setText("No auto-stop");
            return;
        }
        long leftMs = stopAtMs - SystemClock.elapsedRealtime();
        if (leftMs <= 0) {
            Log.i(TAG, "auto-stop timer elapsed, closing the phone screen");
            finish();
            return;
        }
        timerText.setText("Stops in " + clock(leftMs));
        main.postDelayed(this::tick, 1_000);
    }

    private void startLocation() {
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            Log.w(TAG, "location permission missing, speed gate has no data");
            return;
        }
        try {
            getSystemService(LocationManager.class).requestLocationUpdates(
                    LocationManager.GPS_PROVIDER, 1_000L, 0f, this, Looper.getMainLooper());
            Log.i(TAG, "gps speed updates requested");
        } catch (SecurityException | IllegalArgumentException e) {
            Log.e(TAG, "gps speed updates refused", e);
        }
    }

    @Override
    public void onLocationChanged(Location location) {
        if (!firstFixLogged) {
            firstFixLogged = true;
            Log.i(TAG, "first gps fix received hasSpeed=" + location.hasSpeed());
        }
        if (!location.hasSpeed()) {
            return;
        }
        synchronized (lock) {
            speedKmh = location.getSpeed() * 3.6f;
            speedAtMs = SystemClock.elapsedRealtime();
        }
    }

    /** Runs on the camera thread for every decoded frame. */
    @Override
    public void onFrame(Bitmap frame, int sensorOrientation) {
        Settings current = settings;
        long now = SystemClock.elapsedRealtime();
        boolean hide;
        String details;
        synchronized (lock) {
            boolean fresh = now - speedAtMs < SPEED_STALE_MS;
            hide = SpeedGate.next(hiddenOnCar, fresh, speedKmh, current.pauseAboveKmh);
            if (hide != hiddenOnCar) {
                Log.i(TAG, (hide ? "car feed hidden" : "car feed shown again") + " speedKmh=" + Math.round(speedKmh)
                        + " limitKmh=" + current.pauseAboveKmh);
                hiddenOnCar = hide;
            }
            framesThisSecond++;
            if (now - secondStartedAtMs >= 1_000) {
                measuredFps = framesThisSecond;
                framesThisSecond = 0;
                secondStartedAtMs = now;
            }
            details = measuredFps + " fps  " + (fresh ? Math.round(speedKmh) + " km/h" : "speed unknown");
        }
        int carRotation = current.rotation == Settings.ROTATION_AUTO
                ? (sensorOrientation + deviceRotation) % 360
                : current.rotation;
        String overlay = stopAtMs == 0 ? "" : clock(stopAtMs - now);
        if (current.debug) {
            overlay = overlay + "  " + details;
        }
        FrameHub.View view = new FrameHub.View(frame, carRotation, sensorOrientation, current.fill, hide, overlay,
                "Hidden above " + current.pauseAboveKmh + " km/h");
        // published under the lock so a frame can never land after blank() has switched the screens off
        synchronized (lock) {
            if (showing) {
                hub.publish(view);
            }
        }
    }

    @Override
    public void onProblem(String message) {
        synchronized (lock) {
            if (showing) {
                hub.publish(FrameHub.View.off(message));
            }
        }
    }

    @Override
    public void onLens(boolean wide, boolean torch, String notice) {
        runOnUiThread(() -> {
            torchButton.setText(torch ? "Torch: on" : "Torch: off");
            wideButton.setText(wide ? "Lens: wide" : "Lens: normal");
            if (notice != null) {
                Toast.makeText(this, notice, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showLiveNotification() {
        if (!granted(Manifest.permission.POST_NOTIFICATIONS)) {
            Log.w(TAG, "notification permission missing, no car pop-up");
            return;
        }
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(
                new NotificationChannel(CHANNEL_ID, "Camera is live", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent openOnCar = CarPendingIntent.getCarApp(this, 0,
                new Intent(Intent.ACTION_VIEW).setComponent(new ComponentName(this, WheelCamService.class)),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent openOnPhone = PendingIntent.getActivity(this, 0, new Intent(this, WheelCamActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        notifications.notify(NOTIFICATION_ID, new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("CarPeek Cam is live")
                .setContentText("The camera is on while this screen is open")
                .setContentIntent(openOnPhone)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .extend(new CarAppExtender.Builder()
                        .setContentTitle("CarPeek Cam is live")
                        .setContentText("Tap to view the camera")
                        .setContentIntent(openOnCar)
                        .setImportance(NotificationManager.IMPORTANCE_HIGH)
                        .build())
                .build());
        Log.i(TAG, "live notification posted with car pop-up");
    }

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.addView(new Viewfinder(this), new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        timerText = new TextView(this);
        timerText.setTextColor(Color.WHITE);
        timerText.setTextSize(16f);
        timerText.setShadowLayer(4f, 0f, 0f, Color.BLACK);
        timerText.setPadding(dp(16), dp(16), dp(16), dp(16));
        root.addView(timerText, new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START));

        torchButton = button("Torch: off", view -> feed.toggleTorch());
        wideButton = button("Lens: normal", view -> feed.toggleWide());
        Button settingsButton = button("Settings", view -> startActivity(new Intent(this, SettingsActivity.class)));
        LinearLayout row = new LinearLayout(this);
        for (Button each : List.of(torchButton, wideButton, settingsButton)) {
            row.addView(each, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        }
        Button stopButton = button("STOP", view -> {
            Log.i(TAG, "stop pressed on the phone");
            finish();
        });
        stopButton.setTextSize(22f);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(dp(12), dp(12), dp(12), dp(24));
        bar.addView(row, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        bar.addView(stopButton, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(88)));
        root.addView(bar, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM));
        return root;
    }

    private Button button(String label, View.OnClickListener onClick) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(onClick);
        return button;
    }

    private boolean granted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String clock(long millis) {
        long seconds = Math.max(0, millis / 1_000);
        return String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60);
    }

    /** The passenger's view: always shows the camera as the phone sees it, even while the car screen hides it. */
    private static final class Viewfinder extends View implements Runnable {

        private final FrameHub hub = FrameHub.INSTANCE;
        private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect bounds = new Rect();

        Viewfinder(Context context) {
            super(context);
            textPaint.setColor(Color.WHITE);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(16f * getResources().getDisplayMetrics().scaledDensity);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            hub.addListener(this);
        }

        @Override
        protected void onDetachedFromWindow() {
            hub.removeListener(this);
            super.onDetachedFromWindow();
        }

        @Override
        public void run() {
            postInvalidateOnAnimation();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            FrameHub.View view = hub.view();
            bounds.set(0, 0, getWidth(), getHeight());
            if (view.frame == null) {
                canvas.drawText(view.message, bounds.exactCenterX(), bounds.exactCenterY(), textPaint);
                return;
            }
            FrameHub.drawFrame(canvas, bounds, view.frame, view.phoneRotation, false, bitmapPaint);
            if (view.hiddenOnCar) {
                canvas.drawText(view.message + " on the car screen", bounds.exactCenterX(),
                        textPaint.getTextSize() * 4, textPaint);
            }
        }
    }
}
