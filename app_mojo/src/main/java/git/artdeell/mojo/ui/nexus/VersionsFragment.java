package git.artdeell.mojo.ui.nexus;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.lukagejak.horizon.HorizonActivity;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import git.artdeell.mojo.JVersionList;
import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.tasks.AsyncVersionList;

public class VersionsFragment extends NexusFragment {
    private VersionAdapter adapter;
    private final List<VersionAdapter.Row> all = new ArrayList<>();
    private final TextView[] chips = new TextView[7];
    private static final String STARLING_PACKAGE = "io.github.juanluci.starling";
    private static final String STARLING_URL = "https://github.com/starling-client/starling/releases/latest";
    // Horizon embutido: motor nativo (libhorizon.so) dentro deste APK, extraído no
    // build do APK oficial pinado — ver embedHorizonEngine em app_mojo/build.gradle
    // e HORIZON_NOTICE.md. Nova versão embutida = atualizar URL/hash lá e o texto
    // nx_horizon_subtitle em nexus_strings.xml.

    private TextView emptyView;
    private TextView sortButton;
    private TextView typeButton;
    private ListView listView;
    private String query = "";
    private int filter = 0;
    private int typeFilter = 0;
    private int sort = 0;
    private int lastShownCount = -1;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_nexus_versions, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        ListView list = view.findViewById(R.id.nx_versions_list);
        listView = list;
        emptyView = view.findViewById(R.id.nx_versions_empty);
        sortButton = view.findViewById(R.id.nx_versions_sort);
        typeButton = view.findViewById(R.id.nx_versions_type);

        // Hero e cards de clientes vão no header da lista (rolam junto com ela):
        // assim a lista ocupa a tela toda menos os filtros, em qualquer orientação.
        View headerView = getLayoutInflater().inflate(R.layout.fragment_nexus_versions_header, list, false);
        list.addHeaderView(headerView, null, false);

        adapter = new VersionAdapter(getLayoutInflater(), this::onAction);
        list.setAdapter(adapter);

        list.setOnItemLongClickListener((parent, v, position, id) -> {
            int dataPosition = position - list.getHeaderViewsCount();
            if (dataPosition < 0 || dataPosition >= adapter.getCount()) return true;
            VersionAdapter.Row row = adapter.getItem(dataPosition);
            if (getNexusActivity() == null) return true;
            if (row.installed) showInstanceActions(row);
            else showLoaderChooser(row);
            return true;
        });

        EditText search = view.findViewById(R.id.nx_versions_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                query = s.toString().trim().toLowerCase();
                applyFilter();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        chips[0] = view.findViewById(R.id.nx_chip_all);
        chips[1] = view.findViewById(R.id.nx_chip_vanilla);
        chips[2] = view.findViewById(R.id.nx_chip_forge);
        chips[3] = view.findViewById(R.id.nx_chip_neoforge);
        chips[4] = view.findViewById(R.id.nx_chip_fabric);
        chips[5] = view.findViewById(R.id.nx_chip_quilt);
        chips[6] = view.findViewById(R.id.nx_chip_optifine);
        for (int i = 0; i < chips.length; i++) {
            final int index = i;
            chips[i].setOnClickListener(v -> {
                filter = index;
                updateChips();
                applyFilter();
            });
        }
        updateChips();

        sortButton.setOnClickListener(v -> {
            sort = (sort + 1) % 3;
            sortButton.setText(sort == 0 ? R.string.nx_versions_sort_recent
                    : sort == 1 ? R.string.nx_versions_sort_old : R.string.nx_versions_sort_name);
            applyFilter();
        });

        typeButton.setOnClickListener(v -> {            PopupMenu menu = new PopupMenu(v.getContext(), v);
            menu.getMenu().add(0, 0, 0, R.string.nx_versions_type_all);
            menu.getMenu().add(0, 1, 1, R.string.nx_versions_type_release);
            menu.getMenu().add(0, 2, 2, R.string.nx_versions_type_snapshot);
            menu.getMenu().add(0, 3, 3, R.string.nx_versions_type_beta);
            menu.getMenu().add(0, 4, 4, R.string.nx_versions_type_alpha);
            menu.setOnMenuItemClickListener(item -> {
                typeFilter = item.getItemId();
                typeButton.setText(typeLabel());
                typeButton.setSelected(typeFilter != 0);
                applyFilter();
                return true;
            });
            menu.show();
        });

        loadVersions();
        TextView starlingButton = headerView.findViewById(R.id.nx_starling_download);
        TextView horizonButton = headerView.findViewById(R.id.nx_horizon_download);
        boolean starlingInstalled = isInstalled(STARLING_PACKAGE);
        boolean horizonSupported = Build.VERSION.SDK_INT >= 29 && isArm64();
        starlingButton.setText(starlingInstalled ? R.string.nx_open : R.string.nx_starling_download);
        horizonButton.setText(horizonSupported ? R.string.nx_horizon_play : R.string.nx_horizon_unsupported);
        View.OnClickListener starling = v -> openNativeClient(STARLING_PACKAGE, STARLING_URL);
        View.OnClickListener horizon = v -> openEmbeddedHorizon(horizonSupported);
        headerView.findViewById(R.id.nx_starling_card).setOnClickListener(starling);
        starlingButton.setOnClickListener(starling);
        headerView.findViewById(R.id.nx_horizon_card).setOnClickListener(horizon);
        horizonButton.setOnClickListener(horizon);
        NexusAnim.enter(view);
    }

