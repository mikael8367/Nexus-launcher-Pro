package git.artdeell.mojo.ui.nexus;

import androidx.fragment.app.Fragment;

public abstract class NexusFragment extends Fragment {
    protected NexusActivity getNexusActivity() {
        return (NexusActivity) getActivity();
    }

    @Override
    public void onResume() {
        super.onResume();
        NexusActivity activity = getNexusActivity();
        if (activity != null) activity.refreshChrome();
    }
}
