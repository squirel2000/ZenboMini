package com.asus.robot.motionservice.control;

import android.util.Log;

import com.asus.robot.motionservice.control.Class.RobotSpec;
import com.asus.robot.motionservice.control.constant.e_Base;
import com.asus.robot.motionservice.control.constant.e_BumpingStatus;
import com.asus.robot.motionservice.control.constant.e_Neck;
import com.asus.robot.motionservice.control.constant.e_SafetyManager;
import com.asus.robot.motionservice.control.constant.e_Sensor;
import com.asus.robot.motionservice.control.constant.e_Status;
import com.asus.robot.motionservice.control.constant.e_rtn;


/**
 * Created by TingYing_Wu on 2016/12/11.
 */

public class SafetyManager {
    private final String TAG = this.getClass().getSimpleName();

//    /**
//     * check for RelMoveTo
//     * Detect OCP, OLP, bumping, drop IR status
//     *
//     * @param mSensorInfo
//     * @return
//     */
//    public int checkRelMoveToSafety(SensorInfo mSensorInfo) {
//
//        // Check the OTP, OLP or OCP protections
//        int result = checkProtection(mSensorInfo.SensorStatus[e_Status.TempFlag], mSensorInfo.SensorStatus[e_Status.CurrentFlag], mSensorInfo);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the Bumping detection
//        result = checkBumping(mSensorInfo.BumpingStatus);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the DropIR status
//        result = checkDropIR(mSensorInfo.SensorStatus[e_Status.DropIRFlag], e_SafetyManager.REL_MOVE_TO);
//        if (result < e_rtn.Initial) return result;
//
//        return result;  // Since the default value of the "result" is "e_rtn.Pass" in
//    }
//
//
//    /**
//     * check for Docking
//     * Detect OCP, OLP, bumping, drop IR, obstacle-avoidance status
//     *
//     * @param mSensorInfo
//     * @return
//     */
//    public int checkDockingHomeSafety(SensorInfo mSensorInfo) {
//
//        // Check the OTP, OLP or OCP protections
//        int result = checkProtection(mSensorInfo.SensorStatus[e_Status.TempFlag], mSensorInfo.SensorStatus[e_Status.CurrentFlag], mSensorInfo);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the Bumping detection
//        result = checkBumping(mSensorInfo.BumpingStatus);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the DropIR status
//        result = checkDropIR(mSensorInfo.SensorStatus[e_Status.DropIRFlag], e_SafetyManager.DOCKING_HOME);
//        if (result < e_rtn.Initial) return result;
//
//        return result;  // Since the default value of the "result" is "e_rtn.Pass" in
//    }
//
//
//    /**
//     * check for RemoteCtrl
//     * Detect OCP, OLP, bumping, drop IR, obstacle-avoidance status
//     *
//     * @param mSensorInfo
//     * @return
//     */
//    public int checkRemoteControlSafety(SensorInfo mSensorInfo) {
//
//        // Check the OTP, OLP or OCP protections
//        int result = checkProtection(mSensorInfo.SensorStatus[e_Status.TempFlag], mSensorInfo.SensorStatus[e_Status.CurrentFlag], mSensorInfo);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the Bumping detection
//        result = checkBumping(mSensorInfo.BumpingStatus);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the DropIR status
//        result = checkDropIR(mSensorInfo.SensorStatus[e_Status.DropIRFlag], e_SafetyManager.REMOTE_CTRL_BASE);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the obstacle-avoidance status.
//        result = checkObstacleAvoidance(mSensorInfo, e_SafetyManager.REMOTE_CTRL_BASE);
//        if (result < e_rtn.Initial) return result;
//
//        return result;  // Since the default value of the "result" is "e_rtn.Pass" in
//    }
//
//
//    /**
//     * check for FollowUser
//     * Detect OCP, OLP, bumping, drop IR, obstacle-avoidance status
//     *
//     * @param mSensorInfo
//     * @return
//     */
//    public int checkFollowUserSafety(SensorInfo mSensorInfo) {
//
//        // Check the OTP, OLP or OCP protections
//        int result = checkProtection(mSensorInfo.SensorStatus[e_Status.TempFlag], mSensorInfo.SensorStatus[e_Status.CurrentFlag], mSensorInfo);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the Bumping detection
//        result = checkBumping(mSensorInfo.BumpingStatus);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the DropIR status
//        result = checkDropIR(mSensorInfo.SensorStatus[e_Status.DropIRFlag], e_SafetyManager.FOLLOW_USER);
//        if (result < e_rtn.Initial) return result;
//
//        // Check the obstacle-avoidance status. Note this return value is only for warning the coordinator instead of stopping
//        result = checkObstacleAvoidance(mSensorInfo, e_SafetyManager.FOLLOW_USER);
//        if (result < e_rtn.Initial) return result;
//
//        return result;  // Since the default value of the "result" is "e_rtn.Pass" in
//    }
//
//
//    /**
//     * check for Base status
//     * Detect Avoidance,  AntiDrop and FailTimeout
//     *
//     * @param mSensorInfo
//     * @return >0 Pass; <0 Fail
//     */
//    public int checkBaseSafety(int status, SensorInfo mSensorInfo) {
//
//        if ((mSensorInfo.SensorStatus[e_Status.BaseStatus] & e_Base.Avoidance) > 0) {
//            status = e_rtn.Avoidance;
//        } else if ((mSensorInfo.SensorStatus[e_Status.BaseStatus] & e_Base.AntiDrop) > 0) {
//            status = e_rtn.AntiDrop;
//        } else if (((mSensorInfo.SensorStatus[e_Status.PathPlanningStatus] & e_Status.TimeOut) > 0) && ((mSensorInfo.SensorStatus[e_Status.BaseStatus] & e_Base.Busy) == 0)) {
//            Log.i(TAG, String.format("Time out BaseStatus: %d, OCP/OLP/OTP: (%d, %d), PathPlanningStatus: %d",
//                    mSensorInfo.SensorStatus[e_Status.BaseStatus], mSensorInfo.SensorStatus[e_Status.CurrentFlag],
//                    mSensorInfo.SensorStatus[e_Status.TempFlag], mSensorInfo.SensorStatus[e_Status.PathPlanningStatus]));
//            status = e_rtn.FailTimeout;
//        }
//        return status;
//    }


