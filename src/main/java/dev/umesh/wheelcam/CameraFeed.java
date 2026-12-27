package dev.umesh.wheelcam;

import static dev.umesh.wheelcam.WheelCamService.TAG;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.util.Range;
import android.util.Size;
import android.util.SizeF;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Owns the back camera: opens it, streams decoded frames to the listener, and handles torch and lens switching. */
final class CameraFeed {

    interface Listener {
        void onFrame(Bitmap frame, int sensorOrientation);

        void onProblem(String message);

        void onLens(boolean wide, boolean torch, String notice);
    }

    private static final byte JPEG_QUALITY = 80;

    private final CameraManager manager;
    private final Listener listener;
    private final HandlerThread thread = new HandlerThread("wheelcam-camera");
    private final Handler handler;
    private final BitmapFactory.Options decodeOptions = new BitmapFactory.Options();

    // everything below is touched on the camera thread only
    private boolean wanted;
    private boolean opening;
    private boolean released;
    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private int fps;
    private int maxPixels;
    private boolean wide;
    private boolean torch;
    private boolean flashOnOpenCamera;
    private String torchModeCameraId;
    private Range<Integer> fpsRange;
    private int sensorOrientation;
    private long lastFrameAtMs;
    private long frames;

    CameraFeed(Context context, Listener listener) {
        this.manager = context.getSystemService(CameraManager.class);
        this.listener = listener;
        // ponytail: RGB_565 halves the per-frame bitmap; use ARGB_8888 if banding ever shows
        decodeOptions.inPreferredConfig = Bitmap.Config.RGB_565;
        thread.start();
        handler = new Handler(thread.getLooper());
    }

    void start(int fps, int maxPixels, boolean wide) {
        handler.post(() -> {
            this.fps = fps;
            this.maxPixels = maxPixels;
            this.wide = wide;
            torch = false;
            frames = 0;
            wanted = true;
            open();
            listener.onLens(this.wide, torch, null);
        });
    }

    void stop() {
        handler.post(() -> {
            wanted = false;
            Log.i(TAG, "camera stop requested after frames=" + frames);
            close();
            Log.i(TAG, "camera closed");
        });
    }

    /** Call after stop(). The thread only exits once no open is in flight, so a late-opening camera is still closed. */
    void release() {
        handler.post(() -> {
            released = true;
            quitIfIdle();
        });
    }

    private void quitIfIdle() {
        if (released && !opening) {
            Log.i(TAG, "camera thread exiting");
            thread.quitSafely();
        }
    }

    void toggleTorch() {
        handler.post(() -> {
            if (camera == null) {
                Log.i(TAG, "torch toggle ignored, camera not open");
                return;
            }
            torch = !torch;
            String notice = applyTorch();
            Log.i(TAG, "torch set to " + torch + " viaCaptureRequest=" + flashOnOpenCamera);
            listener.onLens(wide, torch, notice);
        });
    }

    void toggleWide() {
        handler.post(() -> {
            if (!wanted) {
                Log.i(TAG, "lens toggle ignored, feed not running");
                return;
            }
            wide = !wide;
            torch = false;
            Log.i(TAG, "lens switched wide=" + wide + ", reopening camera");
            close();
            open();
            listener.onLens(wide, torch, null);
        });
    }

    private void open() {
        if (camera != null || opening) {
            Log.i(TAG, "camera already open or opening, skipped");
            return;
        }
        try {
            String id = chooseCamera();
            CameraCharacteristics traits = manager.getCameraCharacteristics(id);
            Boolean flash = traits.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
            flashOnOpenCamera = flash != null && flash;
            sensorOrientation = traits.get(CameraCharacteristics.SENSOR_ORIENTATION);
            fpsRange = chooseFpsRange(traits);
            Size size = chooseSize(traits);
            reader = ImageReader.newInstance(size.getWidth(), size.getHeight(), ImageFormat.JPEG, 2);
            reader.setOnImageAvailableListener(this::onImage, handler);
            opening = true;
            Log.i(TAG, "opening camera id=" + id + " wide=" + wide + " size=" + size + " fps=" + fps
                    + " aeRange=" + fpsRange + " flash=" + flashOnOpenCamera);
            manager.openCamera(id, deviceCallback, handler);
        } catch (CameraAccessException e) {
            opening = false;
            Log.e(TAG, "camera open refused reason=" + e.getReason(), e);
            listener.onProblem("Camera refused (reason " + e.getReason() + ")");
        } catch (SecurityException | IllegalArgumentException e) {
            opening = false;
            Log.e(TAG, "camera open failed", e);
            listener.onProblem("Camera failed: " + e.getMessage());
        }
    }

