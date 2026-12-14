package git.artdeell.mojo.ui.nexus;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.input.ControlData;
import git.artdeell.mojo.input.ControlLayout;
import git.artdeell.mojo.input.buttons.ControlInterface;
import git.artdeell.mojo.utils.KeycodeUtils;

/** Editor individual de um controle do overlay (tecla, tamanho, opacidade, visibilidade). */
public class ControlEditDialog extends Dialog {
    private static final int[] SPECIAL_CODES = {
            ControlData.SPECIALBTN_KEYBOARD, ControlData.SPECIALBTN_MENU,
            ControlData.SPECIALBTN_MOUSEPRI, ControlData.SPECIALBTN_MOUSESEC,
            ControlData.SPECIALBTN_MOUSEMID, ControlData.SPECIALBTN_SCROLLUP,
            ControlData.SPECIALBTN_SCROLLDOWN, ControlData.SPECIALBTN_VIRTUALMOUSE,
            ControlData.SPECIALBTN_TOGGLECTRL, ControlData.SPECIALBTN_KEYBOARDPAN
    };
    private static final int[] SPECIAL_NAMES = {
            R.string.nx_ce_special_keyboard, R.string.nx_ce_special_menu,
            R.string.nx_ce_special_mouse_pri, R.string.nx_ce_special_mouse_sec,
            R.string.nx_ce_special_mouse_mid, R.string.nx_ce_special_scroll_up,
            R.string.nx_ce_special_scroll_down, R.string.nx_ce_special_virtual_mouse,
            R.string.nx_ce_special_toggle_ctrl, R.string.nx_ce_special_keyboard_pan
    };

    private final ControlLayout layout;
    private final ControlInterface button;

    private int keycode;
    private EditText name;
    private TextView key;
    private TextView widthLabel;
    private TextView heightLabel;
    private TextView opacityLabel;
    private TextView cornerLabel;
    private SeekBar width;
    private SeekBar height;
    private SeekBar opacity;
    private SeekBar corner;
    private Switch toggle;
    private Switch swipeable;
    private Switch inGame;
    private Switch inMenu;

    public ControlEditDialog(Context context, ControlLayout layout, ControlInterface button) {
        super(context);
        this.layout = layout;
        this.button = button;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_nexus_control_edit);
        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getWindow().setLayout((int) (getContext().getResources().getDisplayMetrics().density * 520),
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }

        ControlData data = button.getProperties();
        name = findViewById(R.id.nx_ce_name);
        key = findViewById(R.id.nx_ce_key);
        widthLabel = findViewById(R.id.nx_ce_width_label);
        heightLabel = findViewById(R.id.nx_ce_height_label);
        opacityLabel = findViewById(R.id.nx_ce_opacity_label);
        cornerLabel = findViewById(R.id.nx_ce_corner_label);
        width = findViewById(R.id.nx_ce_width);
        height = findViewById(R.id.nx_ce_height);
        opacity = findViewById(R.id.nx_ce_opacity);
        corner = findViewById(R.id.nx_ce_corner);
        toggle = findViewById(R.id.nx_ce_toggle);
        swipeable = findViewById(R.id.nx_ce_swipeable);
        inGame = findViewById(R.id.nx_ce_ingame);
        inMenu = findViewById(R.id.nx_ce_inmenu);

        name.setText(data.name);
        keycode = data.keycodes != null && data.keycodes.length > 0 ? data.keycodes[0] : KeyEvent.KEYCODE_UNKNOWN;
        updateKeyLabel();

        width.setProgress((int) Tools.pxToDp(data.getWidth()));
        height.setProgress((int) Tools.pxToDp(data.getHeight()));
        opacity.setProgress((int) (data.opacity * 100));
        corner.setProgress((int) data.cornerRadius);
        toggle.setChecked(data.isToggle);
        swipeable.setChecked(data.isSwipeable);
        inGame.setChecked(data.displayInGame);
        inMenu.setChecked(data.displayInMenu);
        updateLabels();

        SeekBar.OnSeekBarChangeListener labelUpdater = new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateLabels();
            }
        };
        width.setOnSeekBarChangeListener(labelUpdater);
        height.setOnSeekBarChangeListener(labelUpdater);
        opacity.setOnSeekBarChangeListener(labelUpdater);
        corner.setOnSeekBarChangeListener(labelUpdater);

        key.setOnClickListener(v -> pickKey());
        findViewById(R.id.nx_ce_delete).setOnClickListener(v -> {
            layout.removeControl(button);
            dismiss();
        });
        findViewById(R.id.nx_ce_cancel).setOnClickListener(v -> dismiss());
        findViewById(R.id.nx_ce_save).setOnClickListener(v -> save());

        View decor = getWindow() != null ? getWindow().getDecorView() : null;
        NexusAnim.dialogIn(decor);
        NexusAnim.pressAll(decor);
    }

    private void updateLabels() {
        widthLabel.setText(getContext().getString(R.string.nx_ce_width) + ": " + width.getProgress() + "dp");
        heightLabel.setText(getContext().getString(R.string.nx_ce_height) + ": " + height.getProgress() + "dp");
        opacityLabel.setText(getContext().getString(R.string.nx_ce_opacity) + ": " + opacity.getProgress() + "%");
        cornerLabel.setText(getContext().getString(R.string.nx_ce_corner) + ": " + corner.getProgress() + "%");
    }

    private void updateKeyLabel() {
        if (keycode < 0) {
            for (int i = 0; i < SPECIAL_CODES.length; i++) {
                if (SPECIAL_CODES[i] == keycode) {
                    key.setText(SPECIAL_NAMES[i]);
                    return;
                }
            }
            key.setText(String.valueOf(keycode));
        } else {
            key.setText(KeyEvent.keyCodeToString(keycode).replace("KEYCODE_", ""));
        }
    }

    private void pickKey() {
        String[] normalNames = KeycodeUtils.generateKeyName();
        String[] items = new String[SPECIAL_NAMES.length + normalNames.length];
        for (int i = 0; i < SPECIAL_NAMES.length; i++) items[i] = getContext().getString(SPECIAL_NAMES[i]);
        System.arraycopy(normalNames, 0, items, SPECIAL_NAMES.length, normalNames.length);

        new AlertDialog.Builder(getContext())
                .setTitle(R.string.nx_ce_key_pick)
                .setItems(items, (dialog, which) -> {
                    keycode = which < SPECIAL_NAMES.length
                            ? SPECIAL_CODES[which]
                            : KeycodeUtils.getValueByIndex(which - SPECIAL_NAMES.length);
                    updateKeyLabel();
                })
                .setNegativeButton(R.string.nx_cancel, null)
                .show();
    }

    private void save() {
        ControlData data = button.getProperties();
        data.name = name.getText().toString();
        int[] keycodes = data.keycodes != null && data.keycodes.length > 1
                ? data.keycodes.clone() : new int[]{0, 0, 0, 0};
        keycodes[0] = keycode;
        data.keycodes = keycodes;
        data.setWidth(Tools.dpToPx(Math.max(24, width.getProgress())));
        data.setHeight(Tools.dpToPx(Math.max(24, height.getProgress())));
        data.opacity = opacity.getProgress() / 100f;
        data.cornerRadius = corner.getProgress();
        data.isToggle = toggle.isChecked();
        data.isSwipeable = swipeable.isChecked();
        data.displayInGame = inGame.isChecked();
        data.displayInMenu = inMenu.isChecked();
        layout.reload();
        dismiss();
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
