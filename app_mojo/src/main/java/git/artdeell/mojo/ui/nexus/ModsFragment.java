package git.artdeell.mojo.ui.nexus;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import git.artdeell.mojo.R;
import git.artdeell.mojo.JVersionList;
import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.modding.modpacks.api.CommonApi;
import git.artdeell.mojo.modding.modpacks.models.Constants;
import git.artdeell.mojo.modding.modpacks.models.ModDetail;
import git.artdeell.mojo.modding.modpacks.models.ModItem;
import git.artdeell.mojo.modding.modpacks.models.SearchFilters;
import git.artdeell.mojo.modding.modpacks.models.SearchResult;
import git.artdeell.mojo.utils.DownloadUtils;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.HashUtils;

public class ModsFragment extends NexusFragment {
    private static final java.util.Set<String> ACTIVE_DOWNLOADS =
            java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    private static final int REQUEST_INSTALL_MOD = 41;

    private ModAdapter adapter;
    private OnlineModAdapter onlineAdapter;
    private final List<ModAdapter.Row> all = new ArrayList<>();
    private final List<ModItem> onlineAll = new ArrayList<>();
    private final List<ModItem> onlineShown = new ArrayList<>();

    private EditText search;
    private ListView list;
    private TextView empty;
    private TextView versionPill;
    private TextView categoryPill;
    private TextView sortPill;
    private TextView activeCount;
    private TextView totalCount;
    private TextView modeLocal;
    private TextView modeOnline;
    private TextView installManual;
    private View actionBar;

