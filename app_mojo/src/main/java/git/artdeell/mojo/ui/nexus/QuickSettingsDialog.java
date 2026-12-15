package git.artdeell.mojo.ui.nexus;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;

import git.artdeell.mojo.R;
import git.artdeell.mojo.game.GameActivity;
import git.artdeell.mojo.game.GameView;
import git.artdeell.mojo.input.ControlLayout;
import git.artdeell.mojo.input.mouse.GyroControl;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.prefs.LauncherPreferences;

/** Painel de configurações rápidas do jogo, no estilo Nexus. */
public class QuickSettingsDialog extends Dialog {
    private final GameActivity activity;
    private final GameView gameView;
    private final ControlLayout controlLayout;
    private final GyroControl gyroControl;

    private boolean binding = false;

    private SeekBar resolution;
    private SeekBar buttonSize;
    private SeekBar transparency;
    private SeekBar mouseSpeed;
    private Switch gyro;
    private Switch sustained;
    private Switch vsync;
    private Switch fpsOverlay;
    private Switch ramOverlay;
    private Spinner renderer;

    private TextView resolutionValue;
    private TextView buttonSizeValue;
    private TextView transparencyValue;
    private TextView mouseValue;

    public QuickSettingsDialog(GameActivity activity, GameView gameView,
                               ControlLayout controlLayout, GyroControl gyroControl) {
        super(activity);
        this.activity = activity;
        this.gameView = gameView;
        this.controlLayout = controlLayout;
        this.gyroControl = gyroControl;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_nexus_quick_settings);
        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getWindow().setLayout((int) (getContext().getResources().getDisplayMetrics().density * 560),
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }

        resolution = findViewById(R.id.nx_qs_resolution);
        buttonSize = findViewById(R.id.nx_qs_button_size);
        transparency = findViewById(R.id.nx_qs_transparency);
        mouseSpeed = findViewById(R.id.nx_qs_mouse);
        gyro = findViewById(R.id.nx_qs_gyro);
        sustained = findViewById(R.id.nx_qs_sustained);
        vsync = findViewById(R.id.nx_qs_vsync);
        fpsOverlay = findViewById(R.id.nx_qs_fps_overlay);
        ramOverlay = findViewById(R.id.nx_qs_ram_overlay);
        renderer = findViewById(R.id.nx_qs_renderer);
        resolutionValue = findViewById(R.id.nx_qs_resolution_value);
        buttonSizeValue = findViewById(R.id.nx_qs_button_size_value);
        transparencyValue = findViewById(R.id.nx_qs_transparency_value);
        mouseValue = findViewById(R.id.nx_qs_mouse_value);