    /**
     * Check if any alarm, OTP, OLP or OCP at neck/base, is triggered.
     * Note that the order of the protection, OTP, OLP and OCP, is exactly proportional to its importance. The former, the most.
     * Both neck and base are considered due to the issue induced by any motor should stop the following process, even if the neck is held at a constant position.
     *
     * @param
     */
    public int checkProtection(int TempStatus, int CurrentStatus, int[] StatusData) { // TempStatus = mSensorInfo.SensorStatus[e_Status.TempFlag];
        // Delete neck yaw motor error code
        if (TempStatus > 0)                // OverTemp is the most important
            return e_rtn.OT_Neck_Yaw - (TempStatus - 1);      // e_rtn.OT_Neck_Yaw is negative
        else if (CurrentStatus > 0) {
            if (CurrentStatus > 0x0F)           // OverLoad
                return e_rtn.OL_Neck_Yaw - ((CurrentStatus >>> 4) - 1);    // The higher four bits (0xF0) are indicated as over load.
            else // ( CurrentStatus>0 )         // OverCurrent
                return e_rtn.OC_Neck_Yaw - (CurrentStatus - 1);          // The lower four bits (0x0F) are indicated as over current
        } else if ((StatusData[e_Status.BaseStatus] & e_Base.Error) > 0)        // 0x02
            return (e_rtn.OL_Neck_Yaw - (0x0C - 1));  // In case, the controller error in MCU is too large and saturated over 1 sec (Short-term solution 2017/03/21 by TingYing)
        else if ((StatusData[e_Status.NeckStatus] & (e_Neck.PitchFWError | e_Neck.PitchHWError)) > 0) {
            Log.i(TAG, String.format("checkProtection: Neck Pitch Status = %d", StatusData[e_Status.NeckStatus]));    // In case, some issues, such as I2C issue.     2017/06/28 by Golem/TingYing
            return e_rtn.OL_Neck_Pitch;
        } else // (TempStatus <= 0 && CurrentStatus <= 0 && No error bit)
            return e_rtn.Pass;
    }


