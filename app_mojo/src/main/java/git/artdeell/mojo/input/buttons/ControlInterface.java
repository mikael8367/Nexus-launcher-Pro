package git.artdeell.mojo.input.buttons;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static git.artdeell.mojo.prefs.LauncherPreferences.PREF_BUTTONSIZE;

import android.annotation.SuppressLint;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.CallSuper;
import androidx.annotation.NonNull;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.game.platform.Platform;
import git.artdeell.mojo.game.platform.input.PlatformGrabListener;
import git.artdeell.mojo.input.ControlData;
import git.artdeell.mojo.input.ControlLayout;
import git.artdeell.mojo.input.LayoutBitmaps;

/**
 * Interface injecting custom behavior to a View.
 * Sending keys has to be implemented by sub classes.
 */
public interface ControlInterface extends PlatformGrabListener {
    /**
     * Get this ControlInterface implementation as a View.
     * @return this
     */
    View getControlView();

    ControlData getProperties();

    default void setProperties(ControlData properties) {
        setProperties(properties, true);
    }

    default void setVisible(boolean isVisible) {
        if(getProperties().isHideable)
            getControlView().setVisibility(isVisible ? VISIBLE : GONE);
    }

    void handlePressed();
    void handleReleased();

    @Override
    default void onGrabState(boolean isGrabbing) {
        ControlLayout parent = getControlLayoutParent();
        if (parent == null) return;
        if (parent.isEditing()) return;
        setVisible(((getProperties().displayInGame && isGrabbing) || (getProperties().displayInMenu && !isGrabbing))
                && parent.areControlVisible());
    }

    default ControlLayout getControlLayoutParent() {
        return (ControlLayout) getControlView().getParent();
    }

    /**
     * Apply conversion steps for when the view is created
     */
    default ControlData preProcessProperties(ControlData properties, ControlLayout layout) {
        //Size
        properties.setWidth(properties.getWidth() / layout.getLayoutScale() * PREF_BUTTONSIZE);
        properties.setHeight(properties.getHeight() / layout.getLayoutScale() * PREF_BUTTONSIZE);

        //Visibility
        properties.isHideable = !properties.containsKeycode(ControlData.SPECIALBTN_TOGGLECTRL) && !properties.containsKeycode(ControlData.SPECIALBTN_VIRTUALMOUSE);

        return properties;
    }

    default void updateProperties() {
        setProperties(getProperties());
    }

    /* This function should be overridden to store the properties */
    @CallSuper
    default void setProperties(ControlData properties, boolean changePos) {
        if(changePos && !getControlView().isInLayout()) {
            getControlView().requestLayout();
        }
    }

    /**
     * Apply the background according to properties
     */
    default void setBackground() {
        Drawable drawable = getControlView().getBackground();
        String bitmapTag = getProperties().bitmapTag;
        if(Tools.isValidString(bitmapTag)) {
            LayoutBitmaps storage = getControlLayoutParent().getBitmaps();
            Bitmap bgBitmap = storage.getBitmap(getProperties().bitmapTag);
            if(drawable instanceof BitmapDrawable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ((BitmapDrawable)drawable).setBitmap(bgBitmap);
            }else {
                drawable = new BitmapDrawable(getControlView().getResources(), bgBitmap);
            }
        }else {
            GradientDrawable gd = drawable instanceof GradientDrawable ?
                    (GradientDrawable) drawable : new GradientDrawable();
            gd.setColor(getProperties().bgColor);
            gd.setStroke((int) Tools.dpToPx(getProperties().strokeWidth * (getControlLayoutParent().getLayoutScale()/100f)), getProperties().strokeColor);
            gd.setCornerRadius(computeCornerRadius(getProperties().cornerRadius));
            drawable = gd;
        }

        getControlView().setBackground(drawable);
    }

    /**
     * Apply the dynamic equation on the x axis.
     *
     * @param dynamicX The equation to compute the position from
     */
    default void setDynamicX(String dynamicX) {
        getProperties().dynamicX = dynamicX;
    }