        binding = true;
        resolution.setProgress(clamp(Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100), 30, 100));
        buttonSize.setProgress(clamp(Math.round(LauncherPreferences.PREF_BUTTONSIZE) - 50, 0, 100));
        transparency.setProgress(LauncherPreferences.PREF_BUTTON_TRANSPARENCY);
        mouseSpeed.setProgress(clamp(Math.round(LauncherPreferences.PREF_MOUSESPEED * 100) - 10, 0, 190));
        gyro.setChecked(LauncherPreferences.PREF_ENABLE_GYRO);
        sustained.setChecked(LauncherPreferences.PREF_SUSTAINED_PERFORMANCE);
        vsync.setChecked(LauncherPreferences.PREF_FORCE_VSYNC);
        fpsOverlay.setChecked(NexusPrefs.getBool(getContext(), NexusPrefs.KEY_SHOW_FPS, false));
        ramOverlay.setChecked(NexusPrefs.getBool(getContext(), NexusPrefs.KEY_SHOW_RAM, false));
        ArrayAdapter<String> rendererAdapter = new ArrayAdapter<>(getContext(),
                R.layout.item_nx_spinner, RendererChoices.labels(getContext()));
        rendererAdapter.setDropDownViewResource(R.layout.item_nx_spinner);
        renderer.setAdapter(rendererAdapter);
        renderer.setSelection(RendererChoices.indexOf(LauncherPreferences.PREF_RENDERER));
        binding = false;
        updateLabels();

        renderer.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (binding) return;
                String value = RendererChoices.VALUES[position];
                LauncherPreferences.PREF_RENDERER = value;
                NexusPrefs.setString(getContext(), NexusPrefs.ENGINE_KEY_RENDERER, value);
                Instance instance = activity.getInstance();
                if (instance != null) {
                    instance.renderer = value;
                    try {
                        instance.write();
                    } catch (java.io.IOException ignored) {
                    }
                }
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });

        resolution.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || binding) return;
                int value = clamp(progress, 30, 100);
                LauncherPreferences.PREF_SCALE_FACTOR = value / 100f;
                NexusPrefs.setInt(getContext(), NexusPrefs.ENGINE_KEY_RESOLUTION, value);
                gameView.refreshSize();
                updateLabels();
            }
        });

        buttonSize.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || binding) return;
                LauncherPreferences.PREF_BUTTONSIZE = clamp(progress + 50, 50, 150);
                NexusPrefs.setInt(getContext(), NexusPrefs.ENGINE_KEY_BUTTON_SIZE, (int) LauncherPreferences.PREF_BUTTONSIZE);
                updateLabels();
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                controlLayout.reload();
            }
        });

        transparency.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || binding) return;
                LauncherPreferences.PREF_BUTTON_TRANSPARENCY = (short) progress;
                NexusPrefs.setInt(getContext(), NexusPrefs.ENGINE_KEY_BUTTON_TRANSPARENCY, progress);
                controlLayout.updateButtonOpacity();
                updateLabels();
            }
        });

        mouseSpeed.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || binding) return;
                int value = clamp(progress + 10, 10, 200);
                LauncherPreferences.PREF_MOUSESPEED = value / 100f;
                NexusPrefs.setInt(getContext(), "mousespeed", value);
                updateLabels();
            }
        });

        gyro.setOnCheckedChangeListener((v, checked) -> {
            if (binding) return;
            LauncherPreferences.PREF_ENABLE_GYRO = checked;
            NexusPrefs.setBool(getContext(), "enableGyro", checked);
            if (gyroControl != null) {
                gyroControl.updateOrientation();
                if (checked) gyroControl.enable();
                else gyroControl.disable();
            }
        });

        sustained.setOnCheckedChangeListener((v, checked) -> {
            if (binding) return;
            LauncherPreferences.PREF_SUSTAINED_PERFORMANCE = checked;
            NexusPrefs.setBool(getContext(), NexusPrefs.ENGINE_KEY_SUSTAINED, checked);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                activity.getWindow().setSustainedPerformanceMode(checked);
            }
        });

        vsync.setOnCheckedChangeListener((v, checked) -> {
            if (binding) return;
            LauncherPreferences.PREF_FORCE_VSYNC = checked;
            NexusPrefs.setBool(getContext(), NexusPrefs.ENGINE_KEY_VSYNC, checked);
        });

        fpsOverlay.setOnCheckedChangeListener((v, checked) -> {
            if (binding) return;
            activity.setFpsOverlayEnabled(checked);
        });

        ramOverlay.setOnCheckedChangeListener((v, checked) -> {
            if (binding) return;
            activity.setRamOverlayEnabled(checked);
        });

        findViewById(R.id.nx_qs_close_icon).setOnClickListener(v -> dismiss());
        findViewById(R.id.nx_qs_close_btn).setOnClickListener(v -> dismiss());
        findViewById(R.id.nx_qs_restore).setOnClickListener(v -> restoreDefaults());

        View decor = getWindow() != null ? getWindow().getDecorView() : null;
        NexusAnim.dialogIn(decor);
        NexusAnim.pressAll(decor);
    }

    private void restoreDefaults() {
        binding = true;
        resolution.setProgress(100);
        buttonSize.setProgress(50);
        transparency.setProgress(100);
        mouseSpeed.setProgress(90);
        gyro.setChecked(false);
        sustained.setChecked(false);
        vsync.setChecked(true);
        fpsOverlay.setChecked(false);
        ramOverlay.setChecked(false);
        renderer.setSelection(RendererChoices.indexOf("opengles2"));
        binding = false;

        LauncherPreferences.PREF_SCALE_FACTOR = 1f;
        LauncherPreferences.PREF_BUTTONSIZE = 100f;
        LauncherPreferences.PREF_BUTTON_TRANSPARENCY = 100;
        LauncherPreferences.PREF_MOUSESPEED = 1f;
        LauncherPreferences.PREF_ENABLE_GYRO = false;
        LauncherPreferences.PREF_SUSTAINED_PERFORMANCE = false;
        LauncherPreferences.PREF_FORCE_VSYNC = true;

        NexusPrefs.setInt(getContext(), NexusPrefs.ENGINE_KEY_RESOLUTION, 100);
        NexusPrefs.setInt(getContext(), NexusPrefs.ENGINE_KEY_BUTTON_SIZE, 100);
        NexusPrefs.setInt(getContext(), NexusPrefs.ENGINE_KEY_BUTTON_TRANSPARENCY, 100);
        NexusPrefs.setInt(getContext(), "mousespeed", 100);
        NexusPrefs.setBool(getContext(), "enableGyro", false);
        NexusPrefs.setBool(getContext(), NexusPrefs.ENGINE_KEY_SUSTAINED, false);
        NexusPrefs.setBool(getContext(), NexusPrefs.ENGINE_KEY_VSYNC, true);
        NexusPrefs.setBool(getContext(), NexusPrefs.KEY_SHOW_FPS, false);
        NexusPrefs.setBool(getContext(), NexusPrefs.KEY_SHOW_RAM, false);
        activity.setFpsOverlayEnabled(false);
        activity.setRamOverlayEnabled(false);

        if (gyroControl != null) gyroControl.disable();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            activity.getWindow().setSustainedPerformanceMode(false);
        }
        gameView.refreshSize();
        controlLayout.reload();
        updateLabels();
    }

    private void updateLabels() {
        resolutionValue.setText(getContext().getString(R.string.nx_qs_percent, resolution.getProgress()));
        buttonSizeValue.setText(getContext().getString(R.string.nx_qs_percent, clamp(buttonSize.getProgress() + 50, 50, 150)));
        transparencyValue.setText(getContext().getString(R.string.nx_qs_percent, transparency.getProgress()));
        mouseValue.setText(getContext().getString(R.string.nx_qs_percent, clamp(mouseSpeed.getProgress() + 10, 10, 200)));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private abstract static class SimpleSeekListener implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }
}
