
package age.of.civilizations2.jakowski.lukasz;

import age.of.civilizations2.jakowski.lukasz.CFG;
import age.of.civilizations2.jakowski.lukasz.TouchManager;

public class Touch {
    private static int mousePosX = 0;
    private static int mousePosY = 0;
    public static boolean sAMD = false;

    // Native multi-touch bookkeeping: libGDX delivers one event per pointer, so
    // every finger is tracked here. The primary pointer drives the menus/map
    // exactly like before; a second finger on the map starts a pinch gesture.
    private static final int MAX_POINTERS = 4;
    private static final int[] pointerX = new int[MAX_POINTERS];
    private static final int[] pointerY = new int[MAX_POINTERS];
    private static int primaryPointer = -1;
    private static int secondPointer = -1;
    private static boolean primaryOnUI = false;
    private static boolean suppressClickOnUp = false;

    private static boolean validPointer(int pointer) {
        return pointer >= 0 && pointer < MAX_POINTERS;
    }

    public static final void setMousePosXY(int nMousePosX, int nMousePosY) {
        if (CFG.menus.isSomethingHovered()) {
            CFG.setRenderO(true);
        }
        mousePosX = nMousePosX;
        mousePosY = nMousePosY;
    }

    public static final int getMousePosX() {
        return mousePosX;
    }

    public static final int getMousePosY() {
        return mousePosY;
    }

    public final void actionDown(int nPosX, int nPosY, int nPointer, int button) {
        if (validPointer(nPointer)) {
            pointerX[nPointer] = nPosX;
            pointerY[nPointer] = nPosY;
        }
        if (primaryPointer < 0) {
            primaryPointer = nPointer;
            primaryOnUI = false;
            CFG.menus.resetMobileHover();
            if (CFG.menus.actionDown(nPosX, nPosY)) {
                primaryOnUI = true;
            } else {
                if (CFG.map == null) return;
                if (sAMD) {
                    CFG.map.getTouchMgr().iSBXX = nPosX;
                    CFG.map.getTouchMgr().iSBXY = nPosY;
                    CFG.map.getTouchMgr().iSBXW = 1;
                    CFG.map.getTouchMgr().iSBXH = 1;
                    CFG.map.getTouchMgr();
                    TouchManager.bSMD = true;
                    CFG.brushMode = false;
                    sAMD = false;
                } else {
                    CFG.map.getTouchMgr().actionDown(nPosX, nPosY, nPointer, button);
                }
            }
            return;
        }
        // Second finger while the first one is dragging the map: native pinch
        // (zoom + pan around the midpoint of both fingers).
        if (secondPointer < 0 && !primaryOnUI && !CFG.getIsDesktop() && CFG.map != null
                && !CFG.map.getMpS().getScaleMode() && validPointer(primaryPointer)) {
            secondPointer = nPointer;
            CFG.map.getTouchMgr().startNativePinch(pointerX[primaryPointer], pointerY[primaryPointer], nPosX, nPosY);
        }
    }

    public final void actionMove(int nPosX, int nPosY, int nPosX2, int nPosY2) {
        if (CFG.map == null) return;
        CFG.map.getTouchMgr().actionMove(nPosX, nPosY, nPosX2, nPosY2);
    }

    public final void actionMove(int nPosX, int nPosY, int nPointer) {
        if (validPointer(nPointer)) {
            pointerX[nPointer] = nPosX;
            pointerY[nPointer] = nPosY;
        }
        if (CFG.map == null) return;
        if (secondPointer >= 0 && (nPointer == primaryPointer || nPointer == secondPointer)
                && validPointer(primaryPointer) && validPointer(secondPointer)) {
            CFG.map.getTouchMgr().updateNativePinch(pointerX[primaryPointer], pointerY[primaryPointer], pointerX[secondPointer], pointerY[secondPointer]);
            return;
        }
        if (primaryPointer < 0) {
            // A pinch just ended: the remaining finger continues panning.
            primaryPointer = nPointer;
        }
        if (nPointer == primaryPointer && !CFG.map.getMpS().getScaleMode() && !CFG.menus.actionMove(nPosX, nPosY)) {
            CFG.map.getTouchMgr().actionMove(nPosX, nPosY);
        }
    }

    public final void actionUp(int nPosX, int nPosY, int nPointer, int button) {
        if (secondPointer >= 0 && (nPointer == secondPointer || nPointer == primaryPointer)) {
            // One finger of the pinch lifted: keep the scale, re-anchor the pan and
            // let the remaining finger continue without a jump. Its eventual lift
            // must not be treated as a tap.
            secondPointer = -1;
            primaryPointer = -1;
            suppressClickOnUp = true;
            CFG.map.getTouchMgr().endNativePinch();
            return;
        }
        if (nPointer == primaryPointer) {
            primaryPointer = -1;
            if (suppressClickOnUp) {
                suppressClickOnUp = false;
                Touch.resetAllModes();
                return;
            }
            if (!CFG.menus.actionUp(nPosX, nPosY, nPointer, button)) {
                if (CFG.map == null) {
                    Touch.resetAllModes();
                    return;
                }
                CFG.map.getTouchMgr().actionUp(nPosX, nPosY, nPointer, button);
            }
            Touch.resetAllModes();
        } else if (CFG.map != null && CFG.map.getMpS().getScaleMode()) {
            Touch.resetAllModes();
        }
        if (primaryPointer < 0 && secondPointer < 0) {
            // The remaining pinch finger lifted without moving: the tap guard
            // must not leak into the next touch.
            suppressClickOnUp = false;
        }
    }

    public final void actionMove_Hover(int nPosX, int nPosY) {
        if (CFG.menus.getFromViewID() < 0) {
            CFG.menus.actionMove_Hover(nPosX, nPosY);
            CFG.menus.updateHoveredMenuElement_Hover(nPosX, nPosY);
            if (CFG.map != null) {
                CFG.menus.updateHoveredProvince_Hover(nPosX, nPosY);
            }
            if (CFG.menus.get_MenuElementHover_IsInView()) {
                CFG.setRenderO(true);
            }
        }
    }

    public static final void resetAllModes() {
        // Self-heal pointer state: a lost touchUp (window focus change, long GC)
        // used to leave primaryPointer set and silently swallow the next click.
        primaryPointer = -1;
        secondPointer = -1;
        suppressClickOnUp = false;
        CFG.menus.setActiveMenuID(-1);
        CFG.menus.setActiveMenuElemeID(-1);
        CFG.menus.setSliderMenuMode(false);
        CFG.menus.setSliderMenuTitleMode(false);
        CFG.menus.setSliderMenuResizeMode(false);
        CFG.menus.setSliderMode(false);
        CFG.menus.setSlideMapMode(false);
        CFG.menus.setTextSliderMode(false);
        CFG.menus.setSliderMenuCloseMode(false);
        CFG.menus.setKeyboardMode(false);
        CFG.menus.setFlagEditorMode(false);
        CFG.menus.setGraphMode(false);
        CFG.menus.setGraphButtonMode(false);
        CFG.menus.setGraphButtonModeX(false);
        CFG.menus.setGraphButtonMode2(false);
        CFG.menus.setColorPickerMode(false);
        if (CFG.map != null) {
            CFG.map.getTouchMgr().setActionMap(false);
            CFG.map.getMpS().resetScaleInfo();
            CFG.map.getMpSl().resetScrollInfo();
        }
    }
}
