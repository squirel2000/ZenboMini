package com.asus.robot.motionservice.control.listener;

/**
 * Created by Justin_Liang on 2018/5/8.
 */

public interface SensorListener {
    /**
     * Called when sensor manager update sensor data
     * @param sensorData
     */
    void onSensorChanged(float[] sensorData);

    /**
     * Called when control manager update status data
     * @param statusData
     */
    void onStatusChanged(int[] statusData);

    /**
     * Called when data science service detect collision
     * @param collisionMode
     */
    void onCollisionDetected(int collisionMode);

    /**
     * Called when color sensor
     * @param result
     */
    void onColorSensorChanged(int result);
}
