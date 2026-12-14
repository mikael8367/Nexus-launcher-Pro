package git.artdeell.mojo.ui.nexus;

import android.content.Context;

import git.artdeell.mojo.R;

/** Renderizadores suportados pelo motor, com rótulos curtos para a UI. */
public final class RendererChoices {
    public static final String[] VALUES = {
            "opengles2", "opengles3_ltw", "vulkan_zink", "freedreno_kgsl",
            "mesa_desktop", "mesa_desktop_ext", "vulkan_legacyzink"
    };

    private RendererChoices() {
    }

    public static String[] labels(Context context) {
        return new String[]{
                context.getString(R.string.nx_settings_renderer_gl4es),
                context.getString(R.string.nx_settings_renderer_ltw),
                context.getString(R.string.nx_settings_renderer_zink),
                context.getString(R.string.nx_settings_renderer_freedreno),
                "Mesa (Desktop)",
                "Mesa (externa)",
                "Zink (legado)"
        };
    }

    public static int indexOf(String value) {
        if (value == null) return 0;
        for (int i = 0; i < VALUES.length; i++) {
            if (VALUES[i].equals(value)) return i;
        }
        return 0;
    }
}