    private Instance instance;
    private File modsDir;
    private String query = "";
    private String rawQuery = "";
    private int category = 0; // 0 todos, 1 ativos, 2 desativados
    private int sort = 0; // 0 nome, 1 recentes
    private int onlineSource = 0; // 0 todos, 1 Modrinth, 2 CurseForge
    private boolean onlineMode;
    private boolean searching;
    private CommonApi commonApi;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable onlineSearch = () -> {
        if (onlineMode) searchOnline(rawQuery);
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_nexus_mods, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        list = view.findViewById(R.id.nx_mods_list);
        empty = view.findViewById(R.id.nx_mods_empty);
        search = view.findViewById(R.id.nx_mods_search);
        versionPill = view.findViewById(R.id.nx_mods_version);
        categoryPill = view.findViewById(R.id.nx_mods_category);
        sortPill = view.findViewById(R.id.nx_mods_sort);
        activeCount = view.findViewById(R.id.nx_mods_active_count);
        totalCount = view.findViewById(R.id.nx_mods_total_count);
        modeLocal = view.findViewById(R.id.nx_mods_mode_local);
        modeOnline = view.findViewById(R.id.nx_mods_mode_online);
        installManual = view.findViewById(R.id.nx_mods_install_manual);
        actionBar = view.findViewById(R.id.nx_mods_action_bar);

        adapter = new ModAdapter(getLayoutInflater(), new ModAdapter.Listener() {
            @Override
            public void onToggle(ModAdapter.Row row, boolean enabled) {
                toggleMod(row, enabled);
            }

            @Override
            public void onDelete(ModAdapter.Row row) {
                confirmDelete(row);
            }
        });
        onlineAdapter = new OnlineModAdapter(getLayoutInflater(), this::installOnlineMod);
        commonApi = new CommonApi(getString(R.string.curseforge_api_key));
        list.setAdapter(adapter);

        modeLocal.setSelected(true);
        modeLocal.setOnClickListener(v -> setOnlineMode(false));
        modeOnline.setOnClickListener(v -> setOnlineMode(true));

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                rawQuery = s.toString().trim();
                query = rawQuery.toLowerCase();
                if (onlineMode) {
                    handler.removeCallbacks(onlineSearch);
                    handler.postDelayed(onlineSearch, 600);
                } else {
                    applyFilter();
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        categoryPill.setOnClickListener(v -> {
            if (onlineMode) {
                onlineSource = (onlineSource + 1) % 3;
                updateSourcePill();
                applyOnlineFilter();
                return;
            }
            category = (category + 1) % 3;
            categoryPill.setText(category == 0 ? R.string.nx_mods_category
                    : category == 1 ? R.string.nx_mods_category_enabled : R.string.nx_mods_category_disabled);
            applyFilter();
        });

        sortPill.setOnClickListener(v -> {
            sort = (sort + 1) % 2;
            sortPill.setText(sort == 0 ? R.string.nx_mods_sort_name : R.string.nx_versions_sort_recent);
            applyFilter();
        });

        installManual.setOnClickListener(v -> pickModFile());
        view.findViewById(R.id.nx_mods_open_folder).setOnClickListener(v -> {
            if (modsDir != null) {
                if (!modsDir.exists()) modsDir.mkdirs();
                Tools.openPath(requireContext(), modsDir, false);
            }
        });
        view.findViewById(R.id.nx_mods_save_play).setOnClickListener(v -> getNexusActivity().launchSelectedInstance());
        view.findViewById(R.id.nx_mods_apply).setOnClickListener(v -> {
            reload();
            Toast.makeText(requireContext(), R.string.nx_mods_applied, Toast.LENGTH_SHORT).show();
        });

        instance = getNexusActivity().getSelectedInstance();
        NexusAnim.enter(view);
        if (instance == null) {
            empty.setText(R.string.nx_mods_no_instance);
            empty.setVisibility(View.VISIBLE);
            installManual.setEnabled(false);
            installManual.setAlpha(0.5f);
            return;
        }
        modsDir = new File(instance.getGameDirectory(), "mods");
        versionPill.setText(getString(R.string.nx_mods_version,
                instance.versionId != null ? instance.versionId : "-"));
        reload();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (hidden) {
            handler.removeCallbacks(onlineSearch);
        } else {
            refreshSelectedInstance();
        }
    }

    public void refreshSelectedInstance() {
        if (!isAdded() || list == null || adapter == null) return;
        NexusActivity activity = getNexusActivity();
        if (activity == null) return;

        Instance selected = activity.getSelectedInstance();
        String oldPath = modsDir != null ? modsDir.getAbsolutePath() : null;
        String newPath = selected != null
                ? new File(selected.getGameDirectory(), "mods").getAbsolutePath() : null;
        instance = selected;
        if (oldPath != null && oldPath.equals(newPath)) {
            if (selected != null) versionPill.setText(getString(R.string.nx_mods_version,
                    selected.versionId != null ? selected.versionId : "-"));
            return;
        }

        modsDir = selected != null ? new File(selected.getGameDirectory(), "mods") : null;
        if (selected == null) {
            all.clear();
            adapter.setRows(new ArrayList<>());
            versionPill.setText(R.string.nx_mods_no_instance);
            installManual.setEnabled(false);
            installManual.setAlpha(0.5f);
            if (!onlineMode) {
                empty.setText(R.string.nx_mods_no_instance);
                empty.setVisibility(View.VISIBLE);
            }
            return;
        }

        versionPill.setText(getString(R.string.nx_mods_version,
                selected.versionId != null ? selected.versionId : "-"));
        installManual.setEnabled(true);
        installManual.setAlpha(1f);
        if (!onlineMode) reload();
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacks(onlineSearch);
        super.onDestroyView();
    }

    // ===================== MODO =====================

    private void setOnlineMode(boolean online) {
        onlineMode = online;
        modeLocal.setSelected(!online);
        modeOnline.setSelected(online);
        if (online) {
            list.setAdapter(onlineAdapter);
            sortPill.setVisibility(View.GONE);
            installManual.setVisibility(View.GONE);
            actionBar.setVisibility(View.GONE);
            updateSourcePill();
            if (onlineAll.isEmpty()) searchOnline(rawQuery);
            else applyOnlineFilter();
        } else {
            list.setAdapter(adapter);
            sortPill.setVisibility(View.VISIBLE);
            installManual.setVisibility(View.VISIBLE);
            actionBar.setVisibility(View.VISIBLE);
            categoryPill.setText(R.string.nx_mods_category);
            applyFilter();
        }
    }

    private void updateSourcePill() {
        categoryPill.setText(onlineSource == 0 ? R.string.nx_mods_source_all
                : onlineSource == 1 ? R.string.nx_mods_source_modrinth
                : R.string.nx_mods_source_curseforge);
    }

    // ===================== ONLINE =====================

    private void searchOnline(String text) {
        if (commonApi == null || searching) return;
        searching = true;
        empty.setText(R.string.nx_mods_searching);
        empty.setVisibility(View.VISIBLE);

        SearchFilters filters = new SearchFilters();
        filters.name = text;
        filters.isModpack = false;
        filters.mcVersion = guessMcVersion();

        new Thread(() -> {
            SearchResult result = commonApi.searchMod(filters, null);
            Activity activity = getActivity();
            if (activity == null) {
                searching = false;
                return;
            }
            activity.runOnUiThread(() -> {
                searching = false;
                if (!isAdded()) return;
                onlineAll.clear();
                if (result != null && result.results != null) {
                    Collections.addAll(onlineAll, result.results);
                }
                applyOnlineFilter();
            });
        }, "Nexus mod search").start();
    }

    /** Tenta descobrir a versão base do Minecraft a partir do id da instância. */
    @Nullable
    private String guessMcVersion() {
        if (instance == null || instance.versionId == null) return null;
        String id = instance.versionId;
        JVersionList known = NexusActivity.getVersionList();
        if (known != null && known.versions != null) {
            String best = null;
            for (JVersionList.Version version : known.versions) {
                if (version.id == null || !id.contains(version.id)) continue;
                if (best == null || version.id.length() > best.length()) best = version.id;
            }
            if (best != null) return best;
        }
        return id.matches("\\d+\\.\\d+(\\.\\d+)?") ? id : null;
    }

    private void applyOnlineFilter() {
        onlineShown.clear();
        for (ModItem item : onlineAll) {
            if (onlineSource == 1 && item.apiSource != Constants.SOURCE_MODRINTH) continue;
            if (onlineSource == 2 && item.apiSource != Constants.SOURCE_CURSEFORGE) continue;
            onlineShown.add(item);
        }
        onlineAdapter.setItems(onlineShown);
        NexusAnim.animateList(list);
        empty.setVisibility(onlineShown.isEmpty() ? View.VISIBLE : View.GONE);
        if (onlineShown.isEmpty()) empty.setText(R.string.nx_mods_online_empty);
    }

    private void installOnlineMod(ModItem item) {
        if (commonApi == null) return;
        Toast.makeText(requireContext(), R.string.nx_mods_searching_versions, Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            ModDetail detail = commonApi.getModDetails(item);
            Activity activity = getActivity();
            if (activity == null) return;
            activity.runOnUiThread(() -> {
                if (isAdded()) showOnlineVersions(detail);
            });
        }, "Nexus mod details").start();
    }

