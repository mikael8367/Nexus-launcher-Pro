package git.artdeell.mojo.ui.nexus;

import android.app.Activity;
import android.content.Context;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.authenticator.accounts.Account;
import git.artdeell.mojo.authenticator.accounts.Accounts;
import git.artdeell.mojo.authenticator.accounts.SkinHeadRenderer;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.multirt.MultiRTUtils;
import git.artdeell.mojo.multirt.Runtime;

public class SettingsFragment extends NexusFragment {
    private static final String[] RES_LABELS = {"100% (Padrão)", "83%", "75%", "67%", "50%"};
    private static final int[] RES_VALUES = {100, 83, 75, 67, 50};
    private static final String[] LANGUAGE_LABELS = {
            "Português (Brasil)", "English (UK)", "Español", "Deutsch", "中文（简体）", "中文（繁體）",
            "Français", "Italiano", "日本語", "한국어", "Русский", "Türkçe"
    };
    private static final String[] LANGUAGE_TAGS = {
            "pt-BR", "en-GB", "es", "de", "zh-CN", "zh-TW", "fr", "it", "ja", "ko", "ru", "tr"
    };

    private Spinner language;
    private Spinner resolution;
    private Spinner java;
    private Spinner renderer;
    private Spinner downloadSource;
    private Switch keepScreen;
    private Switch closeLauncher;
    private Switch fullscreen;
    private Switch customArgs;
    private Switch notifyUpdates;
    private Switch notifyMods;
    private Switch angle;
    private Switch vsync;
    private Switch sustained;
    private Switch verifyManifest;
    private Switch verifyFiles;
    private SeekBar ram;
    private SeekBar buttonSize;
    private SeekBar buttonTransparency;
    private static final int MIN_RAM_MB = 256;
    private int maxRamMb = 1024;
    private TextView ramLabel;
    private TextView ramRangeLabel;
    private TextView buttonSizeLabel;
    private TextView buttonTransparencyLabel;
    private TextView gameDir;
    private ScrollView scroll;
    private ImageView skinPreview;
    private TextView skinAccountLabel;
    private View chooseSkinButton;
    private View resetSkinButton;

    private final List<String> javaRuntimeNames = new ArrayList<>();
    private final List<String> javaRuntimeValues = new ArrayList<>();
    private String javaArgsValue = "";
    private long totalRamMb;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_nexus_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Context context = requireContext();

        language = view.findViewById(R.id.nx_set_language);
        resolution = view.findViewById(R.id.nx_set_resolution);
        java = view.findViewById(R.id.nx_set_java);
        renderer = view.findViewById(R.id.nx_set_renderer);
        downloadSource = view.findViewById(R.id.nx_set_download_source);
        keepScreen = view.findViewById(R.id.nx_set_keep_screen);
        closeLauncher = view.findViewById(R.id.nx_set_close_launcher);
        fullscreen = view.findViewById(R.id.nx_set_fullscreen);
        customArgs = view.findViewById(R.id.nx_set_custom_args);
        notifyUpdates = view.findViewById(R.id.nx_set_notify_updates);
        notifyMods = view.findViewById(R.id.nx_set_notify_mods);
        angle = view.findViewById(R.id.nx_set_angle);
        vsync = view.findViewById(R.id.nx_set_vsync);
        sustained = view.findViewById(R.id.nx_set_sustained);
        verifyManifest = view.findViewById(R.id.nx_set_verify_manifest);
        verifyFiles = view.findViewById(R.id.nx_set_verify_files);
        ram = view.findViewById(R.id.nx_set_ram);
        buttonSize = view.findViewById(R.id.nx_set_button_size);
        buttonTransparency = view.findViewById(R.id.nx_set_button_transparency);
        ramLabel = view.findViewById(R.id.nx_set_ram_label);
        ramRangeLabel = view.findViewById(R.id.nx_set_ram_range);
        buttonSizeLabel = view.findViewById(R.id.nx_set_button_size_label);
        buttonTransparencyLabel = view.findViewById(R.id.nx_set_button_transparency_label);
        gameDir = view.findViewById(R.id.nx_set_game_dir);
        scroll = view.findViewById(R.id.nx_settings_scroll);

