package git.artdeell.mojo.ui.nexus;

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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import git.artdeell.mojo.JVersionList;
import git.artdeell.mojo.R;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.tasks.AsyncVersionList;

public class VersionsFragment extends NexusFragment {
    private VersionAdapter adapter;
    private final List<VersionAdapter.Row> all = new ArrayList<>();
    private final TextView[] chips = new TextView[7];

    private TextView emptyView;
    private TextView sortButton;
    private TextView typeButton;
    private ListView listView;
    private String query = "";
    private int filter = 0;
    private int typeFilter = 0;
    private int sort = 0;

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

        adapter = new VersionAdapter(getLayoutInflater(), this::onAction);
        list.setAdapter(adapter);

        list.setOnItemLongClickListener((parent, v, position, id) -> {
            VersionAdapter.Row row = adapter.getItem(position);
            NexusActivity activity = getNexusActivity();
            if (activity == null) return true;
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

        typeButton.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(v.getContext(), v);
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
        NexusAnim.enter(view);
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

    private void loadVersions() {
        final List<Instance> local = new ArrayList<>();
        try {
            local.addAll(Instances.loadAllInstances());
        } catch (IOException ignored) {
        }

        JVersionList cached = NexusActivity.getVersionList();
        if (cached != null) {
            build(cached, local);
            return;
        }

        emptyView.setText(R.string.nx_versions_loading);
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
    }

    private void build(JVersionList list, List<Instance> local) {
        Map<String, Instance> installed = new HashMap<>();
        for (Instance instance : local) installed.put(instance.versionId, instance);

        String latestRelease = list.latest != null ? list.latest.get("release") : null;
        Set<String> seen = new HashSet<>();
        all.clear();

        if (list.versions != null) {
            for (JVersionList.Version version : list.versions) {
                if (version.id == null || !seen.add(version.id)) continue;
                VersionAdapter.Row row = new VersionAdapter.Row();
                row.id = version.id;
                row.type = version.type;
                row.releaseTime = version.releaseTime != null ? version.releaseTime : "";
                row.size = version.size;
                row.installed = installed.containsKey(version.id);
                row.latest = version.id.equals(latestRelease);
                all.add(row);
            }
        }

        // Instâncias locais que não vêm da lista remota (Forge, Fabric, NeoForge, OptiFine...)
        for (Instance instance : local) {
            if (instance.versionId == null || seen.contains(instance.versionId)) continue;
            VersionAdapter.Row row = new VersionAdapter.Row();
            row.id = instance.versionId;
            row.installed = true;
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
        if (!shown.isEmpty()) NexusAnim.animateList(listView);
        emptyView.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        if (shown.isEmpty()) emptyView.setText(R.string.nx_versions_empty);
    }

    private boolean matchesFilter(VersionAdapter.Row row) {
        String id = row.id.toLowerCase();
        switch (filter) {
            case 1: return !id.contains("forge") && !id.contains("fabric") && !id.contains("quilt") && !id.contains("optifine");
            case 2: return id.contains("forge") && !id.contains("neoforge");
            case 3: return id.contains("neoforge");
            case 4: return id.contains("fabric") && !id.contains("quilt");
            case 5: return id.contains("quilt");
            case 6: return id.contains("optifine");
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
                for (Instance instance : Instances.loadAllInstances()) {
                    if (row.id.equals(instance.versionId)) {
                        Instances.setSelectedInstance(instance);
                        activity.onInstanceChanged();
                        activity.launchSelectedInstance();
                        return;
                    }
                }
            } catch (IOException e) {
                git.artdeell.mojo.Tools.showError(activity, e);
            }
            return;
        }

        JVersionList list = NexusActivity.getVersionList();
        if (list == null || list.versions == null) return;
        for (JVersionList.Version version : list.versions) {
            if (row.id.equals(version.id)) {
                activity.showLoaderChooser(version);
                return;
            }
        }
    }
}