    private boolean isInstalled(String packageName) {
        try {
            return requireContext().getPackageManager().getLaunchIntentForPackage(packageName) != null;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isArm64() {
        for (String abi : Build.SUPPORTED_ABIS) {
            if ("arm64-v8a".equals(abi)) return true;
        }
        return false;
    }

    /** Abre o Horizon embutido: motor nativo neste APK, sem instalar outro app. */
    private void openEmbeddedHorizon(boolean supported) {
        if (!supported) {
            Toast.makeText(requireContext(), R.string.nx_horizon_unsupported, Toast.LENGTH_LONG).show();
            return;
        }
        try {
            File lib = new File(requireContext().getApplicationInfo().nativeLibraryDir, "libhorizon.so");
            if (!lib.exists()) {
                Toast.makeText(requireContext(), R.string.nx_horizon_missing_lib, Toast.LENGTH_LONG).show();
                return;
            }
            startActivity(new Intent(requireContext(), HorizonActivity.class));
        } catch (Exception e) {
            Toast.makeText(requireContext(), R.string.nx_horizon_missing_lib, Toast.LENGTH_LONG).show();
        }
    }

    /** Abre o cliente nativo se estiver instalado; senão leva para o download. */
    private void openNativeClient(String packageName, String releasesUrl) {
        try {
            Intent launch = requireContext().getPackageManager().getLaunchIntentForPackage(packageName);
            if (launch != null) {
                startActivity(launch);
                return;
            }
        } catch (Exception ignored) {
        }
        Toast.makeText(requireContext(), R.string.nx_client_not_installed, Toast.LENGTH_SHORT).show();
        openUrl(releasesUrl);
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Tools.showError(requireContext(), e);
        }
    }

    private int typeLabel() {
        switch (typeFilter) {
            case 1: return R.string.nx_versions_type_release;
            case 2: return R.string.nx_versions_type_snapshot;
            case 3: return R.string.nx_versions_type_beta;
            case 4: return R.string.nx_versions_type_alpha;
            case 0:
            default: return R.string.nx_versions_type_all;
        }
    }

    private void updateChips() {
        for (int i = 0; i < chips.length; i++) {
            if (chips[i] != null) chips[i].setSelected(i == filter);
        }
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) refreshInstalledVersions();
    }

    public void refreshInstalledVersions() {
        if (!isAdded() || adapter == null || emptyView == null) return;
        JVersionList cached = NexusActivity.getVersionList();
        if (cached == null) {
            loadVersions();
            return;
        }
        List<Instance> local = new ArrayList<>();
        try {
            local.addAll(Instances.loadAllInstances());
        } catch (IOException ignored) {
        }
        build(cached, local);
    }

