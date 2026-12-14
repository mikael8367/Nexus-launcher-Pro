package git.artdeell.mojo.ui.nexus;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.Display;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import java.security.MessageDigest;
import java.util.Locale;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.utils.GpuUtils;

public class PerformanceFragment extends NexusFragment {
    private StatsMonitor monitor;
    private TextView cpuValue, cpuSub, ramValue, ramSub, fpsValue, fpsSub, gpuValue, gpuSub;
    private ProgressBar cpuBar, ramBar, fpsBar, gpuBar;
    private TextView modeSave, modeBalanced, modeTurbo;
    private Switch switchChunk, switchMem, switchPriority, switchBg, switchShaders;

    private int mode = 1;
    private int refreshRate = 60;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_nexus_performance, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        cpuValue = view.findViewById(R.id.nx_perf_cpu_value);
        cpuSub = view.findViewById(R.id.nx_perf_cpu_sub);
        ramValue = view.findViewById(R.id.nx_perf_ram_value);
        ramSub = view.findViewById(R.id.nx_perf_ram_sub);
        fpsValue = view.findViewById(R.id.nx_perf_fps_value);
        fpsSub = view.findViewById(R.id.nx_perf_fps_sub);
        gpuValue = view.findViewById(R.id.nx_perf_gpu_value);
        gpuSub = view.findViewById(R.id.nx_perf_gpu_sub);
        cpuBar = view.findViewById(R.id.nx_perf_cpu_bar);
        ramBar = view.findViewById(R.id.nx_perf_ram_bar);
        fpsBar = view.findViewById(R.id.nx_perf_fps_bar);
        gpuBar = view.findViewById(R.id.nx_perf_gpu_bar);
        modeSave = view.findViewById(R.id.nx_perf_mode_save);
        modeBalanced = view.findViewById(R.id.nx_perf_mode_balanced);
        modeTurbo = view.findViewById(R.id.nx_perf_mode_turbo);
        switchChunk = view.findViewById(R.id.nx_perf_switch_chunk);
        switchMem = view.findViewById(R.id.nx_perf_switch_mem);
        switchPriority = view.findViewById(R.id.nx_perf_switch_priority);
        switchBg = view.findViewById(R.id.nx_perf_switch_bg);
        switchShaders = view.findViewById(R.id.nx_perf_switch_shaders);

        refreshRate = readRefreshRate();

        modeSave.setOnClickListener(v -> applyMode(0, true));
        modeBalanced.setOnClickListener(v -> applyMode(1, true));
        modeTurbo.setOnClickListener(v -> applyMode(2, true));

        loadSwitches();
        loadMode();

        view.findViewById(R.id.nx_perf_optimize).setOnClickListener(v -> {
            NexusOptimizer.Result result = NexusOptimizer.optimize(requireContext(), 2);
            mode = 2;
            updateModeChips();
            loadSwitches();
            new AlertDialog.Builder(requireContext())
                    .setTitle(R.string.nx_opt_title)
                    .setMessage(android.text.TextUtils.join("\n", result.applied))
                    .setPositiveButton(R.string.nx_ok, null)
                    .show();
        });
        view.findViewById(R.id.nx_perf_benchmark).setOnClickListener(v -> runBenchmark(true));

        loadGpuInfo();
        updateFpsEstimate();
        monitor = new StatsMonitor(requireContext(), this::onStats);
        NexusAnim.enter(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (monitor != null && !isHidden()) monitor.start();
    }

    @Override
    public void onPause() {
        if (monitor != null) monitor.stop();
        persistSwitches();
        super.onPause();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (monitor == null) return;
        if (hidden) {
            monitor.stop();
            persistSwitches();
        } else if (isResumed()) {
            monitor.start();
        }
    }

    private int readRefreshRate() {
        try {
            Display display;
            if (Build.VERSION.SDK_INT >= 30) {
                display = requireActivity().getDisplay();
            } else {
                display = requireActivity().getWindowManager().getDefaultDisplay();
            }
            if (display != null) return Math.round(display.getRefreshRate());
        } catch (Throwable ignored) {
        }
        return 60;
    }

    private void onStats(StatsMonitor.Stats stats) {
        cpuValue.setText(Math.round(stats.cpuPercent) + "%");
        cpuSub.setText(String.format(Locale.US, "%d núcleos • Frequência dinâmica", Runtime.getRuntime().availableProcessors()));
        NexusAnim.animateProgress(cpuBar, Math.round(stats.cpuPercent));

        float usedGb = stats.ramUsedMb / 1024f;
        float totalGb = stats.ramTotalMb / 1024f;
        ramValue.setText(String.format(Locale.US, "%.1f GB", usedGb));
        ramSub.setText(String.format(Locale.US, "%.1f GB disponíveis de %.0f GB", totalGb - usedGb, totalGb));
        NexusAnim.animateProgress(ramBar, stats.ramTotalMb > 0 ? (int) (stats.ramUsedMb * 100 / stats.ramTotalMb) : 0);
    }

    /** Mostra o FPS que o jogo deve alcançar neste dispositivo (estimativa por hardware). */
    private void updateFpsEstimate() {
        Context context = getContext();
        if (context == null) return;
        int score = NexusPrefs.getInt(context, NexusOptimizer.KEY_BENCH_SCORE, 0);
        if (score == 0) {
            fpsValue.setText("-- FPS");
            fpsSub.setText(R.string.nx_perf_analyzing);
            runBenchmark(false);
            return;
        }
        int fps = NexusOptimizer.estimateFps(context, score, refreshRate);
        fpsValue.setText(fps + " FPS");
        fpsSub.setText(getString(R.string.nx_perf_estimated_at, refreshRate));
        NexusAnim.animateProgress(fpsBar, Math.min(100, fps));
    }

