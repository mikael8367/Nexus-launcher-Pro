package git.artdeell.mojo.game.render;

import android.view.Surface;

import java.lang.reflect.Method;

/**
 * Reads Android's producer frame sequence when the platform exposes it.
 * The API is hidden by Android, so failure is handled explicitly and never
 * replaced with the display refresh rate (which is not the game's FPS).
 */
final class SurfaceFrameCounter {
    private static Method nextFrameNumberMethod;
    private static boolean lookupDone;

    private SurfaceFrameCounter() {
    }

    static long read(Surface surface) {
        if (surface == null || !surface.isValid()) return -1L;

        Method method = getMethod();
        if (method == null) return -1L;

        try {
            Object value = method.invoke(surface);
            return value instanceof Long ? (Long) value : -1L;
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    private static synchronized Method getMethod() {
        if (lookupDone) return nextFrameNumberMethod;
        lookupDone = true;
        try {
            Method method = Surface.class.getDeclaredMethod("getNextFrameNumber");
            method.setAccessible(true);
            nextFrameNumberMethod = method;
        } catch (Throwable ignored) {
            // Hidden-API restrictions vary by Android version and vendor.
            nextFrameNumberMethod = null;
        }
        return nextFrameNumberMethod;
    }
}