    private void loadVersions() {
        emptyView.setText(R.string.nx_versions_loading);
        // Leitura das instâncias locais é IO de disco: fora da thread principal
        // (travava a abertura da aba em armazenamento lento).
        MojoApplication.sExecutorService.execute(() -> {
            final List<Instance> local = new ArrayList<>();
            try {
                local.addAll(Instances.loadAllInstances());
            } catch (IOException ignored) {
            }

            JVersionList cached = NexusActivity.getVersionList();
            if (cached != null) {
                NexusActivity activity = getNexusActivity();
                if (activity == null) return;
                activity.runOnUiThread(() -> {
                    if (emptyView == null || !isAdded()) return;
                    build(cached, local);
                });
                return;
            }

            new AsyncVersionList().getVersionList(list -> {
                if (list != null) {
                    NexusActivity.setVersionList(list);
                    ExtraCore.setValue(ExtraConstants.RELEASE_TABLE, list);
                }
                NexusActivity activity = getNexusActivity();
                if (activity == null) return;
                activity.runOnUiThread(() -> {
                    if (emptyView == null) return;
                    if (list == null) {
                        emptyView.setText(R.string.nx_versions_error);
                    } else {
                        build(list, local);
                    }
                });
            });
        });
    }

    private void build(JVersionList list, List<Instance> local) {
        Map<String, Instance> installed = new HashMap<>();
        for (Instance instance : local) installed.put(instance.versionId, instance);

        String latestRelease = list.latest != null ? list.latest.get("release") : null;
        Set<String> seen = new HashSet<>();
        Set<String> representedInstances = new HashSet<>();
        all.clear();

        if (list.versions != null) {
            for (JVersionList.Version version : list.versions) {
                if (version.id == null || !seen.add(version.id)) continue;
                VersionAdapter.Row row = new VersionAdapter.Row();
                row.id = version.id;
                row.type = version.type;
                row.releaseTime = version.releaseTime != null ? version.releaseTime : "";
                row.size = version.size;
                Instance installedInstance = installed.get(version.id);
                row.installed = installedInstance != null;
                row.instanceName = installedInstance != null ? installedInstance.name : null;
                if (row.instanceName != null) representedInstances.add(row.instanceName);
                row.latest = version.id.equals(latestRelease);
                all.add(row);
            }
        }

        // Instâncias locais restantes: modloaders e cópias duplicadas da mesma versão.
        for (Instance instance : local) {
            if (instance.versionId == null || representedInstances.contains(instance.name)) continue;
            VersionAdapter.Row row = new VersionAdapter.Row();
            row.id = instance.versionId;
            row.installed = true;
            row.instanceName = instance.name;
            row.releaseTime = "";
            all.add(row);
        }

        applyFilter();
    }

    private void applyFilter() {
        List<VersionAdapter.Row> shown = new ArrayList<>();
        for (VersionAdapter.Row row : all) {
            if (query != null && !query.isEmpty() && !row.id.toLowerCase().contains(query)) continue;
            if (!matchesFilter(row)) continue;
            if (!matchesType(row)) continue;
            shown.add(row);
        }

        if (sort == 0) {
            Collections.sort(shown, (a, b) -> b.releaseTime.compareTo(a.releaseTime));
        } else if (sort == 1) {
            Collections.sort(shown, (a, b) -> a.releaseTime.compareTo(b.releaseTime));
        } else {
            Collections.sort(shown, (a, b) -> a.id.compareToIgnoreCase(b.id));
        }

        adapter.setRows(shown);
        if (!shown.isEmpty() && shown.size() > lastShownCount) NexusAnim.animateList(listView);
        lastShownCount = shown.size();
        emptyView.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        if (shown.isEmpty()) emptyView.setText(R.string.nx_versions_empty);
    }

    private boolean matchesFilter(VersionAdapter.Row row) {
        String id = row.id.toLowerCase();
        // A lista remota só tem versões vanilla (ex.: "1.12.2"): filtrar por
        // "forge"/"fabric" no nome esvaziava tudo. Chips de loader mostram
        // todas as versões não instaladas (dá pra instalar o loader nelas
        // pelo toque longo) + as instâncias daquele loader.
        switch (filter) {
            case 1: return !id.contains("forge") && !id.contains("fabric") && !id.contains("quilt") && !id.contains("optifine");
            case 2: return !row.installed || (id.contains("forge") && !id.contains("neoforge"));
            case 3: return !row.installed || id.contains("neoforge");
            case 4: return !row.installed || (id.contains("fabric") && !id.contains("quilt"));
            case 5: return !row.installed || id.contains("quilt");
            case 6: return !row.installed || id.contains("optifine");
            case 0:
            default: return true;
        }
    }