    /**
     * Note that (Trapping = 1, Bumping = 2, Nothing = 3) are positive values, but the error codes are negative.
     *
     * @param
     * @return
     */
    public int checkBumping(int BumpingStatus) {

        if (BumpingStatus < e_BumpingStatus.Nothing) {     // e_Bumpingstatus.Nothing = 3
            Log.i(TAG, String.format("DataScienceDetectionStatus: %d", BumpingStatus));
            return e_rtn.Trapping - (BumpingStatus - 1);      // e_rt.Trapping < 0, so negative sign is applied here
        } else
            return e_rtn.Pass;
    }


    /**
     * Detect the drop IR sensors
     *
     * @param DropIRStatus
     * @return
     */
    public int checkDropIR(int DropIRStatus, int MotionType, float dist) {      // DropIRStatus = mSensorInfo.SensorStatus[e_Status.DropIRFlag]
        int result = e_rtn.Pass;

        if ((DropIRStatus & e_Status.DropIR_Flag_FC) > 0)
            result = e_rtn.FailDropIR_FC;
        else if ((DropIRStatus & e_Status.DropIR_Flag_FL) > 0)
            result = e_rtn.FailDropIR_FL;
        else if ((DropIRStatus & e_Status.DropIR_Flag_FR) > 0)
            result = e_rtn.FailDropIR_FR;
        else if ((DropIRStatus & (e_Status.DropIR_Flag_FL | e_Status.DropIR_Flag_FC)) == (e_Status.DropIR_Flag_FL | e_Status.DropIR_Flag_FC))
            result = e_rtn.FailDropIR_FLC;
        else if ((DropIRStatus & (e_Status.DropIR_Flag_FR | e_Status.DropIR_Flag_FC)) == (e_Status.DropIR_Flag_FR | e_Status.DropIR_Flag_FC))
            result = e_rtn.FailDropIR_FRC;
        else if ((DropIRStatus & (e_Status.DropIR_Flag_FR | e_Status.DropIR_Flag_FL)) == (e_Status.DropIR_Flag_FR | e_Status.DropIR_Flag_FL))
            result = e_rtn.FailDropIR_FRL;
        else if ((DropIRStatus & (e_Status.DropIR_Flag_FL | e_Status.DropIR_Flag_FC)) == (e_Status.DropIR_Flag_FL | e_Status.DropIR_Flag_FC))
            result = e_rtn.FailDropIR_FLC;
        else if ((DropIRStatus & (e_Status.DropIR_Flag_FR | e_Status.DropIR_Flag_FL | e_Status.DropIR_Flag_FC)) == (e_Status.DropIR_Flag_FR | e_Status.DropIR_Flag_FL | e_Status.DropIR_Flag_FC))
            result = e_rtn.FailDropIR_FRLC;

        if (result < e_rtn.Initial && dist < RobotSpec.distance_min
                && (MotionType == e_SafetyManager.REL_MOVE_TO || MotionType == e_SafetyManager.BASE_POS_CTRL))
            result = e_rtn.Pass;

        return result;
    }


