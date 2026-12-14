package git.artdeell.mojo.ui.nexus;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import git.artdeell.mojo.R;

public class VersionAdapter extends BaseAdapter {
    public static class Row {
        public String id;
        public String type;
        public String releaseTime;
        public long size;
        public boolean installed;
        public boolean latest;
        public String instanceName;
    }

    public interface Listener {
        void onAction(Row row);
    }

    private final List<Row> rows = new ArrayList<>();
    private final LayoutInflater inflater;
    private final Listener listener;

    public VersionAdapter(LayoutInflater inflater, Listener listener) {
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
        View view = convertView != null ? convertView : inflater.inflate(R.layout.item_nexus_version, parent, false);
        Row row = getItem(position);
        TextView title = view.findViewById(R.id.nx_version_title);
        TextView badge = view.findViewById(R.id.nx_version_badge);
        TextView subtitle = view.findViewById(R.id.nx_version_subtitle);
        TextView date = view.findViewById(R.id.nx_version_date);
        TextView size = view.findViewById(R.id.nx_version_size);
        TextView action = view.findViewById(R.id.nx_version_action);

        title.setText(row.id);

        int badgeRes = 0;
        if (row.latest) badgeRes = R.string.nx_versions_recent_badge;
        else if ("snapshot".equals(row.type)) badgeRes = R.string.nx_versions_sub_snapshot;
        else if ("old_beta".equals(row.type)) badgeRes = R.string.nx_versions_sub_beta;
        else if ("old_alpha".equals(row.type)) badgeRes = R.string.nx_versions_sub_alpha;
        badge.setVisibility(badgeRes != 0 ? View.VISIBLE : View.GONE);
        if (badgeRes != 0) badge.setText(badgeRes);

        int subtitleRes;
        if (row.installed) subtitleRes = R.string.nx_versions_sub_installed;
        else if ("snapshot".equals(row.type)) subtitleRes = R.string.nx_versions_sub_snapshot;
        else if ("old_beta".equals(row.type)) subtitleRes = R.string.nx_versions_sub_beta;
        else if ("old_alpha".equals(row.type)) subtitleRes = R.string.nx_versions_sub_alpha;
        else if (row.latest) subtitleRes = R.string.nx_versions_sub_latest;
        else subtitleRes = R.string.nx_versions_sub_remote;
        subtitle.setText(subtitleRes);

        date.setText(formatDate(row.releaseTime));
        size.setText(row.size > 0 ? "~" + (row.size / (1024 * 1024)) + " MB" : "");

        action.setText(row.installed ? R.string.nx_versions_play : R.string.nx_versions_install);
        action.setBackgroundResource(row.installed
                ? R.drawable.nx_bg_primary_button
                : R.drawable.nx_bg_secondary_button);
        action.setOnClickListener(v -> listener.onAction(row));
        return view;
    }

    private static String formatDate(String iso) {
        if (iso == null || iso.length() < 10) return "";
        String[] parts = iso.substring(0, 10).split("-");
        if (parts.length != 3) return "";
        return parts[2] + "/" + parts[1] + "/" + parts[0];
    }
}
