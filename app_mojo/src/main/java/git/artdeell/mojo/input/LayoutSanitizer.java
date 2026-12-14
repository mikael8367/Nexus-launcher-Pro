package git.artdeell.mojo.input;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class LayoutSanitizer {

    private static boolean isValidFormula(String formula) {
        return ControlData.isValidExpression(formula);
    }

    private static boolean isSaneData(ControlData controlData) {
        if(controlData == null) return false;
        if(controlData.getWidth() <= 0 || controlData.getHeight() <= 0) return false;
        return isValidFormula(controlData.dynamicX) && isValidFormula(controlData.dynamicY);
    }

    private static boolean checkEntry(Object entry) {
        if(entry == null) return false;
        if(entry instanceof ControlData) {
            return isSaneData((ControlData) entry);
        }else if(entry instanceof ControlDrawerData) {
            ControlDrawerData drawerData = (ControlDrawerData) entry;
            if(drawerData.properties == null) return false;
            if(!isSaneData(drawerData.properties)) return false;
            sanitizeList(drawerData.buttonProperties);
            return true;
        }else return false;
    }

    private static boolean sanitizeList(List<?> controlDataList) {
        if(controlDataList == null) return false;
        boolean madeChanges = false;
        Iterator<?> iterator = controlDataList.iterator();
        while(iterator.hasNext()) {
            if(!checkEntry(iterator.next())) {
                madeChanges = true;
                iterator.remove();
            }
        }
        return madeChanges;
    }

    /**
     * Check all buttons in a control layout and ensure they're sane (contain values valid enough
     * to be displayed properly). Removes any buttons deemed not sane.
     * @param controls the original control layout.
     * @return whether the sanitization process made any changes to the layout
     */
    public static boolean sanitizeLayout(CustomControls controls) {
        if (controls == null) return false;
        if (controls.mControlDataList == null) controls.mControlDataList = new ArrayList<>();
        if (controls.mDrawerDataList == null) controls.mDrawerDataList = new ArrayList<>();
        if (controls.mJoystickDataList == null) controls.mJoystickDataList = new ArrayList<>();
        boolean madeChanges = sanitizeList(controls.mControlDataList);
        if(sanitizeList(controls.mDrawerDataList)) madeChanges = true;
        if(sanitizeList(controls.mJoystickDataList)) madeChanges = true;
        return madeChanges;
    }
}
