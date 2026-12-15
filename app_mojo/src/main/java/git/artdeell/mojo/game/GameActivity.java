package git.artdeell.mojo.game;


import static git.artdeell.mojo.Tools.dialogForceClose;
import static git.artdeell.mojo.game.platform.Platform.PLATFORM;
import static git.artdeell.mojo.prefs.LauncherPreferences.PREF_ENABLE_GYRO;
import static git.artdeell.mojo.prefs.LauncherPreferences.PREF_SUSTAINED_PERFORMANCE;
import static git.artdeell.mojo.prefs.LauncherPreferences.PREF_USE_ALTERNATE_SURFACE;
import static git.artdeell.mojo.prefs.LauncherPreferences.PREF_VIRTUAL_MOUSE_START;
import static git.artdeell.mojo.prefs.LauncherPreferences.PREF_ZINK_PREFER_SYSTEM_DRIVER;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.IBinder;
import android.util.Log;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewPropertyAnimator;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.RequiresApi;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.kdt.LoggerView;

import git.artdeell.mojo.BaseActivity;
import git.artdeell.mojo.CallbackBridge;
import git.artdeell.mojo.game.renderer.GameRenderer;
import git.artdeell.mojo.utils.KeycodeUtils;
import git.artdeell.mojo.Logger;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.authenticator.accounts.Accounts;
import git.artdeell.mojo.input.ControlButtonMenuListener;
import git.artdeell.mojo.input.ControlLayout;
import git.artdeell.mojo.input.keyboard.TouchCharInput;
import git.artdeell.mojo.input.mouse.GyroControl;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.utils.lifecycle.ContextExecutor;
import git.artdeell.mojo.game.platform.Platform;
import git.artdeell.mojo.game.platform.backend.DummyBackend;
import git.artdeell.mojo.prefs.LauncherPreferences;
import git.artdeell.mojo.services.GameService;
import git.artdeell.mojo.tasks.AsyncAssetManager;
import git.artdeell.mojo.ui.nexus.NexusAnim;
import git.artdeell.mojo.ui.nexus.NexusPrefs;
import git.artdeell.mojo.ui.nexus.QuickSettingsDialog;
import git.artdeell.mojo.utils.JREUtils;
import git.artdeell.mojo.utils.MCOptionUtils;
import git.artdeell.mojo.authenticator.accounts.Account;
import git.artdeell.mojo.utils.jre.GameRunner;

import java.io.File;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.Objects;

import git.artdeell.mojo.R;

public class GameActivity extends BaseActivity implements ControlButtonMenuListener, ServiceConnection {
    public static final String INTENT_LAUNCH_VERSION = "intent_version";
    public static final String INTENT_LAUNCH_CLASSPATH = "intent_classpath";

    public static TouchCharInput touchCharInput;
    private GameView launcherGLView;
    private static WeakReference<GameCursorView> weakCursor;
    private LoggerView loggerView;
    private DrawerLayout drawerLayout;
    private ListView navDrawer;
    private View mDrawerPullButton;
    private GyroControl mGyroControl = null;
    private ControlLayout mControlLayout;
    private View mLoadingScreen;
    private GameRenderer mGameRenderer;
    private View editorToolbar;
    private boolean isInEditor;

    Instance instance;
    Account account;

    private ArrayAdapter<String> gameActionArrayAdapter;
    private AdapterView.OnItemClickListener gameActionClickListener;
    private GameService.LocalBinder mServiceBinder;

    public static int mForcedPanningHeight = 0;
    public static int mImeHeight = 0;

    private final Handler fpsHandler = new Handler(Looper.getMainLooper());
    private TextView fpsOverlay;
    private boolean fpsOverlayEnabled;
    private boolean ramOverlayEnabled;
    private boolean activityResumed;
    private long lastFpsFrameCount = -1L;
    private long lastFpsSampleNanos;

