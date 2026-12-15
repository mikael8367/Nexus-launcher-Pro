package git.artdeell.mojo.ui.nexus;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;

import java.io.BufferedReader;
import java.io.FileReader;

/** Lê métricas reais do dispositivo (CPU, RAM) e mede o FPS da interface. */
public class StatsMonitor implements Choreographer.FrameCallback {
    public static class Stats {
        public float cpuPercent;
        public long ramUsedMb;
        public long ramTotalMb;
        public int fps;
    }

    public interface Listener {
        void onStats(Stats stats);
    }

    private final Context context;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Stats stats = new Stats();

    private long lastCpuTotal = -1;
    private long lastCpuIdle = -1;
    private int frames;
    private long fpsWindowStart;
    private boolean running;

    public StatsMonitor(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            stats.cpuPercent = readCpu();
            readRam();
            listener.onStats(stats);
            handler.postDelayed(this, 1000);
        }
    };

    public void start() {
        if (running) return;
        running = true;
        frames = 0;
        fpsWindowStart = 0;
        handler.post(tick);
        Choreographer.getInstance().postFrameCallback(this);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(tick);
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!running) return;
        if (fpsWindowStart == 0) fpsWindowStart = frameTimeNanos;
        frames++;
        long elapsed = frameTimeNanos - fpsWindowStart;
        if (elapsed >= 1_000_000_000L) {
            stats.fps = (int) (frames * 1_000_000_000L / elapsed);
            frames = 0;
            fpsWindowStart = frameTimeNanos;
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    private float readCpu() {
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/stat"))) {
            String[] parts = reader.readLine().trim().split("\\s+");
            long idle = Long.parseLong(parts[4]);
            long total = 0;
            for (int i = 1; i < parts.length; i++) total += Long.parseLong(parts[i]);
            if (lastCpuTotal >= 0) {
                long deltaTotal = total - lastCpuTotal;
                long deltaIdle = idle - lastCpuIdle;
                lastCpuTotal = total;
                lastCpuIdle = idle;
                if (deltaTotal == 0) return 0;
                return Math.max(0, Math.min(100, (deltaTotal - deltaIdle) * 100f / deltaTotal));
            }
            lastCpuTotal = total;
            lastCpuIdle = idle;
        } catch (Exception ignored) {
        }
        return 0;
    }

    private void readRam() {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return;
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(info);
        stats.ramTotalMb = info.totalMem / (1024 * 1024);
        stats.ramUsedMb = (info.totalMem - info.availMem) / (1024 * 1024);
    }
}
