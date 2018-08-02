package com.asus.robotmotionclient;

import android.util.Log;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;

/**
 * Created by Justin_Liang on 2018/8/1.
 */

public class GamePadHelper {
    /**
     * Log messages identifier
     */
    private static final String TAG = GamePadHelper.class.getSimpleName();
    /**
     * Declare the constant of each button click
     */
    static final int UP = 0;
    static final int LEFT = 1;
    static final int RIGHT = 2;
    static final int DOWN = 3;
    static final int L2TRIGGER = 4;
    static final int R2TRIGGER = 5;
    static final int X = 6;

    int directionPressed = -1; // initialized to -1

    public int getButtonClick(InputEvent event) {
//        if (!isDpadDevice(event)) {
//            return -1;
//        }

        // If the input event is a MotionEvent, check its hat axis values.
        if (event instanceof MotionEvent) {

            // Use the hat axis value to find the D-pad direction
            MotionEvent motionEvent = (MotionEvent) event;
            float xaxis = motionEvent.getAxisValue(MotionEvent.AXIS_HAT_X);
            float yaxis = motionEvent.getAxisValue(MotionEvent.AXIS_HAT_Y);

            // Check if the AXIS_HAT_X value is -1 or 1, and set the D-pad
            // LEFT and RIGHT direction accordingly.
            if (Float.compare(xaxis, -1.0f) == 0) {
                directionPressed = GamePadHelper.LEFT;
            } else if (Float.compare(xaxis, 1.0f) == 0) {
                directionPressed = GamePadHelper.RIGHT;
            }
            // Check if the AXIS_HAT_Y value is -1 or 1, and set the D-pad
            // UP and DOWN direction accordingly.
            else if (Float.compare(yaxis, -1.0f) == 0) {
                directionPressed = GamePadHelper.UP;
            } else if (Float.compare(yaxis, 1.0f) == 0) {
                directionPressed = GamePadHelper.DOWN;
            }
        }

        // If the input event is a KeyEvent, check its key code.
        else if (event instanceof KeyEvent) {
            Log.i(TAG, "KeyEvent");
            // Use the key code to find the D-pad direction.
            KeyEvent keyEvent = (KeyEvent) event;
            if (keyEvent.getKeyCode() == KeyEvent.KEYCODE_DPAD_LEFT) {
                directionPressed = GamePadHelper.LEFT;
            } else if (keyEvent.getKeyCode() == KeyEvent.KEYCODE_DPAD_RIGHT) {
                directionPressed = GamePadHelper.RIGHT;
            } else if (keyEvent.getKeyCode() == KeyEvent.KEYCODE_DPAD_UP) {
                directionPressed = GamePadHelper.UP;
            } else if (keyEvent.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN) {
                directionPressed = GamePadHelper.DOWN;
            } else if (keyEvent.getKeyCode() == KeyEvent.KEYCODE_BUTTON_L2) {
                directionPressed = GamePadHelper.L2TRIGGER;
            } else if (keyEvent.getKeyCode() == KeyEvent.KEYCODE_BUTTON_R2) {
                directionPressed = GamePadHelper.R2TRIGGER;
            } else if (keyEvent.getKeyCode() == KeyEvent.KEYCODE_BUTTON_X) {
                directionPressed = GamePadHelper.X;
            }
        }
        return directionPressed;
    }

    private static float getCenteredAxis(MotionEvent event,
                                         InputDevice device, int axis, int historyPos) {
        final InputDevice.MotionRange range =
                device.getMotionRange(axis, event.getSource());

        // A joystick at rest does not always report an absolute position of
        // (0,0). Use the getFlat() method to determine the range of values
        // bounding the joystick axis center.
        if (range != null) {
            final float flat = range.getFlat();
            final float value =
                    historyPos < 0 ? event.getAxisValue(axis) :
                            event.getHistoricalAxisValue(axis, historyPos);

            // Ignore axis values that are within the 'flat' region of the
            // joystick axis center.
            if (Math.abs(value) > flat) {
                return value;
            }
        }
        return 0;
    }

    public float[] processJoystickInput(MotionEvent event,
                                        int historyPos) {

        InputDevice mInputDevice = event.getDevice();

        // Calculate the horizontal distance to move by
        // using the input value from one of these physical controls:
        // the left control stick, hat axis, or the right control stick.
        float x = getCenteredAxis(event, mInputDevice,
                MotionEvent.AXIS_X, historyPos);
//        if (x == 0) {
//            x = getCenteredAxis(event, mInputDevice,
//                    MotionEvent.AXIS_HAT_X, historyPos);
//        }
//        if (x == 0) {
//            x = getCenteredAxis(event, mInputDevice,
//                    MotionEvent.AXIS_Z, historyPos);
//        }

        // Calculate the vertical distance to move by
        // using the input value from one of these physical controls:
        // the left control stick, hat switch, or the right control stick.
        float y = getCenteredAxis(event, mInputDevice,
                MotionEvent.AXIS_Y, historyPos);
//        if (y == 0) {
//            y = getCenteredAxis(event, mInputDevice,
//                    MotionEvent.AXIS_HAT_Y, historyPos);
//        }
//        if (y == 0) {
//            y = getCenteredAxis(event, mInputDevice,
//                    MotionEvent.AXIS_RZ, historyPos);
//        }

        // Update the ship object based on the new x and y values
        return new float[]{x, y};
    }

    public static boolean isDpadDevice(InputEvent event) {
        // Check that input comes from a device with directional pads.
        return ((event.getSource() & InputDevice.SOURCE_DPAD)
                != InputDevice.SOURCE_DPAD);
    }
}
