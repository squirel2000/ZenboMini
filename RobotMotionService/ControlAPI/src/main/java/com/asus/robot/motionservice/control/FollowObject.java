package com.asus.robot.motionservice.control;

import android.util.Log;

import com.asus.robot.motionservice.control.Class.RobotSpec;
import com.asus.robot.motionservice.control.constant.e_CmdID;
import com.asus.robot.motionservice.control.constant.e_Sensor;

import java.util.Arrays;

/**
 * Created by TingYing_Wu on 2016/11/21.
 */

public class FollowObject {
    private final String TAG = this.getClass().getSimpleName();
    //
    MotionUtil mMotionUtil = new MotionUtil();
    private float[] SensorData;

    // Constants and Variables
    private final static int e_L = 0, e_C = 1, e_R = 2;
    private final static int e_v = 0, e_w = 1;
    private final static int VolumeOfSonar = 3;
    private final static float TurningRatio = 0.25f;

    private float SonarCloseDist = 0.15f, SonarFollowMaxDist = 0.45f;
    private float[] maxTaskSPD = {0.95f * RobotSpec.Vmax, RobotSpec.Vmax / RobotSpec.WHEELBASEBy2_m * 0.15f};
    private float[] maxTaskAcc = {1.00f * RobotSpec.Amax, RobotSpec.Amax / RobotSpec.WHEELBASEBy2_m * 1.00f};


    public FollowObject() {
    }


    public void setVmaxAmax(float Vmax, float Amax) {
        this.maxTaskSPD = new float[]{0.95f * Vmax, Vmax / RobotSpec.WHEELBASEBy2_m * 0.15f};  // Fix the max. rotational speed based on "RobotSpec.Vmax" instead of Vmax; 0.5f / RobotSpec.WHEELBASEBy2_m * 0.20f = 0.9315
        this.maxTaskAcc = new float[]{1.00f * Amax, Amax / RobotSpec.WHEELBASEBy2_m * 1.00f};
    }


    /**
     * Initialize the follow user function
     * absUserPose3D: the location of the user in the inertial (absolute) coordinate
     */
    public void initFollowObject(float Vmax, float Amax, float[] mSensorData) {

        this.SensorData = mSensorData;
        setVmaxAmax(Vmax, Amax);
    }


    /**
     * Follow user based on the sonar-based APF algorithm
     *
     * @param mSensorData
     * @return
     */
    public String followObject(float[] mSensorData, boolean ACFlag) {
        this.SensorData = mSensorData;
        float[] Vel = {0.0f, 0.0f}, BaseTaskSPD = {0.0f, 0.0f};
        float[] dSonar = new float[]{0, 0, 0};  // L, C, R


        if (!isSonarSafety() || ACFlag) {
            // Do nothing ..., Vel = {0.0f, 0.0f};
        } else {
            // Digitize the sonar signal based on the distance of SonarFollowMaxDist
            for (int i = 0; i < VolumeOfSonar; i++)
                dSonar[i] = (SensorData[e_Sensor.Sonar_FL + i] < SonarFollowMaxDist) ? 1 : 0;

            // Determine the rotational speed based on the left and right sonar signals
            Vel[e_w] = Math.signum(dSonar[e_L] - dSonar[e_R]) * maxTaskSPD[e_w];

            //
            if (dSonar[e_C] == 1) {
                Vel[e_v] = (dSonar[e_C] - dSonar[e_L] * TurningRatio - dSonar[e_R] * TurningRatio) * maxTaskSPD[e_v];
            } else if (dSonar[e_L] == 1 || dSonar[e_R] == 1) {        // dSonar[e_C] == 0
                Vel[e_v] = 0.5f * maxTaskSPD[e_v];
            } // else: dSonar == {0, 0, 0}
        }

        // Smooth the output velocity based on the MaxAcc
        BaseTaskSPD[e_v] = mMotionUtil.Bound(Vel[e_v], Vel[e_v] - maxTaskAcc[e_v], Vel[e_v] + maxTaskAcc[e_v]);
        BaseTaskSPD[e_w] = mMotionUtil.Bound(Vel[e_w], Vel[e_w] - maxTaskAcc[e_w], Vel[e_w] + maxTaskAcc[e_w]);

        Log.i(TAG, String.format("followObject(%b), Sonar: %.4f, %.4f, %.4f; MaxTaskSPD = %.4f, %.4f; TaskSPD: ",
                ACFlag, SensorData[e_Sensor.Sonar_FL], SensorData[e_Sensor.Sonar_FC], SensorData[e_Sensor.Sonar_FR], maxTaskSPD[0], maxTaskSPD[1]) + Arrays.toString(BaseTaskSPD));

        // Output the velocity
        short[] targetPose = new short[]{0, 0, (short) (BaseTaskSPD[e_v] * 1000), (short) (Math.toDegrees(BaseTaskSPD[e_w]) * 10)};
        return MotionUtil.cmdBytesToHex(e_CmdID.NeckJointCtrlTrk, targetPose);
    }


    boolean isSonarSafety() {
        for (int i = 0; i < VolumeOfSonar; i++) {
            if (SensorData[e_Sensor.Sonar_FL + i] < SonarCloseDist)
                return false;
        }
        return true;
    }

}