    private void showOnlineVersions(@Nullable ModDetail detail) {
        if (detail == null || detail.versionNames == null || detail.versionNames.length == 0) {
            Toast.makeText(requireContext(), R.string.nx_mods_online_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(detail.title)
                .setItems(detail.versionNames, (dialog, which) -> downloadOnlineMod(detail, which))
                .setNegativeButton(R.string.nx_cancel, null)
                .show();
    }

    private void downloadOnlineMod(ModDetail detail, int index) {
        if (modsDir == null) {
            Toast.makeText(requireContext(), R.string.nx_mods_no_instance, Toast.LENGTH_SHORT).show();
            return;
        }
        String url = detail.versionUrls != null && index < detail.versionUrls.length ? detail.versionUrls[index] : null;
        if (url == null) return;
        String hash = detail.versionHashes != null && index < detail.versionHashes.length ? detail.versionHashes[index] : null;

        String fileName = url.substring(url.lastIndexOf('/') + 1);
        int queryStart = fileName.indexOf('?');
        if (queryStart >= 0) fileName = fileName.substring(0, queryStart);
        fileName = FileUtils.escapeFileName(Uri.decode(fileName));
        if (!fileName.endsWith(".jar")) fileName = fileName + ".jar";

        final File targetDir = modsDir;
        final File destination = new File(targetDir, fileName);
        // Baixa em arquivo temporário: um download interrompido não deixa .jar corrompido na pasta.
        final File partial = new File(targetDir, fileName + ".part");
        final Activity activity = getActivity();
        // Dois downloads do mesmo arquivo dividiriam o mesmo .part.
        if (!ACTIVE_DOWNLOADS.add(destination.getAbsolutePath())) return;
        Toast.makeText(requireContext(), R.string.nx_mods_downloading, Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            try {
                if (!targetDir.exists() && !targetDir.mkdirs()) throw new IOException("mkdirs failed");
                DownloadUtils.downloadFile(url, partial);
                if (hash != null && !HashUtils.compareSHA1(partial, hash)) {
                    // uma segunda tentativa antes de desistir
                    DownloadUtils.downloadFile(url, partial);
                    if (!HashUtils.compareSHA1(partial, hash)) throw new IOException("SHA-1 mismatch");
                }
                if (destination.exists() && !destination.delete()) throw new IOException("delete failed");
                if (!partial.renameTo(destination)) throw new IOException("rename failed");
                if (activity != null) activity.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    reload();
                    Toast.makeText(requireContext(), R.string.nx_mods_install_done, Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                boolean ignored = partial.delete();
                if (activity != null) activity.runOnUiThread(() -> {
                    if (isAdded()) Tools.showError(requireContext(), e);
                });
            } finally {
                ACTIVE_DOWNLOADS.remove(destination.getAbsolutePath());
            }
        }, "Nexus mod download").start();
    }

    // ===================== LOCAL =====================

    private void reload() {
        all.clear();
        if (modsDir != null && modsDir.isDirectory()) {
            File[] files = modsDir.listFiles();
            if (files != null) {
                for (File file : files) {
                    String name = file.getName();
                    if (!name.endsWith(".jar") && !name.endsWith(".disabled")) continue;
                    ModAdapter.Row row = new ModAdapter.Row();
                    row.file = file;
                    row.enabled = name.endsWith(".jar");
                    row.name = displayName(name);
                    all.add(row);
                }
            }
        }
        applyFilter();
    }

    private void applyFilter() {
        List<ModAdapter.Row> shown = new ArrayList<>();
        for (ModAdapter.Row row : all) {
            if (!query.isEmpty() && !row.name.toLowerCase().contains(query)) continue;
            if (category == 1 && !row.enabled) continue;
            if (category == 2 && row.enabled) continue;
            shown.add(row);
        }
        if (sort == 0) {
            Collections.sort(shown, (a, b) -> a.name.compareToIgnoreCase(b.name));
        } else {
            Collections.sort(shown, (a, b) -> Long.compare(b.file.lastModified(), a.file.lastModified()));
        }
        adapter.setRows(shown);
        if (!shown.isEmpty()) NexusAnim.animateList(list);

        int active = 0;
        for (ModAdapter.Row row : all) if (row.enabled) active++;
        activeCount.setText(getString(R.string.nx_mods_active_count, active));
        totalCount.setText(getString(R.string.nx_mods_total_count, all.size()));

        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        if (shown.isEmpty()) empty.setText(R.string.nx_mods_empty);
    }

    private static String displayName(String fileName) {
        String name = fileName;
        if (name.endsWith(".disabled")) name = name.substring(0, name.length() - ".disabled".length());
        if (name.endsWith(".jar")) name = name.substring(0, name.length() - ".jar".length());
        return name;
    }

    private void toggleMod(ModAdapter.Row row, boolean enabled) {
        if (row.file == null) return;
        String name = displayName(row.file.getName()) + ".jar";
        File target = new File(row.file.getParentFile(), enabled ? name : name + ".disabled");
        if (row.file.renameTo(target)) {
            reload();
        } else {
            Toast.makeText(requireContext(), R.string.nx_error, Toast.LENGTH_SHORT).show();
            reload();
        }
    }

    private void confirmDelete(ModAdapter.Row row) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.nx_mods_delete_title)
                .setMessage(getString(R.string.nx_mods_delete_msg, row.file.getName()))
                .setNegativeButton(R.string.nx_cancel, null)
                .setPositiveButton(R.string.nx_delete, (d, w) -> {
                    if (row.file.delete()) reload();
                })
                .show();
    }

    private void pickModFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQUEST_INSTALL_MOD);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_INSTALL_MOD || resultCode != Activity.RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null || modsDir == null) return;
        final Context context = requireContext().getApplicationContext();
        final File targetDir = modsDir;
        MojoApplication.sExecutorService.execute(() -> {
            try {
                if (!targetDir.exists() && !targetDir.mkdirs()) throw new IOException("mkdirs failed");
                String name = FileUtils.escapeFileName(Tools.getFileName(context, uri));
                if (!name.endsWith(".jar")) name = name + ".jar";
                File destination = new File(targetDir, name);
                for (int i = 1; destination.exists(); i++) {
                    destination = new File(targetDir, name.replace(".jar", " (" + i + ").jar"));
                }
                try (InputStream input = context.getContentResolver().openInputStream(uri)) {
                    if (input == null) return;
                    Tools.write(input, destination);
                }
                Activity activity = getActivity();
                if (activity != null) activity.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    reload();
                    Toast.makeText(requireContext(), R.string.nx_mods_applied, Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                Activity activity = getActivity();
                if (activity != null) activity.runOnUiThread(() -> {
                    if (isAdded()) Tools.showError(requireContext(), e);
                });
            }
        });
    }
}
