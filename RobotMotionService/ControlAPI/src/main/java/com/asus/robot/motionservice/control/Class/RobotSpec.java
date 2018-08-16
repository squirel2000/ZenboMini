package com.asus.robot.motionservice.control.Class;

/**
 * Created by Justin_Liang on 2018/5/28.
 */

public class RobotSpec {
    // final static variables
    // Hardware, mechanical parameters matched with those defined in MCU
    public final static float maxYawAngle = (float) Math.toRadians(45), minYawAngle = (float) Math.toRadians(-45), maxYawVel = (float) Math.toRadians(150);   // Not confirm yet
    public final static float maxPitchAngle = (float) Math.toRadians(50), minPitchAngle = (float) Math.toRadians(-10), maxPitchVel = (float) Math.toRadians(140);
    public final static float WHEELBASE_m = 0.11f;            // WHEELBASE_m = 0.2147 m
    public final static float WHEELBASEBy2_m = 0.055f;        // WHEELBASEBy2_m = 0.10735 (m) = 0.2147/2 m

    // Modified on 2018/07/19
    public static float Vmax = 0.3f;      // 4 (rad/s) / 360*2*PI*radius : (m/sec)
    public static float OmegaMax = 200;   // unit deg/s
    public static float Amax = 0.3f;      // 4 (rad/s) / 360*2*PI*radius : (m/sec^2)
    public static final float motorAccMax = 0.3f; // default acc limitation
    public static final float pitchAccMax = 280;
    public static float[] maxTaskSPD = {Vmax, (float) Math.toRadians(OmegaMax)};                     // in m/sec and rad/sec
    // MCU tolerance range
    public static float distance_min = 0.02f, angle_min = (float) Math.toRadians(1.5f);

    public void setVmax(float Vmax) {
        this.Vmax = Vmax;
        this.maxTaskSPD = new float[]{Vmax, Vmax / WHEELBASEBy2_m};
    }

    public void setAmx(float Amax) {
        this.Amax = Amax;
    }
}
