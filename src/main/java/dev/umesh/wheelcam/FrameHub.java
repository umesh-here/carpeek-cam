package dev.umesh.wheelcam;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** In-process meeting point: the phone screen publishes what it shows, the car screen draws the same thing. */
final class FrameHub {

    static final FrameHub INSTANCE = new FrameHub();
    static final String OFF_MESSAGE = "Open CarPeek Cam on the phone to start";

    /** What the car screen may ask the phone side to do; null while the phone screen is closed. */
    interface Controls {
        void toggleTorch();

        void toggleWide();
    }

    /** Immutable picture of the current state, swapped whole on every frame. */
    static final class View {
        final Bitmap frame;
        final int carRotation;
        final int phoneRotation;
        final boolean fill;
        final boolean hiddenOnCar;
        final String overlay;
        final String message;

        View(Bitmap frame, int carRotation, int phoneRotation, boolean fill, boolean hiddenOnCar,
                String overlay, String message) {
            this.frame = frame;
            this.carRotation = carRotation;
            this.phoneRotation = phoneRotation;
            this.fill = fill;
            this.hiddenOnCar = hiddenOnCar;
            this.overlay = overlay;
            this.message = message;
        }

        static View off(String message) {
            return new View(null, 0, 0, false, false, "", message);
        }
    }

    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private volatile View view = View.off(OFF_MESSAGE);
    private volatile Controls controls;

    private FrameHub() {
    }

    View view() {
        return view;
    }

    void publish(View next) {
        view = next;
        for (Runnable listener : listeners) {
            listener.run();
        }
    }

    void addListener(Runnable listener) {
        listeners.add(listener);
    }

    void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    Controls controls() {
        return controls;
    }

    void setControls(Controls next) {
        controls = next;
    }

    /** Draws the frame rotated and centred in the area: cropped to cover it when fill is set, letterboxed otherwise. */
    static void drawFrame(Canvas canvas, Rect area, Bitmap frame, int rotation, boolean fill, Paint paint) {
        boolean sideways = rotation % 180 != 0;
        float shownWidth = sideways ? frame.getHeight() : frame.getWidth();
        float shownHeight = sideways ? frame.getWidth() : frame.getHeight();
        float scaleX = area.width() / shownWidth;
        float scaleY = area.height() / shownHeight;
        float scale = fill ? Math.max(scaleX, scaleY) : Math.min(scaleX, scaleY);
        canvas.save();
        canvas.clipRect(area);
        canvas.translate(area.exactCenterX(), area.exactCenterY());
        canvas.rotate(rotation);
        canvas.scale(scale, scale);
        canvas.drawBitmap(frame, -frame.getWidth() / 2f, -frame.getHeight() / 2f, paint);
        canvas.restore();
    }
}
