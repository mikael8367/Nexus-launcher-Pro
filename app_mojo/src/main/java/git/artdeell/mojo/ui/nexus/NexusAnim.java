package git.artdeell.mojo.ui.nexus;

import android.animation.Animator;
import android.animation.AnimatorInflater;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.view.animation.LayoutAnimationController;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;

import git.artdeell.mojo.R;

/** Animações e brilhos compartilhados pela interface Nexus. */
public final class NexusAnim {
    private NexusAnim() {
    }

    /** Entrada padrão de uma tela: cards em cascata + animação de toque nos botões. */
    public static void enter(View root) {
        if (root == null) return;
        staggerScreen(root);
        pressAll(root);
    }

    /** Escala suave ao pressionar, sem consumir o evento de clique. */
    public static void press(View view) {
        if (view == null) return;
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    public static void pressAll(View root) {
        walk(root);
    }

    private static void walk(View view) {
        if (view == null) return;
        if (view.isClickable() && isAnimatable(view)) press(view);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) walk(group.getChildAt(i));
        }
    }

    private static boolean isAnimatable(View view) {
        return !(view instanceof Switch) && !(view instanceof SeekBar) && !(view instanceof EditText)
                && !(view instanceof ListView) && !(view instanceof Spinner) && !(view instanceof ProgressBar);
    }

    /** Faz os filhos do container principal entrarem em cascata (fade + subida). */
    public static void staggerScreen(View root) {
        ViewGroup target = findStaggerTarget(root);
        if (target == null) return;
        Context context = target.getContext();
        for (int i = 0; i < target.getChildCount(); i++) {
            View child = target.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(context, 14));
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(i * 45L).setDuration(240).start();
        }
    }

    private static ViewGroup findStaggerTarget(View view) {
        if (!(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        if (group.getChildCount() > 1) return group;
        if (group.getChildCount() == 1) return findStaggerTarget(group.getChildAt(0));
        return null;
    }

    /** Aplica a animação de entrada em cascata a uma lista. */
    public static void animateList(ListView list) {
        if (list == null) return;
        LayoutAnimationController controller = AnimationUtils.loadLayoutAnimation(
                list.getContext(), R.anim.nx_layout_animation);
        list.setLayoutAnimation(controller);
        list.scheduleLayoutAnimation();
    }

    /** Brilho pulsante (alpha) em uma view, ex.: halo do logo. */
    public static Animator glow(View view) {
        return start(view, R.animator.nx_pulse);
    }

    /** Respiração suave (escala) em uma view. */
    public static Animator breathe(View view) {
        return start(view, R.animator.nx_breathe);
    }

    private static Animator start(View view, int animatorRes) {
        if (view == null) return null;
        Animator animator = AnimatorInflater.loadAnimator(view.getContext(), animatorRes);
        animator.setTarget(view);
        animator.start();
        return animator;
    }

    public static void animateProgress(ProgressBar bar, int value) {
        if (bar == null) return;
        ObjectAnimator.ofInt(bar, "progress", bar.getProgress(), value).setDuration(420).start();
    }

    /** Flash rápido, usado ao selecionar um item de navegação. */
    public static void pulse(View view) {
        if (view == null) return;
        view.animate().cancel();
        view.setAlpha(0.55f);
        view.animate().alpha(1f).setDuration(260).start();
    }

    /** Entrada dos diálogos (fade + leve escala). */
    public static void dialogIn(View decor) {
        if (decor == null) return;
        decor.setAlpha(0f);
        decor.setScaleX(0.97f);
        decor.setScaleY(0.97f);
        decor.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(190).start();
    }

    public static float dp(Context context, float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics());
    }
}
