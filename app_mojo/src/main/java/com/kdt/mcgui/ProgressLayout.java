package com.kdt.mcgui;


import android.content.Context;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.constraintlayout.widget.ConstraintLayout;

import git.artdeell.mojo.R;

import git.artdeell.mojo.progresskeeper.ProgressKeeper;
import git.artdeell.mojo.progresskeeper.ProgressListener;
import git.artdeell.mojo.progresskeeper.TaskCountListener;

import java.util.ArrayList;


/** Class staring at specific values and automatically show something if the progress is present
 * Since progress is posted in a specific way, The packing/unpacking is handheld by the class
 *
 * This class relies on ExtraCore for its behavior.
 */
public class ProgressLayout extends ConstraintLayout implements View.OnClickListener, TaskCountListener{
    public static final String UNPACK_RUNTIME = "unpack_runtime";
    public static final String DOWNLOAD_GAME = "download_minecraft";
    public static final String DOWNLOAD_VERSION_LIST = "download_verlist";
    public static final String AUTHENTICATE = "authenticate";
    public static final String INSTALL_MODPACK = "install_modpack";
    public static final String EXTRACT_COMPONENTS = "extract_components";
    public static final String EXTRACT_SINGLE_FILES = "extract_single_files";
    public static final String INSTANCE_INSTALL = "instance_install";
    public static final String DATA_MIGRATION = "data_migration";
    public static final String DRIVER_INSTALL = "driver_install";

    public ProgressLayout(@NonNull Context context) {
        super(context);
        init();
    }
    public ProgressLayout(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }
    public ProgressLayout(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }
    public ProgressLayout(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
        init();
    }

    private final ArrayList<LayoutProgressListener> mMap = new ArrayList<>();
    private LinearLayout mLinearLayout;
    private TextView mTaskNumberDisplayer;
    private ImageView mFlipArrow;
    private boolean expanded = false;



    public void observe(String progressKey){
        mMap.add(new LayoutProgressListener(progressKey));
    }

    public void cleanUpObservers() {
        for(LayoutProgressListener progressListener : mMap) {
            ProgressKeeper.removeListener(progressListener.progressKey, progressListener);
        }
        mMap.clear();
    }

    public boolean hasProcesses(){
        return ProgressKeeper.getTaskCount() > 0;
    }


    private void init(){
        inflate(getContext(), R.layout.view_progress, this);
        mLinearLayout = findViewById(R.id.progress_linear_layout);
        mTaskNumberDisplayer = findViewById(R.id.progress_textview);
        mFlipArrow = findViewById(R.id.progress_flip_arrow);
        setBackgroundResource(R.drawable.nx_bg_download_panel);
        setPadding(dp(14), dp(12), dp(14), dp(12));
        setClipToOutline(true);
        setElevation(dp(5));
        setOnClickListener(this);
    }


    /** Update the progress bar content */
    public static void setProgress(String progressKey, int progress){
        ProgressKeeper.submitProgress(progressKey, progress, -1, (Object)null);
    }

    /** Update the text and progress content */
    public static void setProgress(String progressKey, int progress, @StringRes int resource, Object... message){
        ProgressKeeper.submitProgress(progressKey, progress, resource, message);
    }

    /** Update the text and progress content */
    public static void setProgress(String progressKey, int progress, String message){
        setProgress(progressKey,progress, -1, message);
    }

    /** Update the text and progress content */
    public static void clearProgress(String progressKey){
        setProgress(progressKey, -1, -1);
    }

    public static boolean ensureNoOngoingTasks(Context context) {
        if(ProgressKeeper.hasOngoingTasks()) {
            Toast.makeText(context, R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
            return false;
        }
        return true;
    }

    public static boolean ensureNoOngoingTasks(Context context, String key) {
        if(ProgressKeeper.hasProgressKey(key)) {
            Toast.makeText(context, R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
            return false;
        }
        return true;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onClick(View v) {
        expanded = !expanded;
        mFlipArrow.animate().rotation(expanded ? 180f : 0f).setDuration(180).start();
        mLinearLayout.animate().cancel();
        if (expanded) {
            mLinearLayout.setVisibility(VISIBLE);
            mLinearLayout.setAlpha(0f);
            mLinearLayout.setTranslationY(-dp(5));
            mLinearLayout.animate().alpha(1f).translationY(0f)
                    .setDuration(190).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        } else {
            mLinearLayout.animate().alpha(0f).translationY(-dp(5)).setDuration(140)
                    .withEndAction(() -> mLinearLayout.setVisibility(GONE)).start();
        }
    }

    @Override
    public boolean onUpdateTaskCount(int tc) {
        post(()->{
            // Só exibe a barra para tarefas que esta tela realmente acompanha.
            // Tarefas de segundo plano (ex.: descompactar o runtime) não aparecem.
            int visibleCount = 0;
            for(LayoutProgressListener listener : mMap) {
                if(ProgressKeeper.hasProgressKey(listener.progressKey)) visibleCount++;
            }
            if (visibleCount > 0) {
                mTaskNumberDisplayer.setText(getContext().getString(R.string.progresslayout_tasks_in_progress, visibleCount));
                animate().cancel();
                if (getVisibility() != VISIBLE) {
                    setAlpha(0f);
                    setVisibility(VISIBLE);
                    animate().alpha(1f).setDuration(180)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
                }
            } else {
                expanded = false;
                mLinearLayout.animate().cancel();
                mLinearLayout.setVisibility(GONE);
                mFlipArrow.animate().rotation(0f).setDuration(120).start();
                animate().cancel();
                animate().alpha(0f).setDuration(150).withEndAction(() -> {
                    if (ProgressKeeper.getTaskCount() == 0) setVisibility(GONE);
                    setAlpha(1f);
                }).start();
            }
        });
        return false;
    }

    class LayoutProgressListener implements ProgressListener {
        final String progressKey;
        final TextProgressBar textView;
        final LinearLayout.LayoutParams params;
        boolean isAttached = false;
        public LayoutProgressListener(String progressKey) {
            this.progressKey = progressKey;
            textView = new TextProgressBar(getContext());
            textView.setTextPadding(dp(12));
            params = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, dp(30));
            params.bottomMargin = dp(8);
            ProgressKeeper.addListener(progressKey, this);
        }
        @Override
        public void onProgressStarted() {
            post(()-> {
                Log.i("ProgressLayout", "onProgressStarted");
                if(!isAttached) mLinearLayout.addView(textView, params);
                isAttached = true;
            });
        }

        @Override
        public void onProgressUpdated(int progress, int resid, Object... va) {
            post(()-> {
                textView.setProgress(progress);
                if(resid != -1) textView.setText(getContext().getString(resid, va));
                else if(va.length > 0 && va[0] != null)textView.setText((String)va[0]);
                else textView.setText("");
            });
        }

        @Override
        public void onProgressEnded() {
            post(()-> {
                mLinearLayout.removeView(textView);
                isAttached = false;
            });
        }
    }
}