    private final Runnable fpsUpdateTask = new Runnable() {
        @Override
        public void run() {
            if (!activityResumed || (!fpsOverlayEnabled && !ramOverlayEnabled) || fpsOverlay == null) return;

            StringBuilder metrics = new StringBuilder();
            long now = SystemClock.elapsedRealtimeNanos();

            if (fpsOverlayEnabled) {
                long frames = launcherGLView != null
                        ? launcherGLView.getSurfaceFrameCount() : -1L;
                if (frames >= 0L && lastFpsFrameCount >= 0L
                        && frames >= lastFpsFrameCount && now > lastFpsSampleNanos) {
                    long elapsed = now - lastFpsSampleNanos;
                    long delta = frames - lastFpsFrameCount;
                    int fps = (int) Math.max(0L, Math.round(delta * 1_000_000_000.0 / elapsed));
                    metrics.append(fps).append(" FPS");
                } else {
                    metrics.append(getString(R.string.nx_fps_unavailable));
                }
                lastFpsFrameCount = frames;
                lastFpsSampleNanos = now;
            }

            if (ramOverlayEnabled) {
                Runtime runtime = Runtime.getRuntime();
                long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
                long maxMb = runtime.maxMemory() / (1024L * 1024L);
                if (metrics.length() > 0) metrics.append('\n');
                metrics.append(getString(R.string.nx_ram_format, usedMb, maxMb));
            }

            fpsOverlay.setText(metrics.toString());
            fpsHandler.postDelayed(this, 1000L);
        }
    };

    public Instance getInstance() {
        return instance;
    }