    /**
     * Check if the robot is in obstacle-avoidance mode and let the coordinator do something, such as starting a counter or checking if the robot is trapped in a region.
     *
     * @param
     * @return
     */
    public int checkObstacleAvoidance(float[] SensorData, int[] StatusData, int MotionType, float dist) {
        if (MotionType == e_SafetyManager.FOLLOW_USER) {
            float[] SonarReading = {SensorData[e_Sensor.Sonar_FL], SensorData[e_Sensor.Sonar_FC], SensorData[e_Sensor.Sonar_FR]};
            float[] SonarUpperBound = TrackFollowUser.SonarUpperBound;
            for (int i = 0; i < SonarReading.length; i++) {
                if (SonarReading[i] < SonarUpperBound[i])
                    return e_rtn.WarnFollowUser_Obstacle;
            }
        } else {
            if ((StatusData[e_Status.BaseStatus] & e_Base.Avoidance) > 0) {
                if (dist < RobotSpec.distance_min
                        && (MotionType == e_SafetyManager.REL_MOVE_TO || MotionType == e_SafetyManager.BASE_POS_CTRL))
                    return e_rtn.Pass;
                else
                    return e_rtn.Avoidance;
            }
        }

//        float[] SonarReading = {mSensorInfo.SensorData[e_Sensor.Sonar_FL], mSensorInfo.SensorData[e_Sensor.Sonar_FC], mSensorInfo.SensorData[e_Sensor.Sonar_FR], mSensorInfo.SensorData[e_Sensor.Sonar_Left], mSensorInfo.SensorData[e_Sensor.Sonar_Right]};
//        switch (MotionType) {
//            case e_SafetyManager.REMOTE_CTRL_BASE:
//                if ((mSensorInfo.SensorStatus[e_Status.BaseStatus] & e_Base.Avoidance) > 0)
//                    return e_rtn.Avoidance;
//                break;
//            case e_SafetyManager.DOCKING_HOME:
//                if ((mSensorInfo.SensorStatus[e_Status.BaseStatus] & e_Base.Avoidance) > 0)
//                    return e_rtn.Avoidance;
//                break;
//            case e_SafetyManager.BASE_POS_CTRL:
//                if ((mSensorInfo.SensorStatus[e_Status.BaseStatus] & e_Base.Avoidance) > 0)
//                    return e_rtn.Avoidance;
//                break;
//            case e_SafetyManager.FOLLOW_USER:
//                float[] SonarUpperBound = TrackFollowUser.SonarUpperBound;
//                for (int i = 0; i < SonarReading.length; i++) {
//                    if (SonarReading[i] < SonarUpperBound[i])
//                        return e_rtn.WarnFollowUser_Obstacle;
//                }
//                break;
//            default:
//                break;
//        }
//
//        return e_rtn.Pass;
        return e_rtn.Pass;
    }

    public int checkObstacleAvoidanceTimeout(int[] StatusData) {
        if ((StatusData[e_Status.BaseStatus] & e_Base.Busy) == 0)
            if ((StatusData[e_Status.PathPlanningStatus] & e_Status.TimeOut) > 0)
                return e_rtn.FailTimeout;

        return e_rtn.Pass;
    }

    /**
     * Check if Anti-Drop flag is triggered
     * Note that the Anti-Drop flag is different from DropIR flag.
     * Once any DropIR flag raised, Anti-Drop flag always raises until next movement
     *
     * @param
     * @return
     */
    public int checkAntiDrop(int[] StatusData) {
        if ((StatusData[e_Status.BaseStatus] & e_Base.AntiDrop) > 0)
            return e_rtn.AntiDrop;

        return e_rtn.Pass;
    }

    public int checkSafety(float[] SensorData, int[] StatusData, int BumpingStatus, int MotionType, float dist) {
        // First, check OLP/OCP/OTP no matter which MotionType
        int result = checkProtection(StatusData[e_Status.TempFlag], StatusData[e_Status.CurrentFlag], StatusData);
        if (result > e_rtn.Initial && MotionType != e_SafetyManager.CONTRL_NECK) {
            result = checkBumping(BumpingStatus);
        }
        if (result > e_rtn.Initial && MotionType != e_SafetyManager.CONTRL_NECK && MotionType != e_SafetyManager.BASE_POS_CTRL) {
            result = checkDropIR(StatusData[e_Status.DropIRFlag], MotionType, dist);
        }
        if (result > e_rtn.Initial && MotionType != e_SafetyManager.CONTRL_NECK && MotionType != e_SafetyManager.BASE_POS_CTRL && MotionType != e_SafetyManager.FOLLOW_OBJECT) {
            result = checkObstacleAvoidance(SensorData, StatusData, MotionType, dist);
        }

        return result;
    }
}