    private final CameraDevice.StateCallback deviceCallback = new CameraDevice.StateCallback() {
        @Override
        public void onOpened(CameraDevice device) {
            camera = device;
            opening = false;
            if (!wanted) {
                Log.i(TAG, "camera opened after stop was requested, closing id=" + device.getId());
                close();
                quitIfIdle();
                return;
            }
            if (reader == null) {
                // the lens was switched or the feed restarted while this camera was opening, so open again with the current choices
                Log.i(TAG, "camera choice changed while opening, reopening instead of id=" + device.getId());
                close();
                open();
                return;
            }
            Log.i(TAG, "camera opened id=" + device.getId());
            try {
                device.createCaptureSession(new SessionConfiguration(
                        SessionConfiguration.SESSION_REGULAR,
                        List.of(new OutputConfiguration(reader.getSurface())),
                        handler::post,
                        sessionCallback));
            } catch (CameraAccessException e) {
                Log.e(TAG, "capture session refused reason=" + e.getReason(), e);
                listener.onProblem("Camera session refused (reason " + e.getReason() + ")");
            }
        }

        @Override
        public void onDisconnected(CameraDevice device) {
            Log.w(TAG, "camera disconnected id=" + device.getId());
            opening = false;
            close();
            listener.onProblem("Camera was taken by another app");
            quitIfIdle();
        }

        @Override
        public void onError(CameraDevice device, int error) {
            Log.e(TAG, "camera error id=" + device.getId() + " code=" + error);
            opening = false;
            close();
            listener.onProblem("Camera error code " + error);
            quitIfIdle();
        }
    };

    private final CameraCaptureSession.StateCallback sessionCallback = new CameraCaptureSession.StateCallback() {
        @Override
        public void onConfigured(CameraCaptureSession configured) {
            if (camera == null) {
                Log.i(TAG, "capture session configured after close, ignored");
                return;
            }
            session = configured;
            if (startRepeating()) {
                Log.i(TAG, "capture session streaming");
            }
        }

        @Override
        public void onConfigureFailed(CameraCaptureSession failed) {
            Log.e(TAG, "capture session configure failed");
            listener.onProblem("Camera session configure failed");
        }
    };

