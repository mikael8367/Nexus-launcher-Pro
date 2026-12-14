package git.artdeell.mojo.ui.nexus;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import git.artdeell.mojo.R;
import git.artdeell.mojo.modding.modpacks.models.Constants;
import git.artdeell.mojo.modding.modpacks.models.ModItem;

/** Lista de mods vindos do Modrinth/CurseForge na aba Mods. */
public class OnlineModAdapter extends BaseAdapter {
    public interface Listener {
        void onInstall(ModItem item);
    }

    private final List<ModItem> items = new ArrayList<>();
    private final LayoutInflater inflater;
    private final Listener listener;

    public OnlineModAdapter(LayoutInflater inflater, Listener listener) {
        this.inflater = inflater;
        this.listener = listener;
    }

    public void setItems(List<ModItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public ModItem getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView != null ? convertView : inflater.inflate(R.layout.item_nexus_online_mod, parent, false);
        ModItem item = getItem(position);

        TextView title = view.findViewById(R.id.nx_online_title);
        TextView description = view.findViewById(R.id.nx_online_description);
        TextView source = view.findViewById(R.id.nx_online_source);
        TextView install = view.findViewById(R.id.nx_online_install);

        title.setText(item.title);
        description.setText(item.description != null ? item.description : "");
        source.setText(item.apiSource == Constants.SOURCE_MODRINTH ? "Modrinth" : "CurseForge");
        install.setOnClickListener(v -> listener.onInstall(item));
        return view;
    }
}