        setupLanguage();
        setupResolution();
        setupJavaRuntime();
        setupRenderer();
        setupDownloadSource();
        setupRam();
        setupAppearance();
        setupToggles();
        setupSubNavigation(view);
        setupActions(view);
        setupAccountSkin(view);

        setupGameDirectory(view);
        NexusAnim.enter(view);
    }

    // ===================== DIRETÓRIO DO JOGO =====================

    private static final int REQUEST_GAME_DIR = 52;
    private static final int REQUEST_SKIN = 53;

    private void setupGameDirectory(View root) {
        gameDir.setText(Tools.DIR_GAME_HOME);
        gameDir.setOnClickListener(v -> showGameDirDialog());
        root.findViewById(R.id.nx_set_game_dir_browse).setOnClickListener(v -> pickGameDirectory());
    }

    private void pickGameDirectory() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_GAME_DIR);
        } catch (Exception e) {
            Tools.showError(requireContext(), e);
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_SKIN) {
            if (resultCode == Activity.RESULT_OK && data != null && data.getData() != null) {
                importSkinPreview(data.getData());
            }
            return;
        }
        if (requestCode != REQUEST_GAME_DIR || resultCode != Activity.RESULT_OK
                || data == null || data.getData() == null) return;
        String path = treeUriToPath(data.getData());
        if (path == null) {
            Toast.makeText(requireContext(), R.string.nx_settings_game_dir_manual, Toast.LENGTH_LONG).show();
            showGameDirDialog();
            return;
        }
        applyGameDir(path);
    }

    @Nullable
    private static String treeUriToPath(Uri uri) {
        try {
            String docId = DocumentsContract.getTreeDocumentId(uri);
            int colon = docId.indexOf(':');
            if (colon < 0) return null;
            String volume = docId.substring(0, colon);
            String relative = docId.substring(colon + 1);
            if (!"primary".equalsIgnoreCase(volume)) return null;
            File base = Environment.getExternalStorageDirectory();
            return new File(base, relative).getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    private void showGameDirDialog() {
        EditText edit = new EditText(requireContext());
        edit.setText(NexusPrefs.getString(requireContext(), "gameDir", defaultGameDir()));
        edit.setSingleLine();
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.nx_settings_game_dir)
                .setView(edit)
                .setNegativeButton(R.string.nx_cancel, null)
                .setNeutralButton(R.string.nx_settings_game_dir_default, (d, w) -> {
                    NexusPrefs.pref(requireContext()).edit().remove("gameDir").apply();
                    gameDir.setText(defaultGameDir());
                    Toast.makeText(requireContext(), R.string.nx_settings_game_dir_restart, Toast.LENGTH_LONG).show();
                })
                .setPositiveButton(R.string.nx_ok, (d, w) -> applyGameDir(edit.getText().toString().trim()))
                .create();
        int previousUi = Tools.enterImeFriendlyMode(requireActivity());
        dialog.setOnDismissListener(d -> Tools.exitImeFriendlyMode(requireActivity(), previousUi));
        dialog.show();
        edit.requestFocus();
    }

    private void applyGameDir(String path) {
        if (path.isEmpty()) return;
        File dir = new File(path);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            Toast.makeText(requireContext(), R.string.nx_settings_game_dir_invalid, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!dir.canWrite()) {
            Toast.makeText(requireContext(), R.string.nx_settings_game_dir_invalid, Toast.LENGTH_SHORT).show();
            return;
        }
        NexusPrefs.setString(requireContext(), "gameDir", dir.getAbsolutePath());
        gameDir.setText(dir.getAbsolutePath());
        Toast.makeText(requireContext(), R.string.nx_settings_game_dir_restart, Toast.LENGTH_LONG).show();
        requestAllFilesAccessIfNeeded(dir);
    }

    private void requestAllFilesAccessIfNeeded(File dir) {
        if (Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()) return;
        File appDir = requireContext().getExternalFilesDir(null);
        if (appDir != null && dir.getAbsolutePath().startsWith(appDir.getAbsolutePath())) return;
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:" + requireContext().getPackageName())));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));
            } catch (Exception ignored) {
            }
        }
    }

    private String defaultGameDir() {
        if (Build.VERSION.SDK_INT >= 29) {
            File dir = requireContext().getExternalFilesDir(null);
            return dir != null ? dir.getAbsolutePath() : Tools.DIR_GAME_HOME;
        }
        return Environment.getExternalStorageDirectory() + "/games/PojavLauncher";
    }

    // ===================== SETUP =====================

    private void setupLanguage() {
        language.setAdapter(spinnerAdapter(LANGUAGE_LABELS));
        String savedTag = NexusPrefs.getString(requireContext(), "app_language", "");
        if (savedTag.isEmpty()) {
            savedTag = NexusPrefs.getBool(requireContext(), NexusPrefs.ENGINE_KEY_FORCE_ENGLISH, false)
                    ? "en-GB" : "pt-BR";
        }
        int selection = 0;
        for (int i = 0; i < LANGUAGE_TAGS.length; i++) {
            if (LANGUAGE_TAGS[i].equalsIgnoreCase(savedTag)) {
                selection = i;
                break;
            }
        }
        language.setSelection(selection);
    }

    private void setupResolution() {
        ArrayAdapter<String> adapter = spinnerAdapter(RES_LABELS);
        resolution.setAdapter(adapter);
        int current = NexusPrefs.getInt(requireContext(), NexusPrefs.ENGINE_KEY_RESOLUTION, 100);
        int best = 0;
        for (int i = 0; i < RES_VALUES.length; i++) {
            if (Math.abs(RES_VALUES[i] - current) < Math.abs(RES_VALUES[best] - current)) best = i;
        }
        resolution.setSelection(best);
    }

    private void setupJavaRuntime() {
        javaRuntimeNames.clear();
        javaRuntimeValues.clear();
        List<Runtime> runtimes = MultiRTUtils.getRuntimes();
        for (Runtime runtime : runtimes) {
            javaRuntimeValues.add(runtime.name);
            javaRuntimeNames.add(runtime.javaVersion > 0
                    ? runtime.name + "  (Java " + runtime.javaVersion + ")"
                    : runtime.name);
        }
        if (javaRuntimeNames.isEmpty()) {
            javaRuntimeNames.add("Nenhum runtime instalado");
            javaRuntimeValues.add("");
            java.setEnabled(false);
        }
        ArrayAdapter<String> adapter = spinnerAdapter(javaRuntimeNames.toArray(new String[0]));
        java.setAdapter(adapter);
        String current = NexusPrefs.getString(requireContext(), NexusPrefs.ENGINE_KEY_RUNTIME, "");
        int selection = 0;
        for (int i = 0; i < javaRuntimeValues.size(); i++) {
            if (javaRuntimeValues.get(i).equals(current)) {
                selection = i;
                break;
            }
        }
        java.setSelection(selection);
    }

    private void setupRam() {
        android.app.ActivityManager am =
                (android.app.ActivityManager) requireContext().getSystemService(Context.ACTIVITY_SERVICE);
        android.app.ActivityManager.MemoryInfo info = new android.app.ActivityManager.MemoryInfo();
        if (am != null) am.getMemoryInfo(info);
        totalRamMb = info.totalMem / (1024 * 1024);
        maxRamMb = (int) Math.min(Math.max(totalRamMb, 1024), 16384);
        ram.setMax(maxRamMb - MIN_RAM_MB);
        int current = NexusPrefs.getInt(requireContext(), NexusPrefs.ENGINE_KEY_ALLOCATION, 1024);
        int clampedCurrent = Math.max(MIN_RAM_MB, Math.min(current, maxRamMb));
        ram.setProgress(clampedCurrent - MIN_RAM_MB);
        updateRamLabel();
        ram.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateRamLabel();
            }
        });
    }

    private void updateRamLabel() {
        int mb = MIN_RAM_MB + ram.getProgress();
        int recommended = (int) Math.min(4096, Math.max(1024, totalRamMb / 2));
        ramLabel.setText(getString(R.string.nx_settings_ram_format,
                mb, recommended, (int) totalRamMb));
        ramRangeLabel.setText(getString(R.string.nx_settings_ram_range,
                MIN_RAM_MB, maxRamMb));
    }

    private void setupRenderer() {
        renderer.setAdapter(spinnerAdapter(RendererChoices.labels(requireContext())));
        String current = NexusPrefs.getString(requireContext(), NexusPrefs.ENGINE_KEY_RENDERER, "opengles2");
        renderer.setSelection(RendererChoices.indexOf(current));
    }

    private void setupDownloadSource() {
        downloadSource.setAdapter(spinnerAdapter(
                getString(R.string.nx_settings_source_default),
                getString(R.string.nx_settings_source_bmclapi)));
        String current = NexusPrefs.getString(requireContext(), "downloadSource", "default");
        downloadSource.setSelection("bmclapi".equals(current) ? 1 : 0);
    }

    private void setupAppearance() {
        buttonSize.setProgress((int) NexusPrefs.getInt(requireContext(), NexusPrefs.ENGINE_KEY_BUTTON_SIZE, 100));
        buttonTransparency.setProgress(NexusPrefs.getInt(requireContext(), NexusPrefs.ENGINE_KEY_BUTTON_TRANSPARENCY, 100));
        updateAppearanceLabels();
        SimpleSeekListener listener = new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                updateAppearanceLabels();
            }
        };
        buttonSize.setOnSeekBarChangeListener(listener);
        buttonTransparency.setOnSeekBarChangeListener(listener);
    }

    private void updateAppearanceLabels() {
        buttonSizeLabel.setText("Tamanho dos botões: " + Math.max(50, buttonSize.getProgress()) + "%");
        buttonTransparencyLabel.setText("Transparência dos botões: " + buttonTransparency.getProgress() + "%");
    }

    private void setupToggles() {
        Context context = requireContext();
        keepScreen.setChecked(NexusPrefs.getBool(context, NexusPrefs.KEY_KEEP_SCREEN, true));
        closeLauncher.setChecked(NexusPrefs.getBool(context, NexusPrefs.KEY_CLOSE_LAUNCHER, false));
        fullscreen.setChecked(NexusPrefs.getBool(context, NexusPrefs.KEY_FULLSCREEN, true));
        notifyUpdates.setChecked(NexusPrefs.getBool(context, NexusPrefs.KEY_NOTIFY_UPDATES, true));
        notifyMods.setChecked(NexusPrefs.getBool(context, NexusPrefs.KEY_NOTIFY_MODS, true));
        angle.setChecked(NexusPrefs.getBool(context, "use_angle", false));
        vsync.setChecked(NexusPrefs.getBool(context, NexusPrefs.ENGINE_KEY_VSYNC, true));
        sustained.setChecked(NexusPrefs.getBool(context, NexusPrefs.ENGINE_KEY_SUSTAINED, false));
        verifyManifest.setChecked(NexusPrefs.getBool(context, "verifyManifest", true));
        verifyFiles.setChecked(NexusPrefs.getBool(context, "checkGameFiles", true));

        javaArgsValue = NexusPrefs.getString(context, NexusPrefs.ENGINE_KEY_JAVA_ARGS, "");
        customArgs.setChecked(!javaArgsValue.isEmpty());
    }

    private void setupSubNavigation(View root) {
        root.findViewById(R.id.nx_subnav_general).setOnClickListener(v -> scrollTo(root, R.id.nx_card_general));
        root.findViewById(R.id.nx_subnav_game).setOnClickListener(v -> scrollTo(root, R.id.nx_card_game));
        root.findViewById(R.id.nx_subnav_java).setOnClickListener(v -> scrollTo(root, R.id.nx_card_ram));
        root.findViewById(R.id.nx_subnav_appearance).setOnClickListener(v -> scrollTo(root, R.id.nx_card_appearance));
        root.findViewById(R.id.nx_subnav_accounts).setOnClickListener(v ->
                scrollTo(root, R.id.nx_card_accounts));
    }

    private void scrollTo(View root, int cardId) {
        View card = root.findViewById(cardId);
        if (card != null && scroll != null) scroll.smoothScrollTo(0, card.getTop());
    }

    private void setupActions(View root) {
        root.findViewById(R.id.nx_set_edit_args).setOnClickListener(v -> showArgsDialog());
        root.findViewById(R.id.nx_set_save).setOnClickListener(v -> save());
        root.findViewById(R.id.nx_set_restore).setOnClickListener(v -> restoreDefaults());
    }

    // ===================== SKIN DA CONTA =====================

    private void setupAccountSkin(View root) {
        skinPreview = root.findViewById(R.id.nx_set_skin_preview);
        skinAccountLabel = root.findViewById(R.id.nx_set_skin_account);
        chooseSkinButton = root.findViewById(R.id.nx_set_skin_choose);
        resetSkinButton = root.findViewById(R.id.nx_set_skin_reset);
        chooseSkinButton.setOnClickListener(v -> chooseSkinImage());
        resetSkinButton.setOnClickListener(v -> resetSkinImage());
        refreshSkinSection();
    }

    public void refreshAccountSkinSection() {
        refreshSkinSection();
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshSkinSection();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) refreshSkinSection();
    }

    private void refreshSkinSection() {
        if (skinPreview == null || !isAdded()) return;
        Account account = Accounts.getCurrent();
        if (account == null) {
            skinPreview.setImageResource(R.drawable.ic_nx_account);
            skinAccountLabel.setText(R.string.nx_settings_skin_no_account);
            chooseSkinButton.setEnabled(false);
            resetSkinButton.setEnabled(false);
            return;
        }

        chooseSkinButton.setEnabled(true);
        resetSkinButton.setEnabled(true);
        String type = account.authType == git.artdeell.mojo.authenticator.AuthType.MICROSOFT
                ? "Microsoft"
                : account.authType == git.artdeell.mojo.authenticator.AuthType.ELY_BY
                    ? "Ely.by" : "Offline";
        skinAccountLabel.setText(getString(R.string.nx_settings_skin_profile, account.username, type));
        Bitmap face = account.getSkinFace();
        if (face != null && !face.isRecycled()) skinPreview.setImageBitmap(face);
        else skinPreview.setImageResource(R.drawable.ic_nx_account);
    }

    private void chooseSkinImage() {
        if (Accounts.getCurrent() == null) {
            if (getNexusActivity() != null) getNexusActivity().showAccountPicker();
            Toast.makeText(requireContext(), R.string.nx_settings_skin_no_account, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/png");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_SKIN);
        } catch (Exception e) {
            Toast.makeText(requireContext(), R.string.nx_settings_skin_invalid, Toast.LENGTH_LONG).show();
        }
    }

    private void resetSkinImage() {
        Account account = Accounts.getCurrent();
        if (account == null) {
            refreshSkinSection();
            return;
        }
        account.clearCustomSkinFace();
        refreshSkinSection();
        if (getNexusActivity() != null) getNexusActivity().refreshChrome();
        Toast.makeText(requireContext(), R.string.nx_settings_skin_reset_done, Toast.LENGTH_SHORT).show();
    }

    private void importSkinPreview(Uri uri) {
        final Account account = Accounts.getCurrent();
        if (account == null) {
            refreshSkinSection();
            Toast.makeText(requireContext(), R.string.nx_settings_skin_no_account, Toast.LENGTH_SHORT).show();
            return;
        }
        final String accountKey = account.authType.name() + ":" + account.profileId;
        final ContentResolver resolver = requireContext().getContentResolver();
        Toast.makeText(requireContext(), R.string.nx_settings_skin_loading, Toast.LENGTH_SHORT).show();

        MojoApplication.sExecutorService.execute(() -> {
            Bitmap face = null;
            boolean saved = false;
            try {
                face = decodeSkinPreview(resolver, uri);
                account.setCustomSkinFace(face);
                saved = true;
            } catch (Exception ignored) {
                // Arquivo inválido, corrompido ou com dimensões que não são de uma skin Java.
            } finally {
                if (face != null && !face.isRecycled()) face.recycle();
            }

            final boolean success = saved;
            android.app.Activity activity = getActivity();
            if (activity == null) return;
            activity.runOnUiThread(() -> {
                if (!isAdded()) return;
                Account current = Accounts.getCurrent();
                if (current != null && accountKey.equals(current.authType.name() + ":" + current.profileId)) {
                    refreshSkinSection();
                    if (getNexusActivity() != null) getNexusActivity().refreshChrome();
                }
                Toast.makeText(requireContext(),
                        success ? R.string.nx_settings_skin_saved : R.string.nx_settings_skin_invalid,
                        Toast.LENGTH_LONG).show();
            });
        });
    }

    @NonNull
    private static Bitmap decodeSkinPreview(ContentResolver resolver, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = resolver.openInputStream(uri)) {
            if (input == null) throw new IOException("Não foi possível abrir a imagem");
            BitmapFactory.decodeStream(input, null, bounds);
        }
        int sourceWidth = bounds.outWidth;
        int sourceHeight = bounds.outHeight;
        if (sourceWidth < 64 || sourceWidth > 4096 || sourceWidth % 64 != 0
                || (sourceHeight != sourceWidth && sourceHeight != sourceWidth / 2)) {
            throw new IOException("Dimensões de skin incompatíveis");
        }

        int sample = 1;
        while (sourceWidth / sample > 1024) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded;
        try (InputStream input = resolver.openInputStream(uri)) {
            if (input == null) throw new IOException("Não foi possível abrir a imagem");
            decoded = BitmapFactory.decodeStream(input, null, options);
        }
        if (decoded == null || decoded.getWidth() % 64 != 0
                || (decoded.getHeight() != decoded.getWidth()
                    && decoded.getHeight() != decoded.getWidth() / 2)) {
            if (decoded != null) decoded.recycle();
            throw new IOException("Imagem PNG inválida");
        }

        Bitmap normalized = decoded;
        if (decoded.getHeight() == decoded.getWidth() / 2) {
            normalized = Bitmap.createBitmap(decoded.getWidth(), decoded.getWidth(), Bitmap.Config.ARGB_8888);
            new Canvas(normalized).drawBitmap(decoded, 0f, 0f, null);
            decoded.recycle();
        }

        try {
            Bitmap face = new SkinHeadRenderer().render(100, normalized);
            if (face == null) throw new IOException("Não foi possível renderizar a skin");
            return face;
        } finally {
            if (!normalized.isRecycled()) normalized.recycle();
        }
    }

    private void showArgsDialog() {
        EditText edit = new EditText(requireContext());
        edit.setText(javaArgsValue);
        edit.setHint(R.string.nx_settings_args_hint);
        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.nx_settings_java_args)
                .setView(edit)
                .setNegativeButton(R.string.nx_cancel, null)
                .setPositiveButton(R.string.nx_ok, (d, w) -> {
                    javaArgsValue = edit.getText().toString();
                    customArgs.setChecked(!javaArgsValue.isEmpty());
                })
                .create();
        int previousUi = Tools.enterImeFriendlyMode(requireActivity());
        dialog.setOnDismissListener(d -> Tools.exitImeFriendlyMode(requireActivity(), previousUi));
        dialog.show();
        edit.requestFocus();
    }

    // ===================== AÇÕES =====================

    private void save() {
        boolean languageChanged = persist();
        Toast.makeText(requireContext(), R.string.nx_settings_saved, Toast.LENGTH_SHORT).show();
        if (languageChanged) {
            Toast.makeText(requireContext(), R.string.nx_settings_lang_restart, Toast.LENGTH_LONG).show();
            requireActivity().getWindow().getDecorView().postDelayed(
                    () -> { if (isAdded()) requireActivity().recreate(); }, 250);
        }
    }

    /** Grava todas as preferências da tela no SharedPreferences e recarrega o motor. */
    private boolean persist() {
        Context context = requireContext();
        String oldLanguage = NexusPrefs.getString(context, "app_language",
                NexusPrefs.getBool(context, NexusPrefs.ENGINE_KEY_FORCE_ENGLISH, false) ? "en-GB" : "pt-BR");
        int languageIndex = Math.max(0, Math.min(language.getSelectedItemPosition(), LANGUAGE_TAGS.length - 1));
        String selectedLanguage = LANGUAGE_TAGS[languageIndex];
        boolean isEnglish = "en".equalsIgnoreCase(Locale.forLanguageTag(selectedLanguage).getLanguage());
        NexusPrefs.setBool(context, NexusPrefs.KEY_KEEP_SCREEN, keepScreen.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.KEY_CLOSE_LAUNCHER, closeLauncher.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.KEY_FULLSCREEN, fullscreen.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.KEY_NOTIFY_UPDATES, notifyUpdates.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.KEY_NOTIFY_MODS, notifyMods.isChecked());
        NexusPrefs.setInt(context, NexusPrefs.ENGINE_KEY_ALLOCATION, MIN_RAM_MB + ram.getProgress());
        NexusPrefs.setInt(context, NexusPrefs.ENGINE_KEY_RESOLUTION, RES_VALUES[resolution.getSelectedItemPosition()]);
        NexusPrefs.setInt(context, NexusPrefs.ENGINE_KEY_BUTTON_SIZE, Math.max(50, buttonSize.getProgress()));
        NexusPrefs.setInt(context, NexusPrefs.ENGINE_KEY_BUTTON_TRANSPARENCY, buttonTransparency.getProgress());
        NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_FORCE_ENGLISH, isEnglish);
        NexusPrefs.setString(context, "app_language", selectedLanguage);
        NexusPrefs.setString(context, NexusPrefs.ENGINE_KEY_JAVA_ARGS, customArgs.isChecked() ? javaArgsValue : "");
        String rendererValue = RendererChoices.VALUES[renderer.getSelectedItemPosition()];
        NexusPrefs.setString(context, NexusPrefs.ENGINE_KEY_RENDERER, rendererValue);
        // A instância pode ter um renderer próprio (definido pelo auto-switch): atualiza também.
        Instance selected = getNexusActivity() != null ? getNexusActivity().getSelectedInstance() : null;
        if (selected != null) {
            selected.renderer = rendererValue;
            try {
                selected.write();
            } catch (IOException e) {
                Tools.showError(context, e);
            }
        }
        NexusPrefs.setString(context, "downloadSource", downloadSource.getSelectedItemPosition() == 1 ? "bmclapi" : "default");
        NexusPrefs.setBool(context, "use_angle", angle.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_VSYNC, vsync.isChecked());
        NexusPrefs.setBool(context, NexusPrefs.ENGINE_KEY_SUSTAINED, sustained.isChecked());
        NexusPrefs.setBool(context, "verifyManifest", verifyManifest.isChecked());
        NexusPrefs.setBool(context, "checkGameFiles", verifyFiles.isChecked());
        if (!javaRuntimeNames.isEmpty() && java.isEnabled()) {
            String runtimeName = javaRuntimeValues.get(java.getSelectedItemPosition());
            if (!runtimeName.isEmpty()) NexusPrefs.setString(context, NexusPrefs.ENGINE_KEY_RUNTIME, runtimeName);
        }

        NexusPrefs.reloadEngine(context);
        return !oldLanguage.equalsIgnoreCase(selectedLanguage);
    }

    private void restoreDefaults() {
        keepScreen.setChecked(true);
        closeLauncher.setChecked(false);
        fullscreen.setChecked(true);
        notifyUpdates.setChecked(true);
        notifyMods.setChecked(true);
        customArgs.setChecked(false);
        javaArgsValue = "";
        ram.setProgress(Math.max(0, Math.min(1024, maxRamMb) - MIN_RAM_MB));
        resolution.setSelection(0);
        buttonSize.setProgress(100);
        buttonTransparency.setProgress(100);
        angle.setChecked(false);
        vsync.setChecked(true);
        sustained.setChecked(false);
        verifyManifest.setChecked(true);
        verifyFiles.setChecked(true);
        renderer.setSelection(0);
        downloadSource.setSelection(0);
        updateRamLabel();
        updateAppearanceLabels();
        persist();
        Toast.makeText(requireContext(), R.string.nx_settings_restored, Toast.LENGTH_SHORT).show();
    }

    private ArrayAdapter<String> spinnerAdapter(String... values) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), R.layout.item_nx_spinner, values);
        adapter.setDropDownViewResource(R.layout.item_nx_spinner);
        return adapter;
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
