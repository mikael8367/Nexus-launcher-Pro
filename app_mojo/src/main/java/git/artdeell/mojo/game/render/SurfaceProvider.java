package git.artdeell.mojo.game.render;

import android.content.Context;
import android.view.Surface;
import android.view.View;

public interface SurfaceProvider{
    View create(Context context, SurfaceCallback callback);
    void updateSize();

    /** Returns the number of frames submitted/presented by this surface, or -1 when unavailable. */
    default long getFrameCount() {
        return -1L;
    }

    interface SurfaceCallback {
        void onSurfaceAvailable(Surface surface);
        void onSurfaceResized();
        void onSurfaceDestroyed();
    }
}
