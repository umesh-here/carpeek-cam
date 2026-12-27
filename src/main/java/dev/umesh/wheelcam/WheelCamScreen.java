package dev.umesh.wheelcam;

import static dev.umesh.wheelcam.WheelCamService.TAG;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;

import androidx.annotation.NonNull;
import androidx.car.app.AppManager;
import androidx.car.app.CarContext;
import androidx.car.app.CarToast;
import androidx.car.app.Screen;
import androidx.car.app.SurfaceCallback;
import androidx.car.app.SurfaceContainer;
import androidx.car.app.model.Action;
import androidx.car.app.model.MessageTemplate;
import androidx.car.app.model.Template;
import androidx.car.app.navigation.model.MapWithContentTemplate;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

/** Car side: mirrors whatever the phone screen is showing onto the navigation template's surface. */
final class WheelCamScreen extends Screen implements SurfaceCallback, DefaultLifecycleObserver {

    private final FrameHub hub = FrameHub.INSTANCE;
    private final Runnable redraw = this::draw;
    private final Object lock = new Object();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private Surface surface;
    private boolean surfaceRefused;
    private boolean wasLive;

    WheelCamScreen(@NonNull CarContext carContext) {
        super(carContext);
        textPaint.setColor(Color.WHITE);
        textPaint.setShadowLayer(4f, 0f, 0f, Color.BLACK);
        dotPaint.setColor(Color.RED);
        getLifecycle().addObserver(this);
        carContext.getCarService(AppManager.class).setSurfaceCallback(this);
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        // the template insists on a content panel and rejects an empty message; a single space draws the smallest chip
        boolean buttons = Settings.load(getCarContext()).carButtons;
        Log.i(TAG, "building car template carButtons=" + buttons);
        MessageTemplate.Builder panel = new MessageTemplate.Builder(buttons ? "Camera" : " ");
        if (buttons) {
            panel.addAction(new Action.Builder().setTitle("Torch").setOnClickListener(() -> control(true)).build());
            panel.addAction(new Action.Builder().setTitle("Wide").setOnClickListener(() -> control(false)).build());
        }
        return new MapWithContentTemplate.Builder().setContentTemplate(panel.build()).build();
    }

    @Override
    public void onSurfaceAvailable(@NonNull SurfaceContainer container) {
        Log.i(TAG, "car surface available " + container.getWidth() + "x" + container.getHeight()
                + " dpi=" + container.getDpi());
        synchronized (lock) {
            surface = container.getSurface();
        }
        hub.addListener(redraw);
        draw();
    }

    @Override
    public void onSurfaceDestroyed(@NonNull SurfaceContainer container) {
        Log.i(TAG, "car surface destroyed");
        hub.removeListener(redraw);
        synchronized (lock) {
            surface = null;
        }
    }

    @Override
    public void onDestroy(@NonNull LifecycleOwner owner) {
        Log.i(TAG, "car screen destroyed");
        hub.removeListener(redraw);
    }

    private void control(boolean torch) {
        FrameHub.Controls controls = hub.controls();
        if (controls == null) {
            Log.i(TAG, "car button ignored, phone screen is closed torch=" + torch);
            CarToast.makeText(getCarContext(), FrameHub.OFF_MESSAGE, CarToast.LENGTH_SHORT).show();
            return;
        }
        Log.i(TAG, "car button pressed torch=" + torch);
        if (torch) {
            controls.toggleTorch();
        } else {
            controls.toggleWide();
        }
    }

    private void draw() {
        FrameHub.View view = hub.view();
        synchronized (lock) {
            boolean live = view.frame != null;
            if (live && !wasLive) {
                // settings are re-read each time a feed starts, so rebuild the panel to match
                main.post(this::invalidate);
            }
            wasLive = live;
            if (surface == null || !surface.isValid()) {
                return;
            }
            Canvas canvas;
            try {
                canvas = surface.lockCanvas(null);
            } catch (IllegalArgumentException | IllegalStateException e) {
                if (!surfaceRefused) {
                    surfaceRefused = true;
                    Log.w(TAG, "car surface refused lockCanvas, skipping frames until it recovers", e);
                }
                return;
            }
            if (surfaceRefused) {
                surfaceRefused = false;
                Log.i(TAG, "car surface drawable again");
            }
            try {
                canvas.drawColor(Color.BLACK);
                Rect whole = new Rect(0, 0, canvas.getWidth(), canvas.getHeight());
                if (view.frame == null || view.hiddenOnCar) {
                    textPaint.setTextSize(26f);
                    textPaint.setTextAlign(Paint.Align.CENTER);
                    // centred on the whole surface but below the panel, which covers the top-left
                    canvas.drawText(view.message, whole.exactCenterX(), whole.height() * 0.65f, textPaint);
                    return;
                }
                // the host's stable area is only the half beside the panel; use the whole surface and let the panel overlap a corner
                FrameHub.drawFrame(canvas, whole, view.frame, view.carRotation, view.fill, bitmapPaint);
                canvas.drawCircle(whole.left + 22f, whole.bottom - 24f, 7f, dotPaint);
                textPaint.setTextSize(20f);
                textPaint.setTextAlign(Paint.Align.LEFT);
                canvas.drawText("LIVE  " + view.overlay, whole.left + 38f, whole.bottom - 17f, textPaint);
            } finally {
                surface.unlockCanvasAndPost(canvas);
            }
        }
    }
}
