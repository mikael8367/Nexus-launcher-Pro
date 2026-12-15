package git.artdeell.mojo.ui.nexus;

import android.content.Intent;
import android.graphics.Bitmap;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import git.artdeell.mojo.BaseActivity;
import git.artdeell.mojo.JVersionList;
import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.authenticator.AuthType;
import git.artdeell.mojo.authenticator.accounts.Account;
import git.artdeell.mojo.authenticator.accounts.Accounts;
import git.artdeell.mojo.authenticator.listener.LoginListener;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.game.GameActivity;
import git.artdeell.mojo.instances.DisplayInstance;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.InstanceInstaller;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.modding.fabric.FabricVersion;
import git.artdeell.mojo.modding.fabric.FabriclikeUtils;
import git.artdeell.mojo.modding.forge.ForgelikeUtils;
import git.artdeell.mojo.modding.optifine.OptiFineUtils;
import git.artdeell.mojo.progresskeeper.ProgressKeeper;
import git.artdeell.mojo.tasks.AsyncVersionList;
import git.artdeell.mojo.tasks.mojson.MoJsonDownloader;
import git.artdeell.mojo.tasks.mojson.MoJsonExtras;
import git.artdeell.mojo.utils.lifecycle.ContextExecutor;

/**
 * Shell principal da interface Nexus: barra lateral, cabeçalho, conteúdo (fragments) e barra
 * inferior. Substitui a interface antiga do MojoLauncher.
 */
public class NexusActivity extends BaseActivity {
    public static final int SCREEN_HOME = 0;
    public static final int SCREEN_VERSIONS = 1;
    public static final int SCREEN_MODS = 2;
    public static final int SCREEN_SETTINGS = 3;
    public static final int SCREEN_PERFORMANCE = 4;
    public static final int SCREEN_ABOUT = 5;

    private static final int[] NAV_IDS = {
            R.id.nx_nav_home, R.id.nx_nav_versions, R.id.nx_nav_mods,
            R.id.nx_nav_settings, R.id.nx_nav_performance, R.id.nx_nav_about
    };
    private static final int[] NAV_ICON_IDS = {
            R.id.nx_nav_home_icon, R.id.nx_nav_versions_icon, R.id.nx_nav_mods_icon,
            R.id.nx_nav_settings_icon, R.id.nx_nav_performance_icon, R.id.nx_nav_about_icon
    };
    private static final int[] NAV_TEXT_IDS = {
            R.id.nx_nav_home_text, R.id.nx_nav_versions_text, R.id.nx_nav_mods_text,
            R.id.nx_nav_settings_text, R.id.nx_nav_performance_text, R.id.nx_nav_about_text
    };
    private static final int[] SUBTITLES = {
            R.string.nx_tagline, R.string.nx_versions_subtitle, R.string.nx_mods_subtitle,
            R.string.nx_settings_subtitle, R.string.nx_perf_subtitle, R.string.nx_about_subtitle
    };

    private static volatile JVersionList sVersionList;

    private int currentScreen = SCREEN_HOME;

    private TextView headerTitle;
    private TextView headerSubtitle;
    private TextView accountName;
    private ImageView accountAvatar;
    private String skinRequestKey;
    private TextView bottomVersion;
    private TextView statusText;

    @Nullable
    private Instance selectedInstance;
    private boolean instanceLoaded;
    private boolean launching;
    private boolean refreshingAccount;

