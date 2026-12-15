package git.artdeell.mojo.ui.nexus;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.game.renderer.GameRenderer;
import git.artdeell.mojo.game.renderer.RenderSpec;
import git.artdeell.mojo.game.renderer.def.Renderers;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.tasks.AsyncAssetManager;
import git.artdeell.mojo.utils.GpuUtils;
import git.artdeell.mojo.utils.MCOptionUtils;

/**
 * Aplica otimizações reais do motor de acordo com o hardware do dispositivo.
 * Diferente de apenas guardar flags, escreve nas preferências que o runtime lê.
 */
public final class NexusOptimizer {
    public static final String KEY_BENCH_SCORE = "nx_bench_score";

    public static class Result {
        public final List<String> applied = new ArrayList<>();
    }

    private NexusOptimizer() {
    }

    public static long totalRamMb(Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0;
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(info);
        return info.totalMem / (1024 * 1024);
    }

    public static int recommendedRamMb(Context context) {
        long total = totalRamMb(context);
        // Heap grande demais em aparelho fraco vira pressão de memória + GC;
        // 1/3 do total (teto 1536 MB) roda com folga no 1.12.2.
        return (int) Math.max(768, Math.min(1536, total / 3));
    }

    /**
     * @param mode 0 = economia, 1 = equilibrado, 2 = turbo
     */
    public static Result optimize(Context context, int mode) {
        Result result = new Result();
        SharedPreferences.Editor editor = NexusPrefs.pref(context).edit();

        long totalRam = totalRamMb(context);
        int cores = Runtime.getRuntime().availableProcessors();

        int ram = recommendedRamMb(context);
        if (mode == 0) ram = Math.min(ram, 1024);
        editor.putInt(NexusPrefs.ENGINE_KEY_ALLOCATION, ram);
        result.applied.add(context.getString(R.string.nx_opt_ram, ram));

        int resolution = mode == 0 ? 50 : mode == 1 ? 83 : 75;
        editor.putInt(NexusPrefs.ENGINE_KEY_RESOLUTION, resolution);
        result.applied.add(context.getString(R.string.nx_opt_resolution, resolution));

        String renderer = Renderers.GL4ES_RENDERER;
        RenderSpec ltw = GameRenderer.getKnownRenderer(Renderers.LTW_RENDERER);
        boolean gles3 = false;
        boolean isPowerVR = false;
        try {
            GpuUtils.GLInfo info = GpuUtils.getGlInfo();
            gles3 = info != null && info.glesMajorVersion >= 3;
            if (info != null) {
                String gpu = (info.vendor + " " + info.renderer).toLowerCase();
                // PowerVR (ex.: GE8320 do Galaxy A12): o driver Vulkan é lento
                // e instável para LTW/Zink; GL4ES é o caminho rápido/estável.
                isPowerVR = gpu.contains("powervr");
            }
        } catch (Throwable ignored) {
        }
        if (!isPowerVR && ltw != null && gles3 && new File(Tools.NATIVE_LIB_DIR, "libltw.so").exists()) {
            renderer = Renderers.LTW_RENDERER;
        }
        editor.putString(NexusPrefs.ENGINE_KEY_RENDERER, renderer);
        result.applied.add(context.getString(R.string.nx_opt_renderer,
                renderer.equals(Renderers.LTW_RENDERER) ? "LTW (GLES 3)" : "GL4ES (GLES 2)"));

        boolean vsync = mode != 2;
        editor.putBoolean(NexusPrefs.ENGINE_KEY_VSYNC, vsync);
        result.applied.add(context.getString(R.string.nx_opt_vsync, vsync ? "ON" : "OFF"));

        editor.putBoolean(NexusPrefs.ENGINE_KEY_SUSTAINED, true);
        result.applied.add(context.getString(R.string.nx_opt_sustained));

        boolean bigCore = mode == 2 && cores >= 6;
        editor.putBoolean(NexusPrefs.ENGINE_KEY_BIG_CORE, bigCore);
        if (bigCore) result.applied.add(context.getString(R.string.nx_opt_affinity, cores));

        editor.putInt(NexusPrefs.ENGINE_KEY_BUTTON_TRANSPARENCY, mode == 0 ? 70 : 100);
        editor.putBoolean("use_angle", false);
        editor.apply();

        // Opções do próprio Minecraft: destrava o limite de FPS e reduz a carga.
        Instance instance = Instances.loadSelectedInstance();
        if (instance != null) {
            File gamedir = instance.getGameDirectory();
            AsyncAssetManager.extractDefaultSettings(context, gamedir);
            MCOptionUtils.load(gamedir.getAbsolutePath());
            MCOptionUtils.set("maxFps", "260");
            MCOptionUtils.set("enableVsync", vsync ? "true" : "false");
            MCOptionUtils.set("renderDistance", mode == 1 ? "6" : "4");
            MCOptionUtils.set("graphics", "false");
            MCOptionUtils.set("ao", "0");
            MCOptionUtils.set("particles", "2");
            MCOptionUtils.set("entityShadows", "false");
            MCOptionUtils.set("mipmapLevels", "0");
            MCOptionUtils.set("renderClouds", "false");
            MCOptionUtils.set("useVbo", "true");
            MCOptionUtils.save();
            result.applied.add(context.getString(R.string.nx_opt_mc_options,
                    vsync ? "ON" : "OFF", mode == 1 ? "6" : "4"));
        }

        NexusPrefs.setInt(context, NexusPrefs.KEY_MODE, mode);
        NexusPrefs.reloadEngine(context);
        return result;
    }

    /** Estimativa de FPS a partir da pontuação de benchmark e do hardware. */
    public static int estimateFps(Context context, int benchmarkScore, int refreshRate) {
        if (benchmarkScore <= 0) return 0;
        long ramGb = Math.min(totalRamMb(context) / 1024, 8);
        int cores = Runtime.getRuntime().availableProcessors();
        int fps = benchmarkScore / 3 + cores * 2 + (int) ramGb;
        // Sem teto da taxa de atualização: com VSync desligado o jogo pode passar dos Hz da tela.
        return Math.max(20, fps);
    }
}
