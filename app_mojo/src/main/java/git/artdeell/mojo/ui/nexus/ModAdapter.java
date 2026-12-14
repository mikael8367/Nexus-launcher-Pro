package git.artdeell.mojo.ui.nexus;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import git.artdeell.mojo.R;

public class ModAdapter extends BaseAdapter {
    public static class Row {
        public File file;
        public String name;
        public boolean enabled;
    }

    public interface Listener {
        void onToggle(Row row, boolean enabled);
        void onDelete(Row row);
    }

    private final List<Row> rows = new ArrayList<>();
    private final LayoutInflater inflater;
    private final Listener listener;

    public ModAdapter(LayoutInflater inflater, Listener listener) {
        this.inflater = inflater;
        this.listener = listener;
    }

    public void setRows(List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return rows.size();
    }

    @Override
    public Row getItem(int position) {
        return rows.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView != null ? convertView : inflater.inflate(R.layout.item_nexus_mod, parent, false);
        Row row = getItem(position);

        TextView name = view.findViewById(R.id.nx_mod_name);
        TextView subtitle = view.findViewById(R.id.nx_mod_subtitle);
        TextView badge = view.findViewById(R.id.nx_mod_badge);
        Switch toggle = view.findViewById(R.id.nx_mod_toggle);
        ImageView delete = view.findViewById(R.id.nx_mod_delete);

        name.setText(row.name);
        subtitle.setText(row.file.getName());
        badge.setText(row.enabled ? R.string.nx_mods_active : R.string.nx_mods_inactive);
        badge.setTextColor(ContextCompat.getColor(inflater.getContext(),
                row.enabled ? R.color.nx_green : R.color.nx_text_muted));

        toggle.setOnCheckedChangeListener(null);
        toggle.setChecked(row.enabled);
        toggle.setOnCheckedChangeListener((buttonView, isChecked) -> listener.onToggle(row, isChecked));
        delete.setOnClickListener(v -> listener.onDelete(row));
        return view;
    }
}
