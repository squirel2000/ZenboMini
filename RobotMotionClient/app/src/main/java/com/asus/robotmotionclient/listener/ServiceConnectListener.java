package com.asus.robotmotionclient.listener;

import com.asus.robot.motionservice.aidl.IMotionControl;

/**
 * Created by Justin_Liang on 2018/5/15.
 */

public interface ServiceConnectListener {
    /**
     * Called when motion service has been connected
     * @param motionControl {@link IMotionControl}
     */
    void onConnected(IMotionControl motionControl);

    /**
     * Called when motion service has been disconnected
     */
    void onDisConnected();
}