    private boolean startRepeating() {
        try {
            CaptureRequest.Builder request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            request.addTarget(reader.getSurface());
            request.set(CaptureRequest.JPEG_QUALITY, JPEG_QUALITY);
            if (fpsRange != null) {
                request.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, fpsRange);
            }
            if (torch && flashOnOpenCamera) {
                request.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH);
            }
            session.setRepeatingRequest(request.build(), null, handler);
            return true;
        } catch (CameraAccessException | IllegalStateException | IllegalArgumentException e) {
            Log.e(TAG, "repeating request failed", e);
            listener.onProblem("Camera stream failed: " + e.getMessage());
            return false;
        }
    }

    /** Returns a notice for the user when the torch could not be switched, otherwise null. */
    private String applyTorch() {
        if (flashOnOpenCamera) {
            if (session != null) {
                startRepeating();
            }
            return null;
        }
        // the wide lens has no flash of its own, so drive the main camera's flash unit directly
        try {
            String id = torch ? flashCameraId() : torchModeCameraId;
            if (id != null) {
                manager.setTorchMode(id, torch);
            }
            torchModeCameraId = torch ? id : null;
            return null;
        } catch (CameraAccessException | IllegalArgumentException e) {
            Log.w(TAG, "torch not available with this lens: " + e.getMessage());
            torch = false;
            torchModeCameraId = null;
            return "Torch only works with the normal lens on this phone";
        }
    }

    // ponytail: JPEG decode per frame is fine up to ~30 fps at 1080p; switch to a SurfaceTexture + GL pass if it stutters
    private void onImage(ImageReader source) {
        if (source != reader) {
            return;
        }
        Bitmap decoded;
        try (Image image = source.acquireLatestImage()) {
            if (image == null) {
                return;
            }
            long now = SystemClock.elapsedRealtime();
            if (now - lastFrameAtMs < 900L / fps) {
                return;
            }
            lastFrameAtMs = now;
            ByteBuffer buffer = image.getPlanes()[0].getBuffer();
            byte[] bytes = new byte[buffer.remaining()];
            buffer.get(bytes);
            decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, decodeOptions);
        }
        if (decoded == null) {
            return;
        }
        if (frames++ == 0) {
            Log.i(TAG, "first frame " + decoded.getWidth() + "x" + decoded.getHeight());
        }
        listener.onFrame(decoded, sensorOrientation);
    }

    private void close() {
        if (torchModeCameraId != null) {
            try {
                manager.setTorchMode(torchModeCameraId, false);
            } catch (CameraAccessException | IllegalArgumentException e) {
                Log.w(TAG, "could not switch the torch off: " + e.getMessage());
            }
            torchModeCameraId = null;
        }
        session = null;
        if (camera != null) {
            Log.i(TAG, "closing camera id=" + camera.getId());
            camera.close();
            camera = null;
        }
        if (reader != null) {
            reader.close();
            reader = null;
        }
    }

    /** Normal lens = first back camera; wide lens = the back camera with the widest field of view. */
    private String chooseCamera() throws CameraAccessException {
        String first = null;
        String widest = null;
        float widestRatio = 0f;
        for (String id : manager.getCameraIdList()) {
            CameraCharacteristics traits = manager.getCameraCharacteristics(id);
            Integer facing = traits.get(CameraCharacteristics.LENS_FACING);
            if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) {
                continue;
            }
            if (first == null) {
                first = id;
            }
            SizeF sensor = traits.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
            float[] focals = traits.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
            if (sensor == null || focals == null || focals.length == 0) {
                continue;
            }
            float ratio = sensor.getWidth() / focals[0];
            if (ratio > widestRatio) {
                widestRatio = ratio;
                widest = id;
            }
        }
        if (first == null) {
            throw new IllegalArgumentException("no back camera on this phone");
        }
        return wide && widest != null ? widest : first;
    }

    private String flashCameraId() throws CameraAccessException {
        for (String id : manager.getCameraIdList()) {
            CameraCharacteristics traits = manager.getCameraCharacteristics(id);
            Integer facing = traits.get(CameraCharacteristics.LENS_FACING);
            Boolean flash = traits.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
            if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK && flash != null && flash) {
                return id;
            }
        }
        throw new IllegalArgumentException("no back camera with a flash");
    }

    /** Asks the sensor itself to run at the chosen rate when it offers one, so it is not only the decoder that slows down. */
    private Range<Integer> chooseFpsRange(CameraCharacteristics traits) {
        Range<Integer>[] ranges = traits.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
        if (ranges == null) {
            return null;
        }
        Range<Integer> best = null;
        for (Range<Integer> range : ranges) {
            int upper = range.getUpper();
            int lower = range.getLower();
            if (upper == fps && (best == null || lower > best.getLower())) {
                best = range;
            }
        }
        return best;
    }

    private Size chooseSize(CameraCharacteristics traits) {
        Size[] sizes = traits.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(ImageFormat.JPEG);
        return Arrays.stream(sizes)
                .filter(size -> size.getWidth() * size.getHeight() <= maxPixels)
                .max(Comparator.comparingInt(size -> size.getWidth() * size.getHeight()))
                .orElse(sizes[sizes.length - 1]);
    }
}
