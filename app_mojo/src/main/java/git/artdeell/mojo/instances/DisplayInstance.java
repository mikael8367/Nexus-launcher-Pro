package git.artdeell.mojo.instances;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class DisplayInstance {
    private static final String FALLBACK_ICON_NAME = "default";
    private static final Set<String> STATIC_ICON_NAMES = new HashSet<>(Arrays.asList(
            FALLBACK_ICON_NAME, "fabric", "quilt", "forge", "neoforge"));

    protected transient File mInstanceRoot;
    public String name;
    public String versionId;
    public String icon;

    protected void sanitize() {
        sanitizeIcon();
    }

    protected DisplayInstance() {
    }

    protected File getInstanceIconLocation() {
        return new File(mInstanceRoot, "icon.webp");
    }

    private void sanitizeIcon() {
        if(!STATIC_ICON_NAMES.contains(icon)) {
            icon = FALLBACK_ICON_NAME;
        }
    }
}
