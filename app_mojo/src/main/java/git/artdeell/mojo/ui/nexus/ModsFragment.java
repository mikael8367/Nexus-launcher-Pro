package git.artdeell.mojo.ui.nexus;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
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
import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.utils.FileUtils;

public class ModsFragment extends NexusFragment {
    private static final int REQUEST_INSTALL_MOD = 41;

    private ModAdapter adapter;
    private final List<ModAdapter.Row> all = new ArrayList<>();
    private EditText search;
    private ListView list;
    private TextView empty;
    private TextView versionPill;
    private TextView categoryPill;
    private TextView sortPill;
    private TextView activeCount;
    private TextView totalCount;

    private Instance instance;
    private File modsDir;
    private String query = "";
    private int category = 0; // 0 todos, 1 ativos, 2 desativados
    private int sort = 0; // 0 nome, 1 recentes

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
        list.setAdapter(adapter);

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

        categoryPill.setOnClickListener(v -> {
            category = (category + 1) % 3;
            categoryPill.setText(category == 0 ? "Categoria: Todos" : category == 1 ? "Categoria: Ativos" : "Categoria: Desativados");
            applyFilter();
        });

        sortPill.setOnClickListener(v -> {
            sort = (sort + 1) % 2;
            sortPill.setText(sort == 0 ? R.string.nx_mods_sort_name : R.string.nx_versions_sort_recent);
            applyFilter();
        });

        view.findViewById(R.id.nx_mods_install_manual).setOnClickListener(v -> pickModFile());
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
            TextView install = view.findViewById(R.id.nx_mods_install_manual);
            install.setEnabled(false);
            install.setAlpha(0.5f);
            return;
        }
        modsDir = new File(instance.getGameDirectory(), "mods");
        versionPill.setText(getString(R.string.nx_mods_version, instance.versionId));
        reload();
    }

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
