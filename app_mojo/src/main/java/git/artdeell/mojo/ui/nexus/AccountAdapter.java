package git.artdeell.mojo.ui.nexus;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import git.artdeell.mojo.R;
import git.artdeell.mojo.authenticator.AuthType;
import git.artdeell.mojo.authenticator.accounts.Account;

public class AccountAdapter extends BaseAdapter {
    public interface Listener {
        void onSelect(Account account);
        void onDelete(Account account);
    }

    private final List<Account> accounts = new ArrayList<>();
    private final LayoutInflater inflater;
    private final Listener listener;

    public AccountAdapter(LayoutInflater inflater, Listener listener) {
        this.inflater = inflater;
        this.listener = listener;
    }

    public void setAccounts(List<Account> newAccounts) {
        accounts.clear();
        accounts.addAll(newAccounts);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return accounts.size();
    }

    @Override
    public Account getItem(int position) {
        return accounts.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView != null ? convertView : inflater.inflate(R.layout.item_nexus_account, parent, false);
        Account account = getItem(position);
        TextView name = view.findViewById(R.id.nx_account_item_name);
        TextView type = view.findViewById(R.id.nx_account_item_type);
        ImageView delete = view.findViewById(R.id.nx_account_item_delete);

        name.setText(account.username);
        type.setText(typeLabel(account.authType));
        view.setOnClickListener(v -> listener.onSelect(account));
        delete.setOnClickListener(v -> listener.onDelete(account));
        return view;
    }

    private String typeLabel(AuthType type) {
        if (type == AuthType.MICROSOFT) return "Microsoft";
        if (type == AuthType.ELY_BY) return "Ely.by";
        return "Offline";
    }
}
