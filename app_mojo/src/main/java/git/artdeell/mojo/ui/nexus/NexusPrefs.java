package git.artdeell.mojo.ui.nexus;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import git.artdeell.mojo.prefs.LauncherPreferences;

/** Preferências próprias da interface Nexus, além das chaves do motor. */
public final class NexusPrefs {
    public static final String KEY_KEEP_SCREEN = "nx_keep_screen_on";
    public static final String KEY_CLOSE_LAUNCHER = "nx_close_launcher_on_launch";
    public static final String KEY_FULLSCREEN = "nx_fullscreen";
    public static final String KEY_NOTIFY_UPDATES = "nx_notify_updates";
    public static final String KEY_NOTIFY_MODS = "nx_notify_mods";
    public static final String KEY_MODE = "nx_perf_mode";
    public static final String KEY_CHUNK = "nx_chunk_culling";
    public static final String KEY_MEM_CLEAN = "nx_mem_clean";
    public static final String KEY_BG_FPS = "nx_bg_fps";
    public static final String KEY_SHADERS = "nx_opt_shaders";
    public static final String KEY_SHOW_FPS = "nx_show_fps_overlay";
    public static final String KEY_SHOW_RAM = "nx_show_ram_overlay";

    public static final String ENGINE_KEY_ALLOCATION = "allocation";
    public static final String ENGINE_KEY_RESOLUTION = "resolutionRatio";
    public static final String ENGINE_KEY_RUNTIME = "defaultRuntime";
    public static final String ENGINE_KEY_JAVA_ARGS = "javaArgs";
    public static final String ENGINE_KEY_FORCE_ENGLISH = "force_english";
    public static final String ENGINE_KEY_BUTTON_SIZE = "buttonscale";
    public static final String ENGINE_KEY_BUTTON_TRANSPARENCY = "buttonTransparency";
    public static final String ENGINE_KEY_SUSTAINED = "sustainedPerformance";
    public static final String ENGINE_KEY_BIG_CORE = "bigCoreAffinity";
    public static final String ENGINE_KEY_VSYNC = "force_vsync";
    public static final String ENGINE_KEY_RENDERER = "renderer";

    private NexusPrefs() {
    }

    public static SharedPreferences pref(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context);
    }

    public static boolean getBool(Context context, String key, boolean def) {
        return pref(context).getBoolean(key, def);
    }

    public static void setBool(Context context, String key, boolean value) {
        pref(context).edit().putBoolean(key, value).apply();
    }

    public static int getInt(Context context, String key, int def) {
        return pref(context).getInt(key, def);
    }

    public static void setInt(Context context, String key, int value) {
        pref(context).edit().putInt(key, value).apply();
    }

    public static String getString(Context context, String key, String def) {
        return pref(context).getString(key, def);
    }

    public static void setString(Context context, String key, String value) {
        pref(context).edit().putString(key, value).apply();
    }

    /** Recarrega os valores estáticos do motor a partir das preferências. */
    public static void reloadEngine(Context context) {
        LauncherPreferences.loadPreferences(context);
    }
}
