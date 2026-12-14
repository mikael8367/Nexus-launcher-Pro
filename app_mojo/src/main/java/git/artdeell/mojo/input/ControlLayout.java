package git.artdeell.mojo.input;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Point;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import com.google.gson.JsonSyntaxException;

import git.artdeell.mojo.R;
import git.artdeell.mojo.game.GameView;
import git.artdeell.mojo.game.platform.Platform;
import git.artdeell.mojo.input.buttons.ControlButton;
import git.artdeell.mojo.input.buttons.ControlDrawer;
import git.artdeell.mojo.input.buttons.ControlInterface;
import git.artdeell.mojo.input.buttons.ControlJoystick;
import git.artdeell.mojo.input.buttons.ControlSubButton;
import git.artdeell.mojo.prefs.LauncherPreferences;
import git.artdeell.mojo.ui.nexus.ControlEditDialog;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class ControlLayout extends FrameLayout {
	protected CustomControls mLayout;
	/* Accessible when inside the game by ControlInterface implementations, cached for perf. */
	private GameView mGameSurface = null;

	/* Cache to buttons for performance purposes */
	private List<ControlInterface> mButtons;
	private boolean mControlVisible = false;

	private float mButtonsOpacity = 1.0f;

	private ControlButtonMenuListener mMenuListener;

	private boolean mEditing = false;

	public ControlLayout(Context ctx) {
		super(ctx);
	}

	public ControlLayout(Context ctx, AttributeSet attrs) {
		super(ctx, attrs);
	}


	public void loadLayout(String jsonPath) throws IOException, JsonSyntaxException {
		Point size = new Point(getWidth(), getHeight());
        try {
            CustomControls layout = LayoutConverter.loadAndConvertIfNecessary(size, jsonPath);
            loadLayout(layout);
        }catch (IOException | JsonSyntaxException e) {
            // Load an empty layout on exception to avoid breakage
            CustomControls customControls = new CustomControls();
            customControls.mLayoutBitmaps = LayoutBitmaps.createEmpty();
            loadLayout(customControls);
            throw e;
        }
	}

	public void loadLayout(CustomControls controlLayout) {
		this.mButtonsOpacity = (float) LauncherPreferences.PREF_BUTTON_TRANSPARENCY / 100;
		if(controlLayout != null) {
			LayoutSanitizer.sanitizeLayout(controlLayout);
		}

		removeAllButtons();
		if(mLayout != null) {
			mLayout.mControlDataList = null;
			mLayout = null;
		}

		System.gc();
		mapTable.clear();

		// Cleanup buttons only when input layout is null
		if (controlLayout == null) return;

		mLayout = controlLayout;

		// Joystick(s) first, to workaround the touch dispatch
		for(ControlJoystickData joystick : mLayout.mJoystickDataList){
			addJoystickView(joystick);
		}

		//CONTROL BUTTON
		for (ControlData button : controlLayout.mControlDataList) {
			addControlView(button);
		}

		//CONTROL DRAWER
		for(ControlDrawerData drawerData : controlLayout.mDrawerDataList){
			addDrawerView(drawerData);
		}

		mLayout.scaledAt = LauncherPreferences.PREF_BUTTONSIZE;

		mButtons = null;
		getButtonChildren(); // Force refresh
	} // loadLayout

	//CONTROL BUTTON
	private void addControlView(ControlData controlButton) {
		final ControlButton view = new ControlButton(this, controlButton);
		view.setAlpha(view.getProperties().opacity * mButtonsOpacity);
		view.setFocusable(false);
		view.setFocusableInTouchMode(false);
		addView(view);
	}

	// CONTROL DRAWER
	private ControlDrawer addDrawerView(ControlDrawerData drawerData){
		final ControlDrawer view = new ControlDrawer(this, drawerData);

		view.setAlpha(view.getProperties().opacity * mButtonsOpacity);
		view.setFocusable(false);
		view.setFocusableInTouchMode(false);
		addView(view);
		//CONTROL SUB BUTTON
		for (ControlData subButton : view.getDrawerData().buttonProperties) {
			addSubView(view, subButton);
		}
		return view;
	}

	//CONTROL SUB-BUTTON
	private void addSubView(ControlDrawer drawer, ControlData controlButton){
		final ControlSubButton view = new ControlSubButton(this, controlButton, drawer);
		view.setAlpha(view.getProperties().opacity * mButtonsOpacity);
		view.setFocusable(false);
		view.setFocusableInTouchMode(false);
		addView(view);
		drawer.addButton(view);
	}

	// JOYSTICK BUTTON
	private void addJoystickView(ControlJoystickData data){
		ControlJoystick view = new ControlJoystick(this, data);
		view.setAlpha(view.getProperties().opacity * mButtonsOpacity);
		view.setFocusable(false);
		view.setFocusableInTouchMode(false);
		addView(view);
	}


	private void removeAllButtons() {
		mButtons = null;
		for(ControlInterface button : getButtonChildren()){
			if (button instanceof ControlButton) ((ControlButton) button).releaseIfPressed();
			removeView(button.getControlView());
		}

		System.gc();
		//i wanna be sure that all the removed Views will be removed after a reload
		//because if frames will slowly go down after many control changes it will be warm and bad
	}

	public void toggleControlVisible(){
		mControlVisible = !mControlVisible;
		setControlVisible(mControlVisible);
	}

	public float getLayoutScale(){
		return mLayout.scaledAt;
	}

	public CustomControls getLayout(){
		return mLayout;
	}

	public void setControlVisible(boolean isVisible) {
		mControlVisible = isVisible;
		for(ControlInterface button : getButtonChildren()){
            // Avoid going through the JNI each time.
            button.setVisible(((button.getProperties().displayInGame && Platform.isGrabbing()) || (button.getProperties().displayInMenu && !Platform.isGrabbing())) && isVisible);
		}
	}

	public List<ControlInterface> getButtonChildren(){
		if(mButtons == null){
			mButtons = new ArrayList<>();
			for(int i=0; i<getChildCount(); ++i){
				View v = getChildAt(i);
				if(v instanceof ControlInterface)
					mButtons.add(((ControlInterface) v));
			}
		}

		return mButtons;
	}

	public void refreshControlButtonPositions(){
		requestLayout();
	}

	final HashMap<View, ControlInterface> mapTable = new HashMap<>();

	private static boolean eventInViewBounds(MotionEvent event, View view, int pointerId) {
		int index = event.findPointerIndex(pointerId);
		if (index < 0) index = 0;
		float x = event.getX(index);
		float y = event.getY(index);
		return x > view.getLeft() && x < view.getRight() && y > view.getTop() && y < view.getBottom();
	}

	//While this is called onTouch, this should only be called from a ControlButton.
	public void onTouch(View v, MotionEvent ev, int pointerId) {
		MotionEvent mapped = MotionEvent.obtain(ev);
		mapped.offsetLocation(v.getX(), v.getY());
		try {
			onMappedTouch(v, mapped, pointerId);
		} finally {
			mapped.recycle();
		}
	}

	private void onMappedTouch(View v, MotionEvent ev, int pointerId) {
		int action = ev.getActionMasked();
		ControlInterface lastControlButton = mapTable.get(v);

		if (action == MotionEvent.ACTION_CANCEL
				|| action == MotionEvent.ACTION_UP
				|| (action == MotionEvent.ACTION_POINTER_UP
					&& ev.getPointerId(ev.getActionIndex()) == pointerId)) {
			if (lastControlButton != null) lastControlButton.handleReleased();
			mapTable.put(v, null);
			return;
		}
		if (action == MotionEvent.ACTION_POINTER_UP) return; // outro dedo saiu

		if (action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_DOWN) return;
		if (ev.findPointerIndex(pointerId) == -1) return;

		//Optimization pass to avoid looking at all children again
		if (lastControlButton != null) {
			if (eventInViewBounds(ev, lastControlButton.getControlView(), pointerId)) {
				return;
			}
		}

		//Release last keys
		if (lastControlButton != null) lastControlButton.handleReleased();
		mapTable.remove(v);

		// Update the state of all swipeable buttons
		for (ControlInterface button : getButtonChildren()) {
			if (!button.getProperties().isSwipeable) continue;
			if (button.getControlView().getVisibility() != View.VISIBLE) continue;
			if (eventInViewBounds(ev, button.getControlView(), pointerId)) {
				//Press the new key
				if (!button.equals(lastControlButton)) {
					button.handlePressed();
					mapTable.put(v, button);
					return;
				}

			}
		}
	}

    @SuppressLint("ClickableViewAccessibility")
	@Override
	public boolean onTouchEvent(MotionEvent event) {
		return true;
	}

	public boolean hasMenuButton() {
		for(ControlInterface controlInterface : getButtonChildren()){
			for (int keycode : controlInterface.getProperties().keycodes) {
				if (keycode == ControlData.SPECIALBTN_MENU) return true;
			}
		}
		return false;
	}

	public void setMenuListener(ControlButtonMenuListener menuListener) {
		this.mMenuListener = menuListener;
	}

	public void notifyAppMenu() {
		if(mMenuListener != null) mMenuListener.onClickedMenu();
	}

	/** Cached getter for perf purposes */
	public GameView getGameSurface(){
		if(mGameSurface == null){
			mGameSurface = findViewById(R.id.main_game_render_view);
		}
		return mGameSurface;
	}

	// Copied from https://android.googlesource.com/platform/frameworks/base/+/master/core/java/android/widget/FrameLayout.java
	// (and edited to avoid laying out control buttons)
	@SuppressWarnings("RtlHardcoded") // Handled explicitly via getAbsoluteGravity()
	private void layoutNonButtonChildren(int left, int top, int right, int bottom) {
		final int count = getChildCount();
		final int parentLeft = getPaddingLeft();
		final int parentRight = right - left - getPaddingRight();
		final int parentTop = getPaddingTop();
		final int parentBottom = bottom - top - getPaddingBottom();
		final int layoutDirection = getLayoutDirection();
		for (int i = 0; i < count; i++) {
			final View child = getChildAt(i);
			if(child instanceof ControlInterface || child.getVisibility() == GONE) continue;
			final LayoutParams lp = (LayoutParams) child.getLayoutParams();
			final int width = child.getMeasuredWidth();
			final int height = child.getMeasuredHeight();
			int childLeft, childTop;
			int gravity = lp.gravity;
			if (gravity == -1) {
				gravity = Gravity.START | Gravity.TOP;
			}
			final int absoluteGravity = Gravity.getAbsoluteGravity(gravity, layoutDirection);
			switch (absoluteGravity & Gravity.HORIZONTAL_GRAVITY_MASK) {
				case Gravity.CENTER_HORIZONTAL:
					childLeft = parentLeft + (parentRight - parentLeft - width) / 2 +
							lp.leftMargin - lp.rightMargin;
					break;
				case Gravity.RIGHT:
					childLeft = parentRight - width - lp.rightMargin;
					break;
				case Gravity.LEFT:
				default:
					childLeft = parentLeft + lp.leftMargin;
			}
			switch (gravity & Gravity.VERTICAL_GRAVITY_MASK) {
				case Gravity.TOP:
				default:
					childTop = parentTop + lp.topMargin;
					break;
				case Gravity.CENTER_VERTICAL:
					childTop = parentTop + (parentBottom - parentTop - height) / 2 +
							lp.topMargin - lp.bottomMargin;
					break;
				case Gravity.BOTTOM:
					childTop = parentBottom - height - lp.bottomMargin;
					break;
			}
			child.layout(childLeft, childTop, childLeft + width, childTop + height);
		}
	}

	@Override
	protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
		layoutNonButtonChildren(left, top, right, bottom);
		int w = right - left;
		int h = bottom - top;

		for(ControlInterface controlInterface : getButtonChildren()) {
			ControlData properties = controlInterface.getProperties();
			View interfaceView = controlInterface.getControlView();

			int width = (int) properties.getWidth();
			int height = (int) properties.getHeight();

			interfaceView.measure(
					MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
					MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
			);

			if(!changed && !interfaceView.isLayoutRequested()) {
				interfaceView.layout(
						interfaceView.getLeft(), interfaceView.getTop(),
						interfaceView.getRight(), interfaceView.getBottom()
				);
			} else {
				int l = (int) (properties.insertDynamicPos(properties.dynamicX, w, h) + left);
				int t = (int) (properties.insertDynamicPos(properties.dynamicY, w, h) + top);

				int r = l + width;
				int b = t + height;
				interfaceView.layout(l, t, r, b);
			}
			if (controlInterface instanceof ControlDrawer) ((ControlDrawer) controlInterface).syncIfMoved();
		}
	}

	public boolean areControlVisible(){
		return mControlVisible;
	}

	// ==================== MODO DE EDIÇÃO ====================

	public boolean isEditing() {
		return mEditing;
	}

	public void setEditing(boolean editing) {
		mEditing = editing;
		for (ControlInterface button : getButtonChildren()) {
			if (button instanceof ControlDrawer) {
				ControlDrawer drawer = (ControlDrawer) button;
				drawer.areButtonsVisible = editing;
				drawer.setSubButtonsVisible(editing);
			}
			button.setVisible(true);
			button.getControlView().setAlpha(editing ? 1f : mButtonsOpacity * button.getProperties().opacity);
		}
	}

	/** Recarrega o layout atual (usado após editar um controle). */
	public void reload() {
		CustomControls data = mLayout;
		if (data == null) return;
		boolean editing = mEditing;
		mLayout = null;
		loadLayout(data);
		setControlVisible(mControlVisible);
		if (editing) setEditing(true);
	}

	public void addNewButton() {
		if (mLayout == null) return;
		ControlData data = new ControlData("Novo", new int[]{}, "0.5 * ${screen_width}", "0.5 * ${screen_height}");
		data.bgColor = 0x66171222;
		data.strokeColor = 0x668B5CF6;
		data.strokeWidth = 1.5f;
		data.cornerRadius = 25;
		data.opacity = 1f;
		mLayout.mControlDataList.add(data);
		reload();
	}

	public void removeControl(ControlInterface button) {
		if (mLayout == null) return;
		ControlData properties = button.getProperties();
		if (button instanceof ControlDrawer) {
			mLayout.mDrawerDataList.remove(((ControlDrawer) button).getDrawerData());
		} else if (button instanceof git.artdeell.mojo.input.buttons.ControlSubButton) {
			((git.artdeell.mojo.input.buttons.ControlSubButton) button).parentDrawer.drawerData.buttonProperties.remove(properties);
		} else if (button instanceof ControlJoystick) {
			mLayout.mJoystickDataList.remove(properties);
		} else {
			mLayout.mControlDataList.remove(properties);
		}
		reload();
	}

	public void openEditDialog(ControlInterface button) {
		new ControlEditDialog(getContext(), this, button).show();
	}

	public boolean saveToPath(String path) {
		if (mLayout == null) return false;
		mLayout.scaledAt = LauncherPreferences.PREF_BUTTONSIZE;
		try {
			java.io.File parent = new java.io.File(path).getParentFile();
			if (parent != null && !parent.exists()) parent.mkdirs();
			mLayout.save(path);
			return true;
		} catch (IOException e) {
			git.artdeell.mojo.Tools.showError(getContext(), e);
			return false;
		}
	}

	public LayoutBitmaps getBitmaps() {
		return mLayout.mLayoutBitmaps;
	}

	public void updateButtonOpacity() {
		mButtonsOpacity = Math.max(0, Math.min(1, (float) LauncherPreferences.PREF_BUTTON_TRANSPARENCY / 100));
		for(ControlInterface button : getButtonChildren()) {
			button.getControlView().setAlpha(mButtonsOpacity * button.getProperties().opacity);
		}
	}
}