    private boolean matchesType(VersionAdapter.Row row) {
        if (typeFilter == 0) return true;
        String type = row.type != null ? row.type : "release";
        switch (typeFilter) {
            case 1: return "release".equals(type);
            case 2: return "snapshot".equals(type);
            case 3: return "old_beta".equals(type);
            case 4: return "old_alpha".equals(type);
            default: return true;
        }
    }

    private void onAction(VersionAdapter.Row row) {
        NexusActivity activity = getNexusActivity();
        if (activity == null) return;

        if (row.installed) {
            try {
                Instance instance = findRowInstance(row);
                if (instance != null) {
                    Instances.setSelectedInstance(instance);
                    activity.onInstanceChanged();
                    activity.launchSelectedInstance();
                }
            } catch (IOException e) {
                Tools.showError(activity, e);
            }
            return;
        }

        showLoaderChooser(row);
    }

    private void showLoaderChooser(VersionAdapter.Row row) {
        NexusActivity activity = getNexusActivity();
        if (activity == null) return;
        JVersionList.Version version = null;
        JVersionList listData = NexusActivity.getVersionList();
        if (listData != null && listData.versions != null) {
            for (JVersionList.Version candidate : listData.versions) {
                if (row.id.equals(candidate.id)) {
                    version = candidate;
                    break;
                }
            }
        }
        if (version == null) {
            version = new JVersionList.Version();
            version.id = row.id;
        }
        activity.showLoaderChooser(version);
    }

    @Nullable
    private static Instance findRowInstance(VersionAdapter.Row row) throws IOException {
        for (Instance instance : Instances.loadAllInstances()) {
            if (row.instanceName != null) {
                if (row.instanceName.equals(instance.name)) return instance;
            } else if (row.id.equals(instance.versionId)) {
                return instance;
            }
        }
        return null;
    }

    private void showInstanceActions(VersionAdapter.Row row) {
        final Instance instance;
        try {
            instance = findRowInstance(row);
        } catch (IOException e) {
            Tools.showError(requireContext(), e);
            return;
        }
        if (instance == null) return;

        String[] actions = {
                getString(R.string.nx_instance_install_loader),
                getString(R.string.nx_instance_rename),
                getString(R.string.nx_instance_delete)
        };
        new AlertDialog.Builder(requireContext())
                .setTitle(instance.name)
                .setItems(actions, (dialog, which) -> {
                    switch (which) {
                        case 0: showLoaderChooser(row); break;
                        case 1: renameInstance(instance); break;
                        case 2: deleteInstance(instance); break;
                    }
                })
                .setNegativeButton(R.string.nx_cancel, null)
                .show();
    }

    private void renameInstance(Instance instance) {
        EditText edit = new EditText(requireContext());
        edit.setText(instance.name);
        edit.setSingleLine();
        int pad = (int) NexusAnim.dp(requireContext(), 12);
        edit.setPadding(pad, pad, pad, pad);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle(R.string.nx_instance_rename)
                .setView(edit)
                .setNegativeButton(R.string.nx_cancel, null)
                .setPositiveButton(R.string.nx_ok, (d, w) -> {
                    String newName = edit.getText().toString().trim();
                    if (newName.isEmpty() || newName.equals(instance.name)) return;
                    try {
                        Instances.renameInstanceDirectory(instance, newName);
                        instance.name = newName;
                        instance.write();
                        getNexusActivity().onInstanceChanged();
                    } catch (Exception e) {
                        Tools.showError(requireContext(), e);
                    }
                })
                .create();
        int previousUi = Tools.enterImeFriendlyMode(requireActivity());
        dialog.setOnDismissListener(d -> Tools.exitImeFriendlyMode(requireActivity(), previousUi));
        dialog.show();
        edit.requestFocus();
    }

    private void deleteInstance(Instance instance) {
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.nx_instance_delete)
                .setMessage(getString(R.string.nx_instance_delete_msg, instance.name))
                .setNegativeButton(R.string.nx_cancel, null)
                .setPositiveButton(R.string.nx_delete, (d, w) -> {
                    try {
                        Instances.removeInstance(instance);
                        getNexusActivity().onInstanceChanged();
                    } catch (IOException e) {
                        Tools.showError(requireContext(), e);
                    }
                })
                .show();
    }
}
