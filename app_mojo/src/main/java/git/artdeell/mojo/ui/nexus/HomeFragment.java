package git.artdeell.mojo.ui.nexus;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import git.artdeell.mojo.R;
import git.artdeell.mojo.instances.Instance;

public class HomeFragment extends NexusFragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_nexus_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        NexusActivity activity = getNexusActivity();
        view.findViewById(R.id.nx_home_play).setOnClickListener(v -> activity.launchSelectedInstance());
        view.findViewById(R.id.nx_home_select_version).setOnClickListener(v -> activity.showVersionPicker());
        view.findViewById(R.id.nx_home_instance_action).setOnClickListener(v -> activity.showVersionPicker());
        view.findViewById(R.id.nx_home_card_perf).setOnClickListener(v -> activity.showScreen(NexusActivity.SCREEN_PERFORMANCE));
        view.findViewById(R.id.nx_home_card_mods).setOnClickListener(v -> activity.showScreen(NexusActivity.SCREEN_MODS));
        view.findViewById(R.id.nx_home_card_config).setOnClickListener(v -> activity.showScreen(NexusActivity.SCREEN_SETTINGS));
        view.findViewById(R.id.nx_home_card_secure).setOnClickListener(v -> activity.showScreen(NexusActivity.SCREEN_ABOUT));
        refreshInstance(view);
        NexusAnim.enter(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshCurrentInstance();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) refreshCurrentInstance();
    }

    public void refreshCurrentInstance() {
        View view = getView();
        if (view != null && isAdded()) refreshInstance(view);
    }

    private void refreshInstance(View view) {
        Instance instance = getNexusActivity().getSelectedInstance();
        TextView name = view.findViewById(R.id.nx_home_instance_name);
        TextView sub = view.findViewById(R.id.nx_home_instance_sub);
        if (instance != null) {
            name.setText(instance.name);
            sub.setText("Versão " + instance.versionId);
        } else {
            name.setText(R.string.nx_no_instance);
            sub.setText(R.string.nx_home_select_version);
        }
    }
}