    @Override
    public boolean setFullscreen() {
        return NexusPrefs.getBool(this, NexusPrefs.KEY_FULLSCREEN, true);
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (NexusPrefs.getBool(this, NexusPrefs.KEY_KEEP_SCREEN, true)) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        instance = Instances.loadSelectedInstance();
        account = Accounts.getCurrent();
        if(instance == null) {
            Toast.makeText(this, R.string.instance_dir_missing, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        if(account == null) {
            Toast.makeText(this, R.string.nx_account, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        mGameRenderer = new GameRenderer(instance.getLaunchRenderer());

        if(!PREF_ZINK_PREFER_SYSTEM_DRIVER) {
            mGameRenderer.overrideVulkanDriver();
        }

        AsyncAssetManager.extractDefaultSettings(this, instance.getGameDirectory());
        MCOptionUtils.load(instance.getGameDirectory().getAbsolutePath());

        Intent gameServiceIntent = new Intent(this, GameService.class);
        // Start the service a bit early
        ContextCompat.startForegroundService(this, gameServiceIntent);
        initLayout(R.layout.activity_basemain);
        initializeFpsOverlay();

        Platform.initialize(this, launcherGLView);

        mGyroControl = new GyroControl(this);

        // Enabling this on TextureView results in a broken white result
        if(PREF_USE_ALTERNATE_SURFACE) getWindow().setBackgroundDrawable(null);
        else getWindow().setBackgroundDrawable(new ColorDrawable(Color.BLACK));

        // Set the sustained performance mode for available APIs
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
            getWindow().setSustainedPerformanceMode(PREF_SUSTAINED_PERFORMANCE);

        // This is required on Android 10 for the insets listener
        // https://issuetracker.google.com/issues/266331465
        boolean androidCompat = Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q;
        if(androidCompat)
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        // Make keyboard pan the activity so the user sees what they're typing
        ViewCompat.setOnApplyWindowInsetsListener(getWindow().getDecorView(), (view, insets) -> {
            if(launcherGLView.mSurface == null)
                return insets;
            ViewPropertyAnimator animSurface = launcherGLView.mSurface.animate()
                    .setDuration(100);
            ViewPropertyAnimator animCursor = launcherGLView.mCursorView.animate()
                    .setDuration(100);
            if(!insets.isVisible(WindowInsetsCompat.Type.ime())){
                animSurface.translationY(0).start();
                animCursor.translationY(0).start();
                mImeHeight = 0;
                if(androidCompat) {
                    // AndroidX keeps SystemUI visible for some reason after IME session
                    view.postDelayed(() -> {
                        view.setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN);
                    }, 150);
                }
                return insets;
            }
            if(mForcedPanningHeight == 0 && !LauncherPreferences.PREF_KEYBOARD_AUTOPANNING)
                return insets;
            mImeHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            int translationY;
            // Autopanning (if keyboardPan wasn't clicked)
            if(mForcedPanningHeight == 0) {
                translationY = Tools.getTranslationFromCursorY(
                        (int)(Platform.cursorY * launcherGLView.getCursorRatioY() + 100),
                        launcherGLView.getHeight(),
                        mImeHeight,
                        0
                );
            } else
                translationY = mForcedPanningHeight == -1 ? mImeHeight : Math.clamp(mImeHeight - mForcedPanningHeight, 0, mImeHeight);
            animSurface.translationY(-translationY).start();
            animCursor.translationY(-translationY).start();
            return insets;
        });

        // Recompute the gui scale when options are changed
        MCOptionUtils.MCOptionListener optionListener = MCOptionUtils::getMcScale;
        MCOptionUtils.addMCOptionListener(optionListener);

        // Set the activity for the executor. Must do this here, or else Tools.showErrorRemote() may not
        // execute the correct method
        ContextExecutor.setActivity(this);
        //Now, attach to the service. The game will only start when this happens, to make sure that we know the right state.
        bindService(gameServiceIntent, this, 0);
    }

    protected void initLayout(int resId) {
        setContentView(resId);
        bindValues();
        mControlLayout.setMenuListener(this);

        mDrawerPullButton.setOnClickListener(v -> onClickedMenu());
        drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        launcherGLView.mCursorView.setCursorScale(LauncherPreferences.PREF_MOUSESCALE);
        weakCursor = new WeakReference<>(launcherGLView.mCursorView);

        try {
            File latestLogFile = new File(Tools.DIR_GAME_HOME, "latestlog.txt");
            if(!latestLogFile.exists() && !latestLogFile.createNewFile())
                throw new IOException("Failed to create a new log file");
            Logger.begin(latestLogFile.getAbsolutePath());

            Intent activityIntent = getIntent();
            Bundle extras = Objects.requireNonNull(activityIntent.getExtras());
            String version = extras.getString(INTENT_LAUNCH_VERSION);
            File[] classpath = (File[]) extras.getSerializable(INTENT_LAUNCH_CLASSPATH);

            activityIntent.removeExtra(INTENT_LAUNCH_VERSION);
            activityIntent.removeExtra(INTENT_LAUNCH_CLASSPATH);

            setIntent(activityIntent);

            setTitle("MojoLauncher (" + version + ")");

            // Menu
            gameActionArrayAdapter = new ArrayAdapter<>(this,
                    R.layout.item_nexus_menu, getResources().getStringArray(R.array.menu_ingame));
            gameActionClickListener = (parent, view, position, id) -> {
                switch(position) {
                     case 0: dialogForceClose(GameActivity.this); break;
                     case 1: openLogOutput(); break;
                     case 2: dialogSendCustomKey(); break;
                     case 3: openQuickSettings(); break;
                     case 4: openCustomControls(); break;
                }
                drawerLayout.closeDrawers();
            };
            navDrawer.setAdapter(gameActionArrayAdapter);
            navDrawer.setOnItemClickListener(gameActionClickListener);
            drawerLayout.closeDrawers();

            launcherGLView.setSurfaceReadyListener(() -> {
                try {
                    Tools.runOnUiThread(() -> { if(PREF_VIRTUAL_MOUSE_START) launcherGLView.mCursorView.setVisibility(View.VISIBLE); });
                    if(version == null || classpath == null) {
                        Tools.runOnUiThread(()->{
                            Toast.makeText(this, R.string.main_please_restart, Toast.LENGTH_LONG).show();
                            finish();
                        });
                        return;
                    }
                    runCraft(version, classpath);
                }catch (Throwable e){
                    Tools.showErrorRemote(e);
                }
            });
        } catch (Throwable e) {
            Tools.showError(this, e, true);
        }
    }

    private void initializeFpsOverlay() {
        FrameLayout container = findViewById(R.id.content_frame);
        if (container == null) return;

        fpsOverlayEnabled = NexusPrefs.getBool(this, NexusPrefs.KEY_SHOW_FPS, false);
        ramOverlayEnabled = NexusPrefs.getBool(this, NexusPrefs.KEY_SHOW_RAM, false);
        fpsOverlay = new TextView(this);
        fpsOverlay.setText(R.string.nx_fps_unavailable);
        fpsOverlay.setTextColor(Color.WHITE);
        fpsOverlay.setTextSize(12f);
        fpsOverlay.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        int horizontalPadding = dp(11);
        int verticalPadding = dp(7);
        fpsOverlay.setPadding(horizontalPadding, verticalPadding, horizontalPadding, verticalPadding);
        fpsOverlay.setClickable(true);
        fpsOverlay.setFocusable(true);
        fpsOverlay.setContentDescription("Contador de FPS. Arraste para mudar de posição.");

        GradientDrawable background = new GradientDrawable();
        background.setColor(0xD9161720);
        background.setCornerRadius(dp(12));
        background.setStroke(dp(1), 0x885F55C7);
        fpsOverlay.setBackground(background);
        fpsOverlay.setElevation(dp(12));

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        params.leftMargin = dp(12);
        params.topMargin = dp(12);
        container.addView(fpsOverlay, params);
        fpsOverlay.bringToFront();

        int savedX = NexusPrefs.getInt(this, "nx_fps_overlay_x", -1);
        int savedY = NexusPrefs.getInt(this, "nx_fps_overlay_y", -1);
        fpsOverlay.post(() -> {
            if (savedX >= 0) fpsOverlay.setX(clampPosition(savedX, container.getWidth() - fpsOverlay.getWidth()));
            if (savedY >= 0) fpsOverlay.setY(clampPosition(savedY, container.getHeight() - fpsOverlay.getHeight()));
        });

        final float[] dragStart = new float[4];
        fpsOverlay.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragStart[0] = event.getRawX();
                    dragStart[1] = event.getRawY();
                    dragStart[2] = view.getX();
                    dragStart[3] = view.getY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float nextX = dragStart[2] + event.getRawX() - dragStart[0];
                    float nextY = dragStart[3] + event.getRawY() - dragStart[1];
                    view.setX(clampPosition(nextX, container.getWidth() - view.getWidth()));
                    view.setY(clampPosition(nextY, container.getHeight() - view.getHeight()));
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    NexusPrefs.setInt(GameActivity.this, "nx_fps_overlay_x", Math.round(view.getX()));
                    NexusPrefs.setInt(GameActivity.this, "nx_fps_overlay_y", Math.round(view.getY()));
                    return true;
                default:
                    return true;
            }
        });

        updateOverlayVisibility();
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static float clampPosition(float value, int maximum) {
        return Math.max(0f, Math.min(value, Math.max(0, maximum)));
    }

    public void setFpsOverlayEnabled(boolean enabled) {
        fpsOverlayEnabled = enabled;
        NexusPrefs.setBool(this, NexusPrefs.KEY_SHOW_FPS, enabled);
        updateOverlayVisibility();
        restartOverlayUpdates();
    }

    public void setRamOverlayEnabled(boolean enabled) {
        ramOverlayEnabled = enabled;
        NexusPrefs.setBool(this, NexusPrefs.KEY_SHOW_RAM, enabled);
        updateOverlayVisibility();
        restartOverlayUpdates();
    }

    private void updateOverlayVisibility() {
        if (fpsOverlay == null) return;
        boolean show = fpsOverlayEnabled || ramOverlayEnabled;
        fpsOverlay.setVisibility(show ? View.VISIBLE : View.GONE);

        StringBuilder placeholder = new StringBuilder();
        if (fpsOverlayEnabled) placeholder.append(getString(R.string.nx_fps_unavailable));
        if (ramOverlayEnabled) {
            if (placeholder.length() > 0) placeholder.append('\n');
            placeholder.append(getString(R.string.nx_ram_format, 0, 0));
        }
        fpsOverlay.setText(placeholder.toString());
    }

    private void restartOverlayUpdates() {
        if (fpsOverlayEnabled || ramOverlayEnabled) {
            if (activityResumed) startFpsCounter();
        } else {
            stopFpsCounter();
        }
    }

    private void startFpsCounter() {
        fpsHandler.removeCallbacks(fpsUpdateTask);
        lastFpsFrameCount = launcherGLView != null
                ? launcherGLView.getSurfaceFrameCount() : -1L;
        lastFpsSampleNanos = SystemClock.elapsedRealtimeNanos();
        if (fpsOverlay != null) fpsOverlay.setText("");
        fpsHandler.postDelayed(fpsUpdateTask, 500L);
    }

    private void stopFpsCounter() {
        fpsHandler.removeCallbacks(fpsUpdateTask);
        lastFpsFrameCount = -1L;
        lastFpsSampleNanos = 0L;
    }

    private void loadControls() {
        try {
            // Load keys
            mControlLayout.loadLayout(instance.getLaunchControls());
        } catch(IOException e) {
            try {
                Log.w("MainActivity", "Unable to load the control file, loading the default now", e);
                mControlLayout.loadLayout(Tools.CTRLDEF_FILE);
            } catch (IOException ioException) {
                Tools.showError(this, ioException);
            }
        } catch (Throwable th) {
            Tools.showError(this, th);
        }
        mDrawerPullButton.setVisibility(mControlLayout.hasMenuButton() ? View.GONE : View.VISIBLE);
        mControlLayout.toggleControlVisible();
    }

    @Override
    public void onAttachedToWindow() {
        // Post to get the correct display dimensions after layout.
        mControlLayout.post(()->{
            Tools.getDisplayMetrics(this);
            loadControls();
        });
    }

    /** Boilerplate binding */
    private void bindValues(){
        mControlLayout = findViewById(R.id.main_control_layout);
        launcherGLView = findViewById(R.id.main_game_render_view);
        drawerLayout = findViewById(R.id.main_drawer_options);
        navDrawer = findViewById(R.id.main_navigation_view);
        loggerView = findViewById(R.id.mainLoggerView);
        touchCharInput = findViewById(R.id.mainTouchCharInput);
        mDrawerPullButton = findViewById(R.id.drawer_button);
        editorToolbar = findViewById(R.id.nx_editor_toolbar);
        mLoadingScreen = findViewById(R.id.main_loading_screen);
    }

    @Override
    public void onResume() {
        super.onResume();
        activityResumed = true;
        if (fpsOverlayEnabled || ramOverlayEnabled) startFpsCounter();
        ContextExecutor.setActivity(this);
        if(PREF_ENABLE_GYRO) mGyroControl.enable();
        PLATFORM.setHovered(true);
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        stopFpsCounter();
        ContextExecutor.clearActivity();
        mGyroControl.disable();
        // Avoid going through the JNI each time.
        if (Platform.isGrabbing()){
            CallbackBridge.sendKeyPress(KeyEvent.KEYCODE_ESCAPE);
        }
        PLATFORM.setHovered(false);
        super.onPause();
    }

    @Override
    protected void onStart() {
        super.onStart();
        PLATFORM.setVisible(true);
    }

    @Override
    protected void onStop() {
        PLATFORM.setVisible(false);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        stopFpsCounter();
        super.onDestroy();
        ContextExecutor.clearActivity();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);

        if(mGyroControl != null) mGyroControl.updateOrientation();
        // Layout resize is practically guaranteed on a configuration change, and `onConfigurationChanged`
        // does not implicitly start a layout. So, request a layout and expect the screen dimensions to be valid after the]
        // post.
        if(mControlLayout == null) return;
        mControlLayout.requestLayout();
        mControlLayout.post(()->{
            // Child of mControlLayout, so refreshing size here is correct
            launcherGLView.refreshSize();
            mControlLayout.refreshControlButtonPositions();
        });
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        if(mLoadingScreen != null && !(PLATFORM instanceof DummyBackend)) hideLoadingScreen();
        if(launcherGLView != null)  // Useful when backing out of the app
            Tools.MAIN_HANDLER.postDelayed(() -> launcherGLView.refreshSize(), 500);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == 1 && resultCode == Activity.RESULT_OK) {
            // Reload PREF_DEFAULTCTRL_PATH
            // If the storage root got unmounted/unreadable we won't be able to load the file anyway,
            // and MissingStorageActivity will be started.
            if(!Tools.checkStorageRoot(this)) return;
            LauncherPreferences.loadPreferences(getApplicationContext());
            try {
                mControlLayout.loadLayout(LauncherPreferences.PREF_DEFAULTCTRL_PATH);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void runCraft(String versionId, File[] classpath) throws Throwable {
        Logger.appendToLog("--------- Starting game with Launcher Debug!");
        Tools.printLauncherInfo(versionId, instance.getLaunchArgs(), mGameRenderer.getCurrentRenderer(), this);
        JREUtils.redirectAndPrintJRELog();
        GameRunner.launchGame(this, account, instance, versionId, classpath, mGameRenderer);
        //Note that we actually stall in the above function, even if the game crashes. But let's be safe.
        Tools.runOnUiThread(()-> mServiceBinder.isActive = false);
    }

    private void dialogSendCustomKey() {
        AlertDialog.Builder dialog = new AlertDialog.Builder(this);
        dialog.setTitle(R.string.control_customkey);
        dialog.setAdapter(new ArrayAdapter<>(this, R.layout.item_nx_spinner, KeycodeUtils.generateKeyName()),
                (dInterface, position) -> KeycodeUtils.execKeyIndex(position));
        dialog.setNegativeButton(R.string.nx_cancel, null);
        dialog.show();
    }

    private void openLogOutput() {
        loggerView.setVisibility(View.VISIBLE);
    }

    private void openQuickSettings() {
        new QuickSettingsDialog(this, launcherGLView, mControlLayout, mGyroControl).show();
    }

    private void openCustomControls() {
        isInEditor = true;
        mControlLayout.setEditing(true);
        editorToolbar.setVisibility(View.VISIBLE);
        NexusAnim.pressAll(editorToolbar);

        findViewById(R.id.nx_editor_add).setOnClickListener(v -> mControlLayout.addNewButton());
        findViewById(R.id.nx_editor_save).setOnClickListener(v -> {
            if (mControlLayout.saveToPath(instance.getLaunchControls())) {
                Toast.makeText(this, R.string.nx_editor_saved, Toast.LENGTH_SHORT).show();
                exitEditor();
            }
        });
        findViewById(R.id.nx_editor_exit).setOnClickListener(v -> exitEditor());
    }

    private void exitEditor() {
        isInEditor = false;
        mControlLayout.setEditing(false);
        editorToolbar.setVisibility(View.GONE);
        try {
            mControlLayout.loadLayout(instance.getLaunchControls());
        } catch (Exception e) {
            try {
                mControlLayout.loadLayout(Tools.CTRLDEF_FILE);
            } catch (Exception ex) {
                Tools.showError(this, ex);
            }
        }
        mDrawerPullButton.setVisibility(mControlLayout.hasMenuButton() ? View.GONE : View.VISIBLE);
    }

    public static void toggleMouse(Context ctx) {
        // Avoid going through the JNI each time.
        if (Platform.isGrabbing()) return;
        GameCursorView cursorView = Tools.getWeakReference(weakCursor);
        if(cursorView == null) return;
        int toastString = 0;
        switch (cursorView.getVisibility()) {
            case View.GONE:
            case View.INVISIBLE:
                toastString = R.string.control_mouseon;
                cursorView.setVisibility(View.VISIBLE);
                break;
            case View.VISIBLE:
                toastString = R.string.control_mouseoff;
                cursorView.setVisibility(View.GONE);
                break;
        }

        if(toastString != 0) Toast.makeText(ctx, toastString, Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if(isInEditor) {
            if(event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                if(event.getAction() == KeyEvent.ACTION_DOWN) exitEditor();
                return true;
            }
            return super.dispatchKeyEvent(event);
        }
        boolean handleEvent;
        if(!(handleEvent = launcherGLView.processKeyEvent(event))) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_BACK && !touchCharInput.isEnabled()) {
                if(event.getAction() != KeyEvent.ACTION_UP) return true; // We eat it anyway
                CallbackBridge.sendKeyPress(KeyEvent.KEYCODE_ESCAPE);
                return true;
            }
        }
        return handleEvent;
    }

    public static void switchKeyboardState(boolean panning) {
        if(touchCharInput != null) {
            touchCharInput.switchKeyboardState();
            GameActivity.mForcedPanningHeight = panning ? -1 : 0;
        }
    }
    public static void toggleKeyboardState(boolean state, int panningHeight) {
        if(touchCharInput != null) {
            touchCharInput.setKeyboardState(state);
            GameActivity.mForcedPanningHeight = panningHeight;
        }
    }

    public void hideLoadingScreen(){
        if(mLoadingScreen == null) return;
        ((TextView) mLoadingScreen.findViewById(R.id.main_loading_screen_text)).setText(getString(R.string.loading_screen_booted, PLATFORM.backendName()));
        mLoadingScreen.animate()
                .alpha(0f)
                .setDuration(300)
                .withEndAction(() -> {
                    ((ViewGroup) mLoadingScreen.getParent()).removeView(mLoadingScreen);
                    mLoadingScreen = null;
                })
                .start();
    }

    @Override
    public void onClickedMenu() {
        drawerLayout.openDrawer(navDrawer);
        navDrawer.requestLayout();
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        GameService.LocalBinder localBinder = (GameService.LocalBinder) service;
        mServiceBinder = localBinder;
        launcherGLView.start(localBinder.isActive);
        localBinder.isActive = true;
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {

    }

    /*
     * Android 14 (or some devices, at least) seems to dispatch the the captured mouse events as trackball events
     * due to a bug(?) somewhere(????)
     */
    @RequiresApi(api = Build.VERSION_CODES.O)
    private boolean checkCaptureDispatchConditions(MotionEvent event) {
        int eventSource = event.getSource();
        // On my device, the mouse sends events as a relative mouse device.
        // Not comparing with == here because apparently `eventSource` is a mask that can
        // sometimes indicate multiple sources, like in the case of InputDevice.SOURCE_TOUCHPAD
        // (which is *also* an InputDevice.SOURCE_MOUSE when controlling a cursor)
        return (eventSource & InputDevice.SOURCE_MOUSE_RELATIVE) != 0 ||
                (eventSource & InputDevice.SOURCE_MOUSE) != 0;
    }

    @Override
    public boolean dispatchTrackballEvent(MotionEvent ev) {
        if(Tools.isAndroid8OrHigher() && checkCaptureDispatchConditions(ev))
            return launcherGLView.dispatchCapturedPointerEvent(ev);
        else return super.dispatchTrackballEvent(ev);
    }
}
