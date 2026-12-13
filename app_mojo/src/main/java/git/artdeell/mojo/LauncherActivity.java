package git.artdeell.mojo;

import android.app.Activity;

/**
 * Temporary empty entry point for the engine-only Nexus Launcher base.
 *
 * The legacy MojoLauncher launcher interface was removed. The new Nexus UI will
 * be implemented separately; this Activity intentionally creates no views,
 * fragments, menus, or launcher controls.
 *
 * Keep the Activity name stable because TestStorageActivity routes here after
 * preparing app storage and unpacking bundled engine components.
 */
public class LauncherActivity extends Activity {
}