    /**
     * Apply the dynamic equation on the y axis.
     *
     * @param dynamicY The equation to compute the position from
     */
    default void setDynamicY(String dynamicY) {
        getProperties().dynamicY = dynamicY;
    }

    /**
     * Generate a dynamic equation from an absolute position, used to scale properly across devices
     *
     * @param x The absolute position on the horizontal axis
     * @return The equation as a String
     */
    default String generateDynamicX(float x) {
        int width = getControlLayoutParent().getWidth();
        if (width <= 0) return Float.toString(Math.max(0, x));
        if (x + (getProperties().getWidth() / 2f) > width / 2f) {
            return (x + getProperties().getWidth()) / width + " * ${screen_width} - ${width}";
        } else {
            return x / width + " * ${screen_width}";
        }
    }

    /**
     * Generate a dynamic equation from an absolute position, used to scale properly across devices
     *
     * @param y The absolute position on the vertical axis
     * @return The equation as a String
     */
    default String generateDynamicY(float y) {
        int height = getControlLayoutParent().getHeight();
        if (height <= 0) return Float.toString(Math.max(0, y));
        if (y + (getProperties().getHeight() / 2f) > height / 2f) {
            return (y + getProperties().getHeight()) / height + " * ${screen_height} - ${height}";
        } else {
            return y / height + " * ${screen_height}";
        }
    }

    /**
     * Convert a corner radius percentage into a px corner radius
     */
    default float computeCornerRadius(float radiusInPercent) {
        float minSize = Math.min(getProperties().getWidth(), getProperties().getHeight());
        return (minSize / 2) * (radiusInPercent / 100);
    }

    /**
     * Wrapper for multiple injections at once
     */
    default void injectBehaviors() {
        injectProperties();
        injectTouchEventBehavior();
        injectLayoutParamBehavior();
        injectGrabListenerBehavior();
    }

    /**
     * Inject the grab listener, remove it when the view is gone
     */
    default void injectGrabListenerBehavior() {
        if (getControlView() == null) {
            Log.e(ControlInterface.class.toString(), "Failed to inject grab listener behavior !");
            return;
        }


        getControlView().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
                Platform.addGrabListener(ControlInterface.this);
                getControlView().removeOnAttachStateChangeListener(this);
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                Platform.removeGrabListener(ControlInterface.this);
            }
        });


    }

    default void injectProperties() {
        getControlView().post(() -> getControlView().setTranslationZ(10));
    }

    /**
     * Inject a touch listener on the view.
     * Em modo de edição, o controle é arrastado e um toque abre o editor.
     */
    default void injectTouchEventBehavior() {
        getControlView().setOnTouchListener(new View.OnTouchListener() {
            private float downRawX, downRawY;
            private float startX, startY;
            private boolean moved;

            @SuppressLint("ClickableViewAccessibility")
            @Override
            public boolean onTouch(View view, MotionEvent event) {
                ControlLayout parent = getControlLayoutParent();
                if (parent == null || !parent.isEditing()) {
                    view.onTouchEvent(event);
                    return true;
                }
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startX = view.getX();
                        startY = view.getY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (!moved && (Math.abs(dx) > 8 || Math.abs(dy) > 8)) moved = true;
                        if (!moved) return true;
                        view.setX(Math.max(0, Math.min(parent.getWidth() - view.getWidth(), startX + dx)));
                        view.setY(Math.max(0, Math.min(parent.getHeight() - view.getHeight(), startY + dy)));
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        float finalX = view.getX();
                        float finalY = view.getY();
                        view.setTranslationX(0);
                        view.setTranslationY(0);
                        if (moved) {
                            getProperties().dynamicX = generateDynamicX(finalX);
                            getProperties().dynamicY = generateDynamicY(finalY);
                            updateProperties();
                            view.requestLayout();
                        } else if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                            parent.openEditDialog(ControlInterface.this);
                        }
                        return true;
                    default:
                        return true;
                }
            }
        });
    }

    default void injectLayoutParamBehavior() {
        getControlView().addOnLayoutChangeListener((v, l, t, r, b, ol, or, ot, ob) -> setBackground());
    }

    static float getMarginDistance() {
        return Tools.dpToPx(2);
    }
}