    private android.animation.Animator logoGlow;
    private android.animation.Animator logoBreathe;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_nexus);

        headerTitle = findViewById(R.id.nx_header_title);
        headerSubtitle = findViewById(R.id.nx_header_subtitle);
        accountName = findViewById(R.id.nx_account_name);
        accountAvatar = findViewById(R.id.nx_account_avatar);
        bottomVersion = findViewById(R.id.nx_bottom_version);
        statusText = findViewById(R.id.nx_status_text);

        SpannableString title = new SpannableString("Nexus Launcher");
        title.setSpan(new ForegroundColorSpan(ContextCompat.getColor(this, R.color.nx_purple_bright)),
                "Nexus ".length(), title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        headerTitle.setText(title);

        for (int i = 0; i < NAV_IDS.length; i++) {
            final int screen = i;
            findViewById(NAV_IDS[i]).setOnClickListener(v -> showScreen(screen));
        }

        findViewById(R.id.nx_account_button).setOnClickListener(v -> showAccountPicker());
        findViewById(R.id.nx_version_button).setOnClickListener(v -> showVersionPicker());

        logoGlow = NexusAnim.glow(findViewById(R.id.nx_logo_glow));
        logoBreathe = NexusAnim.breathe(findViewById(R.id.nx_logo_glow));
        NexusAnim.enter(findViewById(R.id.nx_sidebar));
        NexusAnim.pressAll(findViewById(R.id.nx_account_button));
        NexusAnim.pressAll(findViewById(R.id.nx_version_button));

        ProgressLayout progress = findViewById(R.id.nx_progress);
        progress.observe(ProgressLayout.DOWNLOAD_GAME);
        progress.observe(ProgressLayout.DOWNLOAD_VERSION_LIST);
        progress.observe(ProgressLayout.AUTHENTICATE);
        ProgressKeeper.addTaskCountListener(progress);

        MoJsonDownloader.prepareSubstitutionMap(getAssets());
        preloadVersionList();
        int screen = savedInstanceState != null ? savedInstanceState.getInt("nx_screen", SCREEN_HOME) : SCREEN_HOME;
        showScreen(screen);
        refreshChrome();
    }

    @Override
    protected void onSaveInstanceState(@androidx.annotation.NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("nx_screen", currentScreen);
    }

    private boolean canTouchUi() {
        return !isFinishing() && !isDestroyed();
    }

    @Override
    protected void onDestroy() {
        if (logoGlow != null) logoGlow.cancel();
        if (logoBreathe != null) logoBreathe.cancel();
        ProgressLayout progress = findViewById(R.id.nx_progress);
        if (progress != null) {
            ProgressKeeper.removeTaskCountListener(progress);
            progress.cleanUpObservers();
        }
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        ContextExecutor.setActivity(this);
        // Reconcilia instaladores de modloader concluídos em segundo plano (Forge/NeoForge/OptiFine).
        InstanceInstaller.postInstallCheck(this);
        // O perfil da instância pode ter mudado após o instalador: descarta o cache.
        instanceLoaded = false;
        refreshChrome();
    }

    @Override
    protected void onPause() {
        ContextExecutor.clearActivity();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (currentScreen != SCREEN_HOME) {
            showScreen(SCREEN_HOME);
        } else {
            super.onBackPressed();
        }
    }

    public void showScreen(int index) {
        if (index < SCREEN_HOME || index > SCREEN_ABOUT) return;
        int previousScreen = currentScreen;
        currentScreen = index;
        updateNavSelection();
        headerSubtitle.setText(SUBTITLES[index]);

        // Reutiliza os fragments já criados. O replace anterior destruía e recriava
        // listas, filtros e componentes sempre que o usuário mudava de aba.
        androidx.fragment.app.FragmentManager manager = getSupportFragmentManager();
        String targetTag = "nx_screen_" + index;
        Fragment target = manager.findFragmentByTag(targetTag);
        Fragment current = manager.findFragmentByTag("nx_screen_" + previousScreen);
        if (current == target && target != null && !target.isHidden()) return;

        androidx.fragment.app.FragmentTransaction transaction = manager.beginTransaction()
                .setReorderingAllowed(true)
                .setCustomAnimations(R.anim.nx_fade_in, R.anim.nx_fade_out);
        if (current != null && current != target && !current.isHidden()) transaction.hide(current);
        if (target == null) {
            target = createFragment(index);
            transaction.add(R.id.nx_content, target, targetTag);
        } else if (target.isHidden()) {
            transaction.show(target);
        }
        transaction.commitAllowingStateLoss();
    }

    private Fragment createFragment(int index) {
        switch (index) {
            case SCREEN_VERSIONS: return new VersionsFragment();
            case SCREEN_MODS: return new ModsFragment();
            case SCREEN_SETTINGS: return new SettingsFragment();
            case SCREEN_PERFORMANCE: return new PerformanceFragment();
            case SCREEN_ABOUT: return new AboutFragment();
            case SCREEN_HOME:
            default: return new HomeFragment();
        }
    }

    private void updateNavSelection() {
        for (int i = 0; i < NAV_IDS.length; i++) {
            boolean selected = i == currentScreen;
            View item = findViewById(NAV_IDS[i]);
            ImageView icon = findViewById(NAV_ICON_IDS[i]);
            TextView text = findViewById(NAV_TEXT_IDS[i]);
            item.setSelected(selected);
            text.setTextColor(ContextCompat.getColor(this, selected ? R.color.nx_white : R.color.nx_text));
            icon.setImageTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(this, selected ? R.color.nx_white : R.color.nx_nav_icon)));
            if (selected) NexusAnim.pulse(item);
        }
    }

    /** Recarrega os dados da instância selecionada a partir do disco. */
    public void reloadSelectedInstance() {
        selectedInstance = Instances.loadSelectedInstance();
        instanceLoaded = true;
    }

    @Nullable
    public Instance getSelectedInstance() {
        if (!instanceLoaded) reloadSelectedInstance();
        return selectedInstance;
    }

    public void onInstanceChanged() {
        instanceLoaded = false;
        refreshChrome();

        // Mantém a aba e seus filtros; apenas atualiza os dados ligados à instância.
        Fragment visible = getSupportFragmentManager().findFragmentByTag("nx_screen_" + currentScreen);
        if (visible instanceof HomeFragment) {
            ((HomeFragment) visible).refreshCurrentInstance();
        } else if (visible instanceof VersionsFragment) {
            ((VersionsFragment) visible).refreshInstalledVersions();
        } else if (visible instanceof ModsFragment) {
            ((ModsFragment) visible).refreshSelectedInstance();
        }
    }

    public void refreshChrome() {
        Account account = Accounts.getCurrent();
        accountName.setText(account != null ? account.username : getString(R.string.nx_account));
        refreshAccountAvatar(account);
        Fragment settingsFragment = getSupportFragmentManager().findFragmentByTag("nx_screen_" + SCREEN_SETTINGS);
        if (settingsFragment instanceof SettingsFragment && !settingsFragment.isHidden()) {
            ((SettingsFragment) settingsFragment).refreshAccountSkinSection();
        }

        Instance instance = getSelectedInstance();
        View statusDot = findViewById(R.id.nx_status_dot);
        if (instance != null) {
            bottomVersion.setText("Minecraft " + (instance.versionId != null ? instance.versionId : "?"));
            statusText.setText(R.string.nx_ready);
            statusDot.setBackgroundResource(R.drawable.nx_bg_status_dot);
        } else {
            bottomVersion.setText(R.string.nx_no_version);
            statusText.setText(R.string.nx_no_instance);
            statusDot.setBackgroundResource(R.drawable.nx_bg_status_dot_off);
        }
    }

    /**
     * Mostra a cabeça da skin em contas online. Contas offline não possuem uma skin
     * vinculada ao perfil, então mantêm o ícone padrão sem fazer requisições externas.
     */
    private void refreshAccountAvatar(@Nullable Account account) {
        if (account == null) {
            accountAvatar.setImageResource(R.drawable.ic_nx_account);
            skinRequestKey = null;
            return;
        }

        Bitmap cachedFace = account.getSkinFace();
        if (cachedFace != null && !cachedFace.isRecycled()) {
            accountAvatar.setImageBitmap(cachedFace);
            return;
        }

        accountAvatar.setImageResource(R.drawable.ic_nx_account);
        if (account.isLocal()) {
            skinRequestKey = account.authType.name() + ":" + account.profileId;
            return;
        }

        final String requestKey = account.authType.name() + ":" + account.profileId;
        if (requestKey.equals(skinRequestKey)) return;
        skinRequestKey = requestKey;

        // O download da skin ocorre fora da thread principal para não travar a interface.
        MojoApplication.sExecutorService.execute(() -> {
            try {
                account.updateSkinFace();
                Bitmap downloadedFace = account.getSkinFace();
                runOnUiThread(() -> {
                    if (!canTouchUi()) return;
                    Account current = Accounts.getCurrent();
                    if (current == null || current.authType != account.authType
                            || !requestKey.equals(current.authType.name() + ":" + current.profileId)) return;
                    if (downloadedFace != null && !downloadedFace.isRecycled()) {
                        accountAvatar.setImageBitmap(downloadedFace);
                    }
                });
            } catch (Exception ignored) {
                // Mantém o ícone padrão se o serviço de skin estiver indisponível.
            }
        });
    }

    // ======================= INICIAR JOGO =======================

    public void launchSelectedInstance() {
        launchSelectedInstance(true);
    }

    private void launchSelectedInstance(boolean allowRefresh) {
        Instance instance = getSelectedInstance();
        if (instance == null) {
            // Cria/seleciona uma instância inicial em vez de simplesmente não fazer nada.
            try {
                Instances.loadDisplay();
                reloadSelectedInstance();
                instance = getSelectedInstance();
                refreshChrome();
            } catch (IOException e) {
                Tools.showError(this, e);
                return;
            }
        }
        if (instance == null) {
            Toast.makeText(this, R.string.nx_no_instance, Toast.LENGTH_SHORT).show();
            return;
        }
        Account account = Accounts.getCurrent();
        if (account == null) {
            Toast.makeText(this, R.string.nx_account, Toast.LENGTH_SHORT).show();
            showAccountPicker();
            return;
        }
        if (allowRefresh && isAccountExpired(account)) {
            refreshAccount(account);
            return;
        }
        String versionId = MoJsonExtras.normalizeVersionId(instance.versionId);
        JVersionList.Version version = MoJsonExtras.getListedVersion(versionId);
        if (launching) return;
        launching = true;
        if (NexusPrefs.getBool(this, NexusPrefs.KEY_MEM_CLEAN, true)) System.gc();
        new MoJsonDownloader().start(getAssets(), version, versionId, new LaunchDoneListener(versionId));
    }

    private class LaunchDoneListener implements MoJsonExtras.DoneListener {
        private final String versionId;

        LaunchDoneListener(String versionId) {
            this.versionId = versionId;
        }

        @Override
        public void onDownloadDone(File[] classpath) {
            runOnUiThread(() -> {
                launching = false;
                if (!canTouchUi()) return;
                Intent intent = new Intent(NexusActivity.this, GameActivity.class);
                intent.putExtra(GameActivity.INTENT_LAUNCH_VERSION, versionId);
                intent.putExtra(GameActivity.INTENT_LAUNCH_CLASSPATH, classpath);
                intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                if (NexusPrefs.getBool(NexusActivity.this, NexusPrefs.KEY_CLOSE_LAUNCHER, false)) {
                    finish();
                }
            });
        }

        @Override
        public void onDownloadFailed(Throwable throwable) {
            runOnUiThread(() -> {
                launching = false;
                if (canTouchUi()) Tools.showError(NexusActivity.this, throwable, true);
            });
        }
    }

    private static boolean isAccountExpired(Account account) {
        return account.expiresAt > 0 && account.expiresAt < System.currentTimeMillis() + 60_000L;
    }

    /** Renova o token da conta em segundo plano e então inicia o jogo. */
    private void refreshAccount(Account account) {
        if (refreshingAccount) return;
        if (account.authType == null || !account.authType.requiresLogin()
                || account.refreshToken == null || account.refreshToken.equals("0")) {
            // Não é possível renovar: segue com o token atual.
            launchSelectedInstance(false);
            return;
        }
        refreshingAccount = true;
        Toast.makeText(this, R.string.nx_account_refreshing, Toast.LENGTH_SHORT).show();
        account.authType.createAuth().refreshAccount(new LoginListener() {
            @Override
            public void onLoginDone(Account refreshedAccount) {
                refreshingAccount = false;
                if (!canTouchUi()) return;
                Accounts.setCurrent(refreshedAccount);
                refreshChrome();
                launchSelectedInstance(false);
            }

            @Override
            public void onLoginError(Throwable errorMessage) {
                refreshingAccount = false;
                if (canTouchUi()) Tools.showError(NexusActivity.this, errorMessage);
            }

            @Override
            public void onLoginProgress(int step) {
            }

            @Override
            public void setMaxLoginProgress(int max) {
            }
        }, account);
    }

    // ======================= INSTALAR VERSÃO =======================

    /** Mostra todos os modloaders suportados pelo motor para a versão escolhida. */
    public void showLoaderChooser(JVersionList.Version version) {
        String[] options = {
                getString(R.string.nx_loader_vanilla),
                "Fabric",
                "Quilt",
                "Legacy Fabric",
                getString(R.string.nx_loader_forge),
                "NeoForge",
                getString(R.string.nx_loader_optifine)
        };
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.nx_loader_title, version.id))
                .setItems(options, (dialog, which) -> requestInstanceName(version.id, instanceName -> {
                    switch (which) {
                        case 0: installVersionNamed(version, instanceName); break;
                        case 1: installFabriclike(version, FabriclikeUtils.FABRIC_UTILS, instanceName); break;
                        case 2: installFabriclike(version, FabriclikeUtils.QUILT_UTILS, instanceName); break;
                        case 3: installFabriclike(version, FabriclikeUtils.LEGACY_FABRIC_UTILS, instanceName); break;
                        case 4: installForgelike(version, ForgelikeUtils.FORGE_UTILS, instanceName); break;
                        case 5: installForgelike(version, ForgelikeUtils.NEOFORGE_UTILS, instanceName); break;
                        case 6: installOptiFine(version, instanceName); break;
                    }
                }))
                .setNegativeButton(R.string.nx_cancel, null)
                .show();
    }

    private void postLoaderUnavailable(String loader, String versionId) {
        runOnUiThread(() -> {
            if (!canTouchUi()) return;
            Toast.makeText(this, getString(R.string.nx_loader_unavailable, loader, versionId), Toast.LENGTH_LONG).show();
        });
    }

    private void postLoaderError(Throwable throwable) {
        runOnUiThread(() -> {
            if (canTouchUi()) Tools.showError(this, throwable);
        });
    }

    private void installFabriclike(JVersionList.Version version, FabriclikeUtils utils, String instanceName) {
        Toast.makeText(this, getString(R.string.nx_loader_installing, utils.getName()), Toast.LENGTH_SHORT).show();
        MojoApplication.sExecutorService.execute(() -> {
            try {
                FabricVersion[] loaders = utils.downloadLoaderVersions(version.id);
                if (loaders == null || loaders.length == 0) {
                    postLoaderUnavailable(utils.getName(), version.id);
                    return;
                }
                String installedId = utils.install(version.id, loaders[0].version);
                if (installedId == null) {
                    postLoaderUnavailable(utils.getName(), version.id);
                    return;
                }
                Instance instance = Instances.createInstance(setter -> {
                    setter.name = instanceName;
                    setter.versionId = installedId;
                    setter.sharedData = true;
                }, installedId);
                Instances.setSelectedInstance(instance);
                new MoJsonDownloader().start(getAssets(), null, installedId, new MoJsonExtras.DoneListener() {
                    @Override
                    public void onDownloadDone(File[] classpath) {
                    }

                    @Override
                    public void onDownloadFailed(Throwable throwable) {
                        postLoaderError(throwable);
                    }
                });
                runOnUiThread(() -> {
                    onInstanceChanged();
                    Toast.makeText(NexusActivity.this, R.string.nx_versions_installed, Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                postLoaderError(e);
            }
        });
    }

    private void installForgelike(JVersionList.Version version, ForgelikeUtils utils, String instanceName) {
        Toast.makeText(this, getString(R.string.nx_loader_installing, utils.getName()), Toast.LENGTH_SHORT).show();
        MojoApplication.sExecutorService.execute(() -> {
            try {
                List<String> versions = utils.downloadVersions();
                String best = null;
                if (versions != null) {
                    for (String candidate : versions) {
                        if (!version.id.equals(utils.processVersionString(candidate))) continue;
                        best = candidate;
                        if (utils.isVersionOrderInversed()) break;
                    }
                }
                if (best == null) {
                    postLoaderUnavailable(utils.getName(), version.id);
                    return;
                }
                InstanceInstaller installer = utils.createInstaller(best);
                if (installer == null) {
                    postLoaderUnavailable(utils.getName(), version.id);
                    return;
                }
                Instance instance = Instances.createInstance(setter -> {
                    setter.name = instanceName;
                    setter.versionId = version.id;
                    setter.sharedData = true;
                    setter.installer = installer;
                }, version.id + "-" + utils.getName());
                Instances.setSelectedInstance(instance);
                installer.start();
                runOnUiThread(() -> {
                    onInstanceChanged();
                    Toast.makeText(NexusActivity.this, R.string.nx_loader_installer_started, Toast.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                postLoaderError(e);
            }
        });
    }

    private void installOptiFine(JVersionList.Version version, String instanceName) {
        Toast.makeText(this, getString(R.string.nx_loader_installing, "OptiFine"), Toast.LENGTH_SHORT).show();
        MojoApplication.sExecutorService.execute(() -> {
            try {
                OptiFineUtils.OptiFineVersions versions = OptiFineUtils.downloadOptiFineVersions();
                if (versions == null || versions.gameVersions == null || versions.optifineVersions == null) {
                    postLoaderUnavailable("OptiFine", version.id);
                    return;
                }
                int index = versions.gameVersions.indexOf(version.id);
                if (index == -1) {
                    // Tolerância a prefixos/sufixos no cabeçalho da página (ex.: "Minecraft 1.12.2").
                    for (int i = 0; i < versions.gameVersions.size(); i++) {
                        String listed = versions.gameVersions.get(i);
                        if (listed != null && listed.endsWith(version.id)) {
                            index = i;
                            break;
                        }
                    }
                }
                if (index == -1 || versions.optifineVersions.size() <= index
                        || versions.optifineVersions.get(index).isEmpty()) {
                    postLoaderUnavailable("OptiFine", version.id);
                    return;
                }
                OptiFineUtils.OptiFineVersion optifine = versions.optifineVersions.get(index).get(0);
                InstanceInstaller installer = OptiFineUtils.createInstaller(optifine);
                Instance instance = Instances.createInstance(setter -> {
                    setter.name = instanceName;
                    setter.versionId = version.id;
                    setter.sharedData = true;
                    setter.installer = installer;
                }, version.id + "-OptiFine");
                Instances.setSelectedInstance(instance);
                // O instalador do OptiFine exige o jar vanilla já presente em
                // .minecraft/versions/<id>/<id>.jar (user.home do instalador):
                // baixa a versão base antes de lançar o instalador GUI.
                new MoJsonDownloader().start(getAssets(), version, version.id, new MoJsonExtras.DoneListener() {
                    @Override
                    public void onDownloadDone(File[] classpath) {
                        installer.start();
                        runOnUiThread(() -> {
                            onInstanceChanged();
                            Toast.makeText(NexusActivity.this, R.string.nx_loader_installer_started, Toast.LENGTH_LONG).show();
                        });
                    }

                    @Override
                    public void onDownloadFailed(Throwable throwable) {
                        postLoaderError(throwable);
                    }
                });
            } catch (Exception e) {
                postLoaderError(e);
            }
        });
    }

    public void installVersion(JVersionList.Version version) {
        requestInstanceName(version.id, instanceName -> installVersionNamed(version, instanceName));
    }

    private void installVersionNamed(JVersionList.Version version, String instanceName) {
        Toast.makeText(this, R.string.nx_versions_installing, Toast.LENGTH_SHORT).show();
        new MoJsonDownloader().start(getAssets(), version, version.id, new MoJsonExtras.DoneListener() {
            @Override
            public void onDownloadDone(File[] classpath) {
                try {
                    Instance instance = Instances.createInstance(setter -> {
                        setter.name = instanceName;
                        setter.versionId = version.id;
                        setter.sharedData = true;
                    }, version.id);
                    Instances.setSelectedInstance(instance);
                    runOnUiThread(() -> {
                        onInstanceChanged();
                        Toast.makeText(NexusActivity.this, R.string.nx_versions_installed, Toast.LENGTH_SHORT).show();
                    });
                } catch (IOException e) {
                    runOnUiThread(() -> Tools.showError(NexusActivity.this, e));
                }
            }

            @Override
            public void onDownloadFailed(Throwable throwable) {
                runOnUiThread(() -> Tools.showError(NexusActivity.this, throwable, true));
            }
        });
    }

    private interface InstanceNameCallback {
        void onNameConfirmed(String name);
    }

    /** Exige um nome explícito antes de iniciar qualquer instalação. */
    private void requestInstanceName(String suggestedName, InstanceNameCallback callback) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.nx_instance_name_hint);
        input.setText(suggestedName);
        input.setSelection(input.length());
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.nx_instance_name_title)
                .setMessage(R.string.nx_instance_name_message)
                .setView(input)
                .setNegativeButton(R.string.nx_cancel, null)
                .setPositiveButton(R.string.nx_ok, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                input.setError(getString(R.string.nx_instance_name_required));
                return;
            }
            try {
                for (Instance installed : Instances.loadAllInstances()) {
                    if (name.equalsIgnoreCase(installed.name)) {
                        input.setError(getString(R.string.nx_instance_name_duplicate));
                        return;
                    }
                }
            } catch (IOException e) {
                Tools.showError(this, e);
                return;
            }
            dialog.dismiss();
            callback.onNameConfirmed(name);
        }));
        dialog.show();
    }

    // ======================= SELETORES =======================

    public void showVersionPicker() {
        try {
            List<DisplayInstance> instances = Instances.loadDisplay().list;
            String[] names = new String[instances.size()];
            for (int i = 0; i < instances.size(); i++) {
                DisplayInstance instance = instances.get(i);
                names[i] = instance.name + "  •  " + instance.versionId;
            }
            AlertDialog.Builder builder = new AlertDialog.Builder(this)
                    .setTitle(R.string.nx_dialog_versions)
                    .setItems(names, (dialog, which) -> {
                        Instances.setSelectedInstance(instances.get(which));
                        onInstanceChanged();
                    })
                    .setNegativeButton(R.string.nx_cancel, null)
                    .setNeutralButton(R.string.nx_dialog_create_instance, (dialog, which) -> {
                        try {
                            Instance instance = Instances.createDefaultInstance();
                            Instances.setSelectedInstance(instance);
                            onInstanceChanged();
                        } catch (IOException e) {
                            Tools.showError(this, e);
                        }
                    });
            if (names.length == 0) builder.setMessage(R.string.nx_no_instance);
            builder.show();
        } catch (IOException e) {
            Tools.showError(this, e);
        }
    }

    public void showAccountPicker() {
        View content = getLayoutInflater().inflate(R.layout.dialog_nexus_accounts, null);
        ListView list = content.findViewById(R.id.nx_accounts_list);
        TextView empty = content.findViewById(R.id.nx_accounts_empty);

        AccountAdapter adapter = new AccountAdapter(getLayoutInflater(), new AccountAdapter.Listener() {
            @Override
            public void onSelect(Account account) {
                Accounts.setCurrent(account);
                refreshChrome();
                Toast.makeText(NexusActivity.this,
                        getString(R.string.nx_account_selected, account.username), Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDelete(Account account) {
                new AlertDialog.Builder(NexusActivity.this)
                        .setTitle(R.string.nx_account_delete_title)
                        .setMessage(getString(R.string.nx_account_delete_msg, account.username))
                        .setNegativeButton(R.string.nx_cancel, null)
                        .setPositiveButton(R.string.nx_delete, (d, w) -> {
                            Accounts.delete(account);
                            List<Account> accounts = loadAccounts();
                            ((AccountAdapter) list.getAdapter()).setAccounts(accounts);
                            empty.setVisibility(accounts.isEmpty() ? View.VISIBLE : View.GONE);
                            refreshChrome();
                        })
                        .show();
            }
        });

        List<Account> accounts = loadAccounts();
        adapter.setAccounts(accounts);
        list.setAdapter(adapter);
        empty.setVisibility(accounts.isEmpty() ? View.VISIBLE : View.GONE);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.nx_dialog_accounts)
                .setView(content)
                .setNegativeButton(R.string.nx_close, null)
                .create();

        content.findViewById(R.id.nx_account_add_microsoft).setOnClickListener(v -> {
            dialog.dismiss();
            OAuthLoginActivity.start(this, AuthType.MICROSOFT, createLoginListener());
        });
        content.findViewById(R.id.nx_account_add_elyby).setOnClickListener(v -> {
            dialog.dismiss();
            OAuthLoginActivity.start(this, AuthType.ELY_BY, createLoginListener());
        });
        content.findViewById(R.id.nx_account_add_offline).setOnClickListener(v -> {
            dialog.dismiss();
            showOfflineAccountDialog();
        });
        dialog.show();
    }

    private List<Account> loadAccounts() {
        try {
            return Accounts.load().accounts;
        } catch (IOException e) {
            Tools.showError(this, e);
            return new ArrayList<>();
        }
    }

    private LoginListener createLoginListener() {
        return new LoginListener() {
            @Override
            public void onLoginDone(Account account) {
                if (!canTouchUi()) return;
                Accounts.setCurrent(account);
                refreshChrome();
                Toast.makeText(NexusActivity.this,
                        getString(R.string.nx_dialog_login_done, account.username), Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onLoginError(Throwable errorMessage) {
                if (canTouchUi()) Tools.showError(NexusActivity.this, errorMessage);
            }

            @Override
            public void onLoginProgress(int step) {
            }

            @Override
            public void setMaxLoginProgress(int max) {
            }
        };
    }

    private void showOfflineAccountDialog() {
        EditText edit = new EditText(this);
        edit.setHint(R.string.nx_account_username);
        edit.setSingleLine();
        edit.setTextColor(ContextCompat.getColor(this, R.color.nx_text));
        edit.setHintTextColor(ContextCompat.getColor(this, R.color.nx_text_muted));
        edit.setBackgroundResource(R.drawable.nx_bg_search);
        int pad = (int) NexusAnim.dp(this, 12);
        edit.setPadding(pad, pad, pad, pad);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.nx_account_offline_title)
                .setView(edit)
                .setNegativeButton(R.string.nx_cancel, null)
                .setPositiveButton(R.string.nx_ok, (d, w) -> {
                    String name = edit.getText().toString().trim();
                    if (name.isEmpty()) return;
                    try {
                        Account account = Accounts.create(acc -> {
                            acc.username = name;
                            acc.authType = AuthType.LOCAL;
                            acc.accessToken = "0";
                            acc.refreshToken = "0";
                            acc.profileId = UUID.nameUUIDFromBytes(
                                    ("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)).toString();
                        });
                        Accounts.setCurrent(account);
                        refreshChrome();
                        Toast.makeText(this, getString(R.string.nx_account_created, name), Toast.LENGTH_SHORT).show();
                    } catch (IOException e) {
                        Tools.showError(this, e);
                    }
                })
                .create();
        int previousUi = Tools.enterImeFriendlyMode(this);
        dialog.setOnDismissListener(d -> Tools.exitImeFriendlyMode(this, previousUi));
        dialog.show();
        edit.requestFocus();
    }

    // ======================= LISTA DE VERSÕES =======================

    private void preloadVersionList() {
        if (sVersionList != null) {
            ExtraCore.setValue(ExtraConstants.RELEASE_TABLE, sVersionList);
            return;
        }
        new AsyncVersionList().getVersionList(list -> {
            if (list == null) return;
            sVersionList = list;
            ExtraCore.setValue(ExtraConstants.RELEASE_TABLE, list);
        });
    }

    @Nullable
    public static JVersionList getVersionList() {
        return sVersionList;
    }

    public static void setVersionList(JVersionList list) {
        sVersionList = list;
    }
}
