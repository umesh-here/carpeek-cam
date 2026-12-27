package dev.umesh.wheelcam;

/** Decides whether the feed is hidden on the car screen because the car is moving too fast to be looking at it. */
final class SpeedGate {

    static final float HYSTERESIS_KMH = 2f;

    private SpeedGate() {
    }

    static boolean next(boolean paused, boolean speedFresh, float kmh, float pauseAboveKmh) {
        // ponytail: no fresh GPS speed (basement, tunnel) keeps the feed on; use car speed via CarHardwareManager if the head unit reports it
        if (!speedFresh) {
            return false;
        }
        return kmh > (paused ? pauseAboveKmh - HYSTERESIS_KMH : pauseAboveKmh);
    }

    /** Self-check: java -cp <classes dir> dev.umesh.wheelcam.SpeedGate */
    public static void main(String[] args) {
        check(!next(false, true, 5f, 10f), "crawling shows the feed");
        check(next(false, true, 10.1f, 10f), "above the limit pauses");
        check(next(true, true, 9f, 10f), "stays paused inside the hysteresis band");
        check(!next(false, true, 9f, 10f), "does not pause inside the band when already live");
        check(!next(true, true, 7.9f, 10f), "resumes below the resume speed");
        check(!next(true, false, 60f, 10f), "stale speed keeps the feed on");
        check(next(false, true, 6f, 5f), "a lower configured limit pauses sooner");
        check(!next(false, true, 18f, 20f), "a higher configured limit pauses later");
        System.out.println("SpeedGate self-check passed");
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }
}