    private void loadGpuInfo() {
        MojoApplication.sExecutorService.execute(() -> {
            String renderer = "GPU";
            String vendor = "";
            int gles = 0;
            try {
                GpuUtils.GLInfo info = GpuUtils.getGlInfo();
                if (info != null) {
                    renderer = info.renderer;
                    vendor = info.vendor;
                    gles = info.glesMajorVersion;
                }
            } catch (Throwable ignored) {
            }
            final String fRenderer = renderer;
            final String fVendor = vendor;
            final int fGles = gles;
            android.app.Activity activity = getActivity();
            if (activity == null) return;
            activity.runOnUiThread(() -> {
                if (!isAdded()) return;
                gpuValue.setText(shorten(fRenderer));
                gpuSub.setText("OpenGL ES " + Math.max(fGles, 2) + " • " + fVendor);
                gpuBar.setProgress(Math.min(100, Math.max(fGles, 2) * 33));
            });
        });
    }

    private static String shorten(String value) {
        if (value == null) return "GPU";
        return value.length() > 22 ? value.substring(0, 22) + "…" : value;
    }

    // ===================== MODO =====================

    private void loadMode() {
        mode = NexusPrefs.getInt(requireContext(), NexusPrefs.KEY_MODE, 1);
        updateModeChips();
    }

    private void updateModeChips() {
        modeSave.setSelected(mode == 0);
        modeBalanced.setSelected(mode == 1);
        modeTurbo.setSelected(mode == 2);
    }

    private void applyMode(int newMode, boolean persist) {
        mode = newMode;
        updateModeChips();
        TextView selected = newMode == 0 ? modeSave : newMode == 2 ? modeTurbo : modeBalanced;
        NexusAnim.pulse(selected);
        Context context = requireContext();
        switch (newMode) {
            case 0:
                NexusPrefs.setInt(context, NexusPrefs.ENGINE_KEY_RESOLUTION, 50);
                NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_SUSTAINED, false);
                NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_VSYNC, true);
                NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_BIG_CORE, false);
                break;
            case 2:
                NexusPrefs.setInt(context, NexusPrefs.ENGINE_KEY_RESOLUTION, 100);
                NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_SUSTAINED, true);
                NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_VSYNC, false);
                NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_BIG_CORE, true);
                break;
            case 1:
            default:
                NexusPrefs.setInt(context, NexusPrefs.ENGINE_KEY_RESOLUTION, 75);
                NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_SUSTAINED, true);
                NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_VSYNC, true);
                NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_BIG_CORE, false);
                break;
        }
        if (persist) {
            NexusPrefs.setInt(context, NexusPrefs.KEY_MODE, newMode);
            NexusPrefs.reloadEngine(context);
            loadSwitches();
        }
    }

    // ===================== SWITCHES =====================

    private void loadSwitches() {
        Context context = requireContext();
        switchChunk.setChecked(NexusPrefs.getBool(context, NexusPrefs.KEY_CHUNK, true));
        switchMem.setChecked(NexusPrefs.getBool(context, NexusPrefs.KEY_MEM_CLEAN, true));
        switchPriority.setChecked(NexusPrefs.getBool(context, NexusPrefs.ENGINE_KEY_BIG_CORE, false));
        switchBg.setChecked(NexusPrefs.getBool(context, NexusPrefs.KEY_BG_FPS, true));
        switchShaders.setChecked(NexusPrefs.getBool(context, NexusPrefs.KEY_SHADERS, false));

        switchPriority.setOnCheckedChangeListener((v, checked) -> {
            NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_BIG_CORE, checked);
            NexusPrefs.reloadEngine(context);
        });
    }

    private void persistSwitches() {
        Context context = requireContext();
        NexusPrefs.setBool(context, NexusPrefs.KEY_CHUNK, switchChunk.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.KEY_MEM_CLEAN, switchMem.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_BIG_CORE, switchPriority.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.KEY_BG_FPS, switchBg.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.KEY_SHADERS, switchShaders.isChecked());
        NexusPrefs.reloadEngine(context);
    }

    // ===================== BENCHMARK =====================

    private void runBenchmark(boolean showResult) {
        final Context context = requireContext().getApplicationContext();
        if (showResult) {
            Toast.makeText(context, R.string.nx_perf_benchmark_running, Toast.LENGTH_SHORT).show();
        }
        MojoApplication.sExecutorService.execute(() -> {
            byte[] data = new byte[1024 * 1024];
            for (int i = 0; i < data.length; i++) data[i] = (byte) i;
            int operations = 0;
            long start = System.currentTimeMillis();
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                while (System.currentTimeMillis() - start < 1500) {
                    digest.update(data);
                    digest.digest();
                    operations++;
                }
            } catch (Exception ignored) {
            }
            int elapsed = (int) (System.currentTimeMillis() - start);
            int score = elapsed > 0 ? (int) (operations * 1000L / elapsed) : 0;
            final int fOps = operations;
            final int fElapsed = elapsed;
            final int fScore = score;
            NexusPrefs.setInt(context, NexusOptimizer.KEY_BENCH_SCORE, fScore);
            android.app.Activity activity = getActivity();
            if (activity == null) return;
            activity.runOnUiThread(() -> {
                if (!isAdded()) return;
                updateFpsEstimate();
                if (showResult) {
                    new AlertDialog.Builder(requireContext())
                            .setTitle(R.string.nx_perf_benchmark_title)
                            .setMessage(getString(R.string.nx_perf_benchmark_result, fScore, fOps, fElapsed))
                            .setPositiveButton(R.string.nx_ok, null)
                            .show();
                }
            });
        });
    }
}
