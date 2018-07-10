package com.asus.controlapi;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.RemoteException;
import android.support.v4.view.animation.FastOutLinearInInterpolator;
import android.util.Log;

import com.asus.android.robot.RobotControlManager;
import com.asus.controlapi.Class.RobotSpec;
import com.asus.controlapi.Class.RobotStatus;
import com.asus.controlapi.Class.cvPose3D;
import com.asus.controlapi.constant.e_AvoidMode;
import com.asus.controlapi.constant.e_Base;
import com.asus.controlapi.constant.e_BumpingStatus;
import com.asus.controlapi.constant.e_CmdID;
import com.asus.controlapi.constant.e_Encoder;
import com.asus.controlapi.constant.e_MCUPara;
import com.asus.controlapi.constant.e_MotorNo;
import com.asus.controlapi.constant.e_Neck;
import com.asus.controlapi.constant.e_RemoteControl;
import com.asus.controlapi.constant.e_SafetyManager;
import com.asus.controlapi.constant.e_Sensor;
import com.asus.controlapi.constant.e_SpecificAction;
import com.asus.controlapi.constant.e_Status;
import com.asus.controlapi.constant.e_rtn;
import com.asus.controlapi.listener.SensorListener;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;


/**
 * Created by Justin_Liang on 2018/5/8.
 */

public class MotionAPI implements SensorListener {
    /**
     * Log messages identifier
     */
    private static final String TAG = MotionAPI.class.getSimpleName();

    private static final int MCU_UNIT_M = 1000, MCU_UNIT_DEG = 10, MCU_UNIT_MSEC = 1000;

    private Context mContext;
    private RobotControlManager mRobotControlManager;

    /**
     * Record the neck and base position and velocity
     */
    private RobotStatus mRobotStatus = new RobotStatus();
    private RobotSpec mRobotSpec = new RobotSpec();
    private SpecificAction mSpecificAction = new SpecificAction();
    SafetyManager mSafetyManager = new SafetyManager();

    /**
     * About time constant
     */
    private static final int TIME_SLEEP = 100;
    private final static int TIME_RESPOND = 3000; // OLP detect time

    private float[] curNeckJointAngle = {0, 0};
    /**
     * Flags to control robot motion flow
     */
    private int NeckStopFlag = 0, CanStopFlag = 0;
    private boolean CanStopWait = false;
    public Object syncObject = new Object();

    /**
     * Record the velocity value for remote control safety check
     */
    private static float VelYaw = 0, VelPitch = 0, vx = 0, wz = 0;
    private static boolean ctrlBaseVelFrontSafety = true;
    private static boolean ctrlBaseVelRearSafety = true;
    private static boolean RemoteControlAroundSafety = true;

    /**
     * DropIR recover param
     */
    private final static float BackwardDist = 0.095f, RotateAngle = 10;

    /**
     * Specific Action
     */
    private float TempoGain = 1;
    private float SP_stoptime = 1.0f;

    /**
     * absMoveTo and createDummyCoordinate
     */
    private float DummyOdometryX = 0, DummyOdometryY = 0, DummyOdometryTheta = 0;


    /**
     * Creates a MotionAPI with the arguments
     *
     * @param context             scene of the app
     * @param robotControlManager communication interface to mcu in order to send command
     */
    public MotionAPI(Context context, RobotControlManager robotControlManager) {
        this.mContext = context;
        this.mRobotControlManager = robotControlManager;
    }

    public int StopBridge(int motorNo, float stopTime) throws RemoteException {
        return Stop(motorNo, stopTime);
    }

    /**
     * Terminate or release motor
     *
     * @param motorNo  {@link e_MotorNo}
     * @param stopTime
     * @return
     */
    private int Stop(int motorNo, float stopTime) {
        Log.i(TAG, String.format("Stop(motorNo, stopTime) = (%d, %.3f)", motorNo, stopTime));
        int result = e_rtn.Initial;
        //TODO safety clear
        clearProtection(true, true);
        switch (motorNo) {
            case e_MotorNo.ReleaseNeck:
                result = sendCommand(MotionUtil.cmdBytesToHex(e_CmdID.Vendor, new short[]{9 << 8 | 2}));    // Release neck joints : 0x25, 2, 9 (Byte)
                mRobotStatus.setNeckJointSPD(new float[]{0, 0});
                NeckStopFlag = 1; // Added by Justin
                break;
            case e_MotorNo.ReleaseBase:
                vx = wz = 0;
                result = sendCommand(MotionUtil.cmdBytesToHex(e_CmdID.Vendor, new short[]{9 << 8 | 1}));    // Release base joints : 0x25, 1, 9
                mRobotStatus.setBaseJointSPD(new float[]{0, 0});
                break;
            case e_MotorNo.All:     // For simplicity, switch the order of AllNeck and AllWheel, and take off the "break;". By doing this way, AllNeck case will be executed.
                vx = wz = 0;        // The case of e_MotorNo.AllWheel
                result = setTaskSpaceVel(0, 0, stopTime, e_AvoidMode.Normal);        // mRobotStatus.setBaseJointSPD(new float[] {0, 0});
            case e_MotorNo.AllNeck:
                result = sendCommand(MotionUtil.cmdBytesToHex(e_CmdID.NeckVelCtrl, new short[]{0, 0, (short) (stopTime * MCU_UNIT_MSEC), (short) (stopTime * MCU_UNIT_MSEC)}));
                VelYaw = VelPitch = 0;
                NeckStopFlag = 1;
                long startTimeStamp = System.currentTimeMillis();

                try {   // Update the current position for the neck joints
                    Thread.sleep((short) (stopTime * MCU_UNIT_MSEC));
                    while (((StatusData[e_Status.NeckStatus]) & (e_Neck.YawBusy | e_Neck.PitchBusy)) > 0 &&
                            (System.currentTimeMillis() - startTimeStamp) < (3000 + stopTime * MCU_UNIT_MSEC)) // In case, OCP/OLP/OTP issue makes the busy flag not cleaned, so timeout mechanism with 3000 msec is added.
                        Thread.sleep(TIME_SLEEP / 2);
                    NeckStopFlag = 0;   // Reset the flag as 0 for the following process.
                    Log.i(TAG, String.format("This stop process takes %d msec.", System.currentTimeMillis() - startTimeStamp));

                    curNeckJointAngle = new float[]{SensorData[e_Sensor.NeckYawEnc], SensorData[e_Sensor.NeckPitchEnc]};
                    mRobotStatus.setNeckJointPose(curNeckJointAngle);
                    mRobotStatus.setNeckJointSPD(new float[]{0, 0});
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
                break;
            case e_MotorNo.AllWheel:
                vx = wz = 0;
                ctrlBaseVelFrontSafety = true;
                ctrlBaseVelRearSafety = true;
                result = setTaskSpaceVel(0, 0, stopTime, e_AvoidMode.Normal);        // mRobotStatus.setBaseJointSPD(new float[] {0, 0});
                break;
            default:
                break;
        }

        return result;
    }

    public int ctrlNeckJointBridge(float pitchAngle, float pitchTime) {
        Log.i(TAG, String.format("Neck before action(%.3f)", Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc])));
        Log.i(TAG, String.format("ctrlNeckJoint(pitch, pitchTime) = (%3.3f, %3.3f)", Math.toDegrees(pitchAngle), pitchTime));
        long startTimeStamp1 = System.currentTimeMillis();
        int result = sendCommand(ctrlNeckJoint(pitchAngle, pitchTime));
        if (result >= e_rtn.Pass) {
            int executedTime = (int) (pitchTime * MCU_UNIT_MSEC);
            result = checkNeckStatus(result, executedTime);
            long startTimeStamp2 = System.currentTimeMillis();
            if (result > e_rtn.Initial) {
                curNeckJointAngle = new float[]{pitchAngle};
            } else {
                curNeckJointAngle = new float[]{SensorData[e_Sensor.NeckPitchEnc]};
            }
            Log.i(TAG, String.format("Neck after action(%.3f) and Time(%d, %d) and result: %d", Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc]), (System.currentTimeMillis() - startTimeStamp1), (System.currentTimeMillis() - startTimeStamp2), result));
        }

        return result;
    }

    /**
     * Control robot neck to assigned two absolute angles
     *
     * @param pitchAngle absolute angle in pitch direction, unit: rad
     * @param pitchTime  duration time, unit: sec
     * @return if > 0 Pass, else fail due to some unexpected condition
     */
    private String ctrlNeckJoint(float pitchAngle, float pitchTime) {
        short targetPose[] = {(short) (Math.toDegrees(pitchAngle) * MCU_UNIT_DEG), (short) (pitchTime * MCU_UNIT_MSEC)};  // Convert to 0.1 deg and msec

        return MotionUtil.cmdBytesToHex(e_CmdID.NeckJointCtrl, targetPose);
    }

    private String ctrlNeckJoint(short[] targetPose) {

        return (MotionUtil.cmdBytesToHex(e_CmdID.NeckJointCtrl, targetPose));
    }

    public int setTaskSpaceVelBridge(float Vel, float Omega, float time, int AvoidMode) {
        return setTaskSpaceVel(Vel, Omega, time, AvoidMode);
    }

    /**
     * Set Base velocity to assigned linear and angular velocity without safety check
     *
     * @param Vel       linear velocity, unit: m/s
     * @param Omega     angular velocity, unit: m/s
     * @param time      acceleration time, unit: sec
     * @param AvoidMode
     * @return
     */
    public int setTaskSpaceVel(float Vel, float Omega, float time, int AvoidMode) {
        short CmdID = e_CmdID.TaskSpaceVelCtrl;
        if (time < 0.005) time = 0.005f;   // If time = 0.0f, the robot may not stop 2017/03/21
        short[] targetPose = new short[]{(short) (Vel * MCU_UNIT_M), (short) (Math.toDegrees(Omega) * MCU_UNIT_DEG), (short) (time * MCU_UNIT_MSEC), (short) AvoidMode};
        Log.i(TAG, String.format("setTaskSpaceVel (Vel, Omega, Time) = (%.3f(m/s), %.3f(deg/s), %.3f(s)), AvoidMode = %d", Vel, (Math.toDegrees(Omega)), time, AvoidMode));
        mRobotStatus.setBaseJointSPD(new float[]{Vel, Omega});

        return sendCommand(MotionUtil.cmdBytesToHex(CmdID, targetPose));
    }

    public int ctrlBaseVelBridge(float vx, float wz, float accTime, int AvoidMode) {
        return ctrlBaseVel(vx, wz, accTime, AvoidMode);
    }

    /**
     * Drive the robot at a given translational velocity (vx) and rotational velocity (wz)
     *
     * @param vx        linear velocity, unit: m/s
     * @param wz        angular velocity, unti: rad/s
     * @param accTime   acceleration time, unit: sec
     * @param AvoidMode obstacle-avoidance type
     * @return if > 0 Pass, else fail due to some unexpected condition
     */
    private int ctrlBaseVel(float vx, float wz, float accTime, int AvoidMode) {      // { m/sec, rad/s }
        Log.i(TAG, String.format("ctrlBaseVelBridge = (%.3f, %.3f), AvoidMode = %d", vx, wz, AvoidMode));

        if (Math.abs(vx) > RobotSpec.Vmax) vx = Math.signum(vx) * RobotSpec.Vmax;
        if (Math.abs(wz) > RobotSpec.Vmax / RobotSpec.WHEELBASEBy2_m)
            wz = Math.signum(wz) * RobotSpec.Vmax / RobotSpec.WHEELBASEBy2_m;

        return checkCtrlBaseVelSafety(vx, wz, accTime, AvoidMode);
    }

    public int remoteCtrlBaseBridge(int dir, int AvoidMode) throws RemoteException {
        return remoteCtrlBase(dir, AvoidMode);
    }

    /**
     * Drive the robot at given translational velocity (vx) and rotational velocity (wz) by step function
     *
     * @param dir
     * @param AvoidMode
     * @return
     */
    public int remoteCtrlBase(int dir, int AvoidMode) {
        Log.i(TAG, String.format("remoteCtrlBase(dir, AvoidMode) = (%d, %d)", dir, AvoidMode));
        float stepVX = 0.025f, stepWZ = 0.314f;
        float maxWZ = RobotSpec.Vmax / RobotSpec.WHEELBASEBy2_m;   // maxWZ = maxVX/WHEELBASEBy2_m = 0.5/0.10735 = 4.65766185
        float accTime = 0.2f;  // add the choice of the time, if want to use default, fill 200.

        switch (dir) {
            case e_RemoteControl.Forward:       // Speed up
                if (vx < RobotSpec.Vmax)    // max. velocity = 400 mm/sec
                    vx += stepVX;
                wz = 0;
                break;
            case e_RemoteControl.Backward:     // Slow down
                if (vx > -(0.4 * RobotSpec.Vmax))    // The backward speed is limited by -0.2 m/sec because of the safety distance for Drop IR B60.
                    vx -= stepVX;
                wz = 0;
                break;
            case e_RemoteControl.TurnLeft:     // Turn left
                if (wz < maxWZ)   // max. spin speed = 360 deg/sec
                    wz += stepWZ;   //
                break;
            case e_RemoteControl.TurnRight:     // Turn right
                if (wz > -maxWZ)
                    wz -= stepWZ;
                break;
            default:    // Stop
                vx = 0;
                wz = 0;

                ctrlBaseVelFrontSafety = true;
                ctrlBaseVelRearSafety = true;
                clearProtection(true, true);    // All motors at neck and base are cleaned.

                break;
        }

        return checkCtrlBaseVelSafety(vx, wz, accTime, AvoidMode);
    }

    /**
     * Check the safety status while doing remote control
     *
     * @return >0 Pass; <0 Fail
     */
    private int checkCtrlBaseVelSafety(float vx, float wz, float accTime, int AvoidMode) {
        int result = e_rtn.Pass;
        boolean safetyStatus;

        if (vx >= 0)
            safetyStatus = ctrlBaseVelFrontSafety;
        else // vx < 0
            safetyStatus = ctrlBaseVelRearSafety;

        if (safetyStatus) {
            result = mSafetyManager.checkSafety(SensorData, StatusData, BumpingStatus, e_SafetyManager.CTRL_BASE_VEL);
            if (AvoidMode == e_AvoidMode.ByPass && result == e_rtn.Avoidance)
                result = e_rtn.Pass; // Filter Normal-avoid mode caused by Stop function called from coordinator

            if ((result <= e_rtn.OC_Neck_Pitch && result > e_rtn.OL_All) || result == e_rtn.Trapping || result == e_rtn.Bumping) {      // If OCP, OLP or OTP is triggered, the process should be terminated and stopped
                if (vx >= 0) {
                    ctrlBaseVelFrontSafety = false;
                } else {
                    ctrlBaseVelRearSafety = false;
                }
                setTaskSpaceVel(0, 0, 0.5f, AvoidMode);
            } else {
                if (result >= e_rtn.Initial) {
                    setTaskSpaceVel(vx, wz, accTime, AvoidMode);
                    if (vx > 0) ctrlBaseVelRearSafety = true;
                    else if (vx < 0) ctrlBaseVelFrontSafety = true;
                } else {    // The linear speed is strictly limited = 0 while drop IR sensors are detected or sonar sensors are detected.
                    setTaskSpaceVel(0, wz, accTime, AvoidMode);
                }
            }
        } else {
            result = e_rtn.FailCtrlBaseVel_Safety;
        }

        Log.i(TAG, String.format("checkCtrlBaseVelSafety(vx, wz, accTime, AvoidMode) = (%.3f, %.3f, %.3f, %d); (FrontObFlag, RearObFlag, result) = (%b, %b, %d)",
                vx, wz, accTime, AvoidMode, ctrlBaseVelFrontSafety, ctrlBaseVelRearSafety, result) + MotionUtil.generateSensorInfoString(SensorData, StatusData));

        return result;
    }

    /**
     * Remote-control the velocity of the neck in yaw and pitch. Execute this function more than one time will increase the speed.
     * The vx is linear_velocity in (m/s), wz is angular_velocity (rad/s)
     * max. velocity is limited by 0.40 m/sec, and the max. rotational speed is limited by 3.14 rad/sec
     *
     * @param pitchVel Velocity in pitch
     * @return true/false
     */
    public int ctrlNeckVelBridge(float pitchVel) throws RemoteException {
        float AccTime = 0.5f;     // Add the argument of acceleration interval, if want to use default, fill 0.2 sec.

        int result = sendCommand(ctrlNeckVel(pitchVel, AccTime));
        if (result >= e_rtn.Pass) {
            mSafetyManager.checkSafety(SensorData, StatusData, BumpingStatus, e_SafetyManager.CONTRL_NECK);

            if (!(result == e_rtn.OC_Neck_Pitch || result == e_rtn.OL_Neck_Pitch)) {
                result = e_rtn.Pass; //Just return status about neck motors
            }
            Log.i(TAG, String.format("ctrlNeckVelBridge:  result = %d", result));
        }
        return result;
    }

    private String ctrlNeckVel(float mPitchVel, float mPitchTime) {

        // Stop if the angle in yaw or pitch is out of the mechanical limitation. Note that due to control accuracy, 0.5 degree is added
        if ((SensorData[e_Sensor.NeckPitchEnc] >= (RobotSpec.maxPitchAngle - Math.toRadians(0.5f)) && mPitchVel > 0) || (SensorData[e_Sensor.NeckPitchEnc] <= (RobotSpec.minPitchAngle + Math.toRadians(0.5f)) && mPitchVel < 0)) {
            VelPitch = 0;
            Log.i(TAG, String.format("ctrlNeckVel unreasonable: mPitchVel(%.3f), VelPitch(%.3f), NeckPitchEnc(%.3f), maxPitchAngle(%.3f)", mPitchVel, VelPitch, SensorData[e_Sensor.NeckPitchEnc], RobotSpec.maxPitchAngle));
        } else
            VelPitch = MotionUtil.Bound(mPitchVel, -RobotSpec.maxPitchVel, RobotSpec.maxPitchVel);


        Log.i(TAG, String.format("ctrlNeckVel: mPitchVel = %.3f, VelPitch = %.3f, Enc = %.3f, Time = %.3f", mPitchVel, VelPitch, SensorData[e_Sensor.NeckPitchEnc], mPitchTime));

        // CMD_Yaw_Velocity, CMD_Pitch_Velocity, CMD_Yaw_Time and CMD_Pitch_Time (0.1 deg/sec , msec)
        short[] CmdData = {(short) (Math.toDegrees(VelPitch) * MCU_UNIT_DEG), (short) (mPitchTime * MCU_UNIT_MSEC)};
        Log.i(TAG, String.format("ctrlNeckVel (VelPitch, PitchTime) = %d, %d (0.1deg/sec, msec)", CmdData[0], CmdData[1]));

        return MotionUtil.cmdBytesToHex(e_CmdID.NeckVelCtrl, CmdData);
    }

    /**
     * Drive the base with a relative distance/angle (x, y, theta) in cartesian coordinate
     *
     * @param relX     relative distance (m) in x-axis direction
     * @param relY     relative distance (m) in y-axis direction
     * @param relTheta relative rotational angle (radian) in z-axis direction
     * @return >0 Pass; <0 Fail
     */
    public int relMoveToBridge(float relX, float relY, float relTheta, int AvoidMode) throws RemoteException {
        Log.i(TAG, String.format("relMoveToBridge Odometry before action(%.3f, %.3f, %.3f)", SensorData[e_Sensor.Odometry_X], SensorData[e_Sensor.Odometry_Y], Math.toDegrees(SensorData[e_Sensor.Odometry_Theta])));
        int result = e_rtn.Initial;
        short Volume = 1, Index = 0;
        // clear over current, temperature, and load flag
        clearProtection(false, true);
        float[] targetPose = {relX, relY, relTheta};

        if (sendCommand(MoveToSize(Volume)) > e_rtn.Initial) {
            if (sendCommand(relMoveTo(Volume, Index, targetPose, (short) AvoidMode)) > e_rtn.Initial) {

                result = checkLocomotionStatus();
                if (result < e_rtn.Initial) { // OCP, OTP / Anti-drop / Bumping
                    Stop(e_MotorNo.All, 0.5f);
                }
            } else {
                result = e_rtn.FailSendCmdData;
            }
        } else {
            result = e_rtn.FailSendCmdData;
            Log.i(TAG, String.format("relMoveToBridge: Fail send command size"));
        }
        Log.i(TAG, String.format("relMoveToBridge Odometry after action(%.3f, %.3f, %.3f) and result: %d", SensorData[e_Sensor.Odometry_X], SensorData[e_Sensor.Odometry_Y], Math.toDegrees(SensorData[e_Sensor.Odometry_Theta]), result));

        return result;
    }

    /**
     * Move a relative distance in cartesian coordinate
     *
     * @param target (iRelX, iRelY, iRelTheta) relative distance (m) in x-axis direction, relative distance (m) in y-axis direction, relative rotational angle (radian) in z-axis direction
     * @return e_rtn (1: Pass)
     */
    private String relMoveTo(short Volume, short Index, float[] target, short AvoidMode) {
        short targetPose[] = {Index, (short) (target[0] * MCU_UNIT_M), (short) (target[1] * MCU_UNIT_M), (short) (Math.toDegrees(target[2]) * MCU_UNIT_DEG), AvoidMode};
        Log.i(TAG, String.format("Send to MCU relMoveTo(Volume, Index, iRelX, iRelY, iRelTheta, Mode) = (%d, %d, %d, %d, %d, %d)", Volume, targetPose[0], targetPose[1], targetPose[2], targetPose[3], targetPose[4]));

        return MotionUtil.cmdBytesToHex(e_CmdID.BaseTaskData, targetPose);
    }

    /**
     * Tell MCU how many data will be sent
     *
     * @param mVolume
     * @return
     */
    private String MoveToSize(short mVolume) {
        short[] CmdData = {mVolume};

        return (MotionUtil.cmdBytesToHex(e_CmdID.BaseTaskSize, CmdData));
    }

    public int basePosCtrlBridge(float X, float Y, float Theta, float Time, int AvoidMode) throws RemoteException {
        Log.i(TAG, String.format("basePosCtrlBridge(%.3f, %.3f, %.3f, %.3f, %d) Odometry before action(%.3f, %.3f, %.3f)", X, Y, Theta, Time, AvoidMode, SensorData[e_Sensor.Odometry_X], SensorData[e_Sensor.Odometry_Y], Math.toDegrees(SensorData[e_Sensor.Odometry_Theta])));
        int result = e_rtn.Initial;
        // clear over current, temperature, and load flag
        clearProtection(false, true);

        short[] targetPose = new short[]{(short) (X * MCU_UNIT_M), (short) (Y * MCU_UNIT_M), (short) (Math.toDegrees(Theta) * MCU_UNIT_DEG), (short) (Time * MCU_UNIT_MSEC), (short) AvoidMode};

        if (sendCommand(ctrlBasePosition(targetPose)) > e_rtn.Initial) {
            result = checkBasePosCtrlStatus();

            if (result >= e_rtn.Initial) {
                if (StatusData[e_Status.ExceedVelBound] > 0)
                    result = e_rtn.ExceedVelBound;
            }
        } else {
            result = e_rtn.FailSendCmdData;
        }
        Log.i(TAG, String.format("basePosCtrlBridge Odometry after action(%.3f, %.3f, %.3f) and result: %d", SensorData[e_Sensor.Odometry_X], SensorData[e_Sensor.Odometry_Y], Math.toDegrees(SensorData[e_Sensor.Odometry_Theta]), result));

        return result;
    }

    private String ctrlBasePosition(short[] targetPose) {
        Log.i(TAG, String.format("Send to MCU ctrlBasePosition(X, Y, Theta, Time, Mode) = (%d, %d, %d, %d, %d)", targetPose[0], targetPose[1], targetPose[2], targetPose[3], targetPose[4]));

        return MotionUtil.cmdBytesToHex(e_CmdID.BasePosCtrl, targetPose);
    }

    public int controlSpecificActionBridge(int ItemNo, boolean chargingStatus) throws RemoteException {
        Log.i(TAG, String.format("controlSpecificActionBridge(%d, %b)", ItemNo, chargingStatus));

        CanStopFlag = 0;
        // #23 is a special case, in which its tempo is not fixed but slightly adjusted based on the current pitch angle (>30 deg).
        if (ItemNo == 23 && Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc]) > 30)
            adjustTempo(1.5f);

        return controlSpecificAction(ItemNo, chargingStatus);
    }

    /**
     * Perform the specific action for head and base
     *
     * @param ItemNo
     * @return >0 Pass; <0 Fail
     */
    private int controlSpecificAction(int ItemNo, boolean chargingStatus) throws RemoteException {
        int index_N = 1, index_B = 1, unit_N = 7, unit_B = 7, loopNo_N = -1, loopNo_B = -1;
        int flag_N = 1, flag_B = 1, stop_N = 0, stop_B = 0;
        short duration_N = 0, duration_B = 0, delay_N = 0, delay_B = 0;
        short[] targetPose_N, targetPose_B;
        float[] CmdData;
        float Config_Yaw, Config_Pitch, Config_Theta;
        long timeStamp0 = 0, timeStamp1 = 0;
        boolean Acce_Yaw = false, Acce_Pitch = false, Acce_Base = false;
        boolean Log_EVB = true;
        int result = e_rtn.Initial;
        mSpecificAction.setContext(mContext);
        // Added by Justin for robot navigation bar(work around)
        curNeckJointAngle = new float[]{SensorData[e_Sensor.NeckYawEnc], SensorData[e_Sensor.NeckPitchEnc]};
        int[] ActionArray_N = mSpecificAction.loadSpecificFile(ItemNo, "Neck");
        int[] ActionArray_B = mSpecificAction.loadSpecificFile(ItemNo, "Base");
        if (ActionArray_N.length == 0 && ActionArray_B.length == 0) {
            Log.i(TAG, String.format("Item #%d is out of definition.", ItemNo));
            return e_rtn.SpecificAction_OutOfDefinition;
        } else {
            Log.i(TAG, String.format("Robot Configuration(Yaw, Pitch, OdometryTheta): (%.3f, %.3f, %.3f)", Math.toDegrees(SensorData[e_Sensor.NeckYawEnc]), Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc]), Math.toDegrees(SensorData[e_Sensor.Odometry_Theta])));
            Config_Yaw = (float) Math.toDegrees(SensorData[e_Sensor.NeckYawEnc]);
            Config_Pitch = (float) Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc]);
            Config_Theta = (float) Math.toDegrees(SensorData[e_Sensor.Odometry_Theta]);
            Log.i(TAG, String.format("<-------------  Start the Specific Action : %d -------------->", ItemNo));
            Log.i(TAG, String.format("SpecificAction = %d, %d", ActionArray_N.length, ActionArray_B.length));
            ;
            if (ActionArray_N.length != 0) loopNo_N = ActionArray_N[index_N - 1];
            if (ActionArray_B.length != 0) loopNo_B = ActionArray_B[index_B - 1];

            while (CanStopFlag == 0) {
                // Neck
                if (flag_N == 1 && ActionArray_N.length > 0) {
                    Log.i(TAG, String.format("Neck Yaw: %.3f, Neck Pitch: %.3f", Math.toDegrees(SensorData[e_Sensor.NeckYawEnc]), Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc])));
                    flag_N = 0;
                    duration_N = (short) (TempoGain * ActionArray_N[index_N + e_SpecificAction.Duration_Neck]);
                    if (ActionArray_N[index_N + e_SpecificAction.InAbs] == -1) {
                        targetPose_N = new short[]{(short) (Math.toDegrees(curNeckJointAngle[e_Encoder.Yaw]) * 10), (short) (Math.toDegrees(curNeckJointAngle[e_Encoder.Pitch]) * 10), duration_N, duration_N};
                        Log.i(TAG, String.format("Dummy Neck action !"));
                    } else if (ActionArray_N[index_N + e_SpecificAction.InAbs] == 1) {
                        targetPose_N = new short[]{(short) (ActionArray_N[index_N + e_SpecificAction.Yaw] * 10), (short) (ActionArray_N[index_N + e_SpecificAction.Pitch] * 10), duration_N, duration_N};

                    } else {
                        targetPose_N = new short[]{(short) ((Math.toDegrees(curNeckJointAngle[e_Encoder.Yaw]) + ActionArray_N[index_N + e_SpecificAction.Yaw]) * 10), (short) ((Math.toDegrees(curNeckJointAngle[e_Encoder.Pitch]) + ActionArray_N[index_N + e_SpecificAction.Pitch]) * 10), duration_N, duration_N};
                    }
                    if (ActionArray_N[index_N + e_SpecificAction.Acceleration_Yaw] != -1) {
                        CmdData = new float[]{(float) Math.toRadians(ActionArray_N[index_N + e_SpecificAction.Acceleration_Yaw]), (float) Math.toRadians(ActionArray_N[index_N + e_SpecificAction.Acceleration_Yaw])};
                        result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, (short) e_MotorNo.NeckYaw, e_MCUPara.Acceleration, CmdData));
                        Acce_Yaw = true;
                        Log.i(TAG, String.format("setMCUPara Neck Yaw Acceleration: %3.3f", CmdData[0]));
                    } else if (Acce_Yaw) {
                        CmdData = new float[]{(float) Math.toRadians(250), (float) Math.toRadians(250)};
                        result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, (short) e_MotorNo.NeckYaw, e_MCUPara.Acceleration, CmdData));
                        Acce_Yaw = false;
                        Log.i(TAG, String.format("setMCUPara Neck Yaw Acceleration: %3.3f", CmdData[0]));
                    }
                    if (ActionArray_N[index_N + e_SpecificAction.Acceleration_Pitch] != -1) {
                        CmdData = new float[]{(float) Math.toRadians(ActionArray_N[index_N + e_SpecificAction.Acceleration_Pitch]), (float) Math.toRadians(ActionArray_N[index_N + e_SpecificAction.Acceleration_Pitch])};
                        result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, (short) e_MotorNo.NeckPitch, e_MCUPara.Acceleration, CmdData));
                        Acce_Pitch = true;
                        Log.i(TAG, String.format("setMCUPara Neck Pitch Acceleration: %3.3f", CmdData[0]));
                    } else if (Acce_Pitch) {
                        CmdData = new float[]{(float) Math.toRadians(280), (float) Math.toRadians(280)};
                        result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, (short) e_MotorNo.NeckPitch, e_MCUPara.Acceleration, CmdData));
                        Acce_Pitch = false;
                        Log.i(TAG, String.format("setMCUPara Neck Pitch Acceleration: %3.3f", CmdData[0]));
                    }
                    Log.i(TAG, String.format("Neck(%d, %d) in %d (ms) and delay time: %d(ms), index_N: %d, tempo: %.3f", targetPose_N[0] / 10, targetPose_N[1] / 10, targetPose_N[2], delay_N, index_N, TempoGain));
                    result = sendCommand(ctrlNeckJoint(targetPose_N));
                    curNeckJointAngle[e_Encoder.Yaw] = (float) Math.toRadians(targetPose_N[0] / 10);
                    curNeckJointAngle[e_Encoder.Pitch] = (float) Math.toRadians(targetPose_N[1] / 10);
                    index_N = index_N + unit_N;
                    delay_N = (short) (TempoGain * ActionArray_N[index_N + e_SpecificAction.Delay_Neck - unit_N]);
                    timeStamp0 = System.currentTimeMillis();
                }
                if (System.currentTimeMillis() - timeStamp0 > delay_N) {
                    if (index_N > ActionArray_N.length - 1) stop_N = 1;
                    else flag_N = 1;
                }

                // Base
                if (flag_B == 1 && ActionArray_B.length > 0) {
                    Log.i(TAG, String.format("Base X: %.3f, Base Y: %.3f, Base Theta: %.3f", SensorData[e_Sensor.Odometry_X], SensorData[e_Sensor.Odometry_Y], Math.toDegrees(SensorData[e_Sensor.Odometry_Theta])));
                    flag_B = 0;
                    duration_B = (short) (TempoGain * ActionArray_B[index_B + e_SpecificAction.Duration_Base]);
                    if (ActionArray_B[index_B + e_SpecificAction.InAbs] == -1) {
                        targetPose_B = new short[]{0, 0, 0, duration_B, e_AvoidMode.ByPass};
                        Log.i(TAG, "Dummy Base action !");
                    } else {
                        targetPose_B = new short[]{(short) ActionArray_B[index_B + e_SpecificAction.X_Base], (short) ActionArray_B[index_B + e_SpecificAction.Y_Base], (short) (ActionArray_B[index_B + e_SpecificAction.Theta_Base] * 10), duration_B, e_AvoidMode.ByPass};
                    }
                    if (ActionArray_B[index_B + e_SpecificAction.Acceleration_Base] != -1) {
                        CmdData = new float[]{ActionArray_B[index_B + e_SpecificAction.Acceleration_Base] / 1000, ActionArray_B[index_B + e_SpecificAction.Acceleration_Base] / 1000};
                        result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, e_MotorNo.Wheel_L, e_MCUPara.Acceleration, CmdData));
                        result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, e_MotorNo.Wheel_R, e_MCUPara.Acceleration, CmdData));
                        Acce_Base = true;
                        Log.i(TAG, String.format("setMCUPara Base Acceleration: %3.3f", CmdData[0]));
                    } else if (Acce_Base) {
                        CmdData = new float[]{0.5f, 0.5f};
                        result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, e_MotorNo.Wheel_L, e_MCUPara.Acceleration, CmdData));
                        result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, e_MotorNo.Wheel_R, e_MCUPara.Acceleration, CmdData));
                        Acce_Base = false;
                        Log.i(TAG, String.format("setMCUPara Base Acceleration: %3.3f", CmdData[0]));
                    }
                    Log.i(TAG, String.format("Base(%d, %d, %d) in %d (ms) and delay time: %d(ms), index_B: %d, tempo: %.3f", targetPose_B[0], targetPose_B[1], targetPose_B[2] / 10, targetPose_B[3], delay_B, index_B, TempoGain));
                    if (!chargingStatus)
                        result = sendCommand(ctrlBasePosition(targetPose_B));
                    index_B = index_B + unit_B;
                    delay_B = (short) (TempoGain * ActionArray_B[index_B + e_SpecificAction.Delay_Base - unit_B]);
                    timeStamp1 = System.currentTimeMillis();
                }
                if (System.currentTimeMillis() - timeStamp1 > delay_B) {
                    if (StatusData[e_Status.ExceedVelBound] > 0 && Log_EVB) {
                        Log.i(TAG, String.format("Specific Action is over Spec. !"));
                    }
                    if (index_B > ActionArray_B.length - 1) {
                        stop_B = 1;
                        Log_EVB = false;
                    } else flag_B = 1;
                }
                if (loopNo_N != -1 && stop_N == 1) {
                    index_N = loopNo_N * 7 + 1;
                    stop_N = 0;
                }
                if (loopNo_B != -1 && stop_B == 1) {
                    index_B = loopNo_B * 7 + 1;
                    Log_EVB = true;
                    stop_B = 0;
                }
                if (stop_N == 1 && stop_B == 1) {
                    break;
                }
            }
            if (CanStopFlag == 1) {
                // stop current action
                Log.i(TAG, "Stop Specific Action!");
                setTaskSpaceVel(0, 0, SP_stoptime, e_AvoidMode.Normal);
                timeStamp0 = System.currentTimeMillis();
                while (System.currentTimeMillis() - timeStamp0 < SP_stoptime * 1000) {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }
                // Neck reset to original configuration
                duration_N = 2000;
                targetPose_N = new short[]{(short) (Config_Yaw * 10), (short) (Config_Pitch * 10), duration_N, duration_N};
                result = sendCommand(ctrlNeckJoint(targetPose_N));
                // Base reset to original configuration
                duration_B = 4000;
                targetPose_B = new short[]{0, 0, (short) (((Config_Theta - Math.toDegrees(SensorData[e_Sensor.Odometry_Theta])) % 360) * 10), duration_B, e_AvoidMode.ByPass};
                Log.i(TAG, String.format("Config_Theta_i: %.3f, Config_Theta_f: %.3f, back to %d", Config_Theta, Math.toDegrees(SensorData[e_Sensor.Odometry_Theta]), targetPose_B[2]));
                result = sendCommand(ctrlBasePosition(targetPose_B));
                timeStamp0 = System.currentTimeMillis();
                while (System.currentTimeMillis() - timeStamp0 < duration_B) {
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        e.printStackTrace();
                    }
                }
            }
            // reset acceleration to default
            Log.i(TAG, String.format("Reset default acceleration of neck"));
            CmdData = new float[]{(float) Math.toRadians(250), (float) Math.toRadians(250)};
            result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, (short) e_MotorNo.NeckYaw, e_MCUPara.Acceleration, CmdData));
            CmdData = new float[]{(float) Math.toRadians(280), (float) Math.toRadians(280)};
            result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, (short) e_MotorNo.NeckPitch, e_MCUPara.Acceleration, CmdData));
            Log.i(TAG, String.format("Reset default acceleration of Base"));
            CmdData = new float[]{0.5f, 0.5f};
            result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, e_MotorNo.Wheel_L, e_MCUPara.Acceleration, CmdData));
            result = sendCommand(setMCUPara(e_CmdID.ControllerLimit, e_MotorNo.Wheel_R, e_MCUPara.Acceleration, CmdData));
            TempoGain = 1;
            Log.i(TAG, String.format("<<<<<<<<<<<<<<  Finish the Specific Action : %d >>>>>>>>>>>>>", ItemNo));

            return result;
        }

    }

    public int controlSpecificActionStopBridge(boolean CanStop) throws RemoteException {
        Log.i(TAG, String.format("controlSpecificActionStopBridge(%b)", CanStop));

        return controlSpecificActionStop(CanStop);
    }

    /**
     * Stop specific action
     *
     * @param CanStop
     * @return
     * @throws RemoteException
     */
    private int controlSpecificActionStop(boolean CanStop) throws RemoteException {

        if (CanStop) CanStopFlag = 1;

        if (CanStopWait == true) {
            try {
                synchronized (syncObject) {
                    syncObject.wait();
                }
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }

        return 0;
    }

    public int adjustTempoBridge(float tempo) {
        return adjustTempo(tempo);
    }

    /**
     * Make specific action movement faster or slower
     *
     * @param tempo
     * @return
     */
    private int adjustTempo(float tempo) {
        if (tempo < 0) {
            Log.i(TAG, "Negative tempo setting fail...");
            return e_rtn.TempoBound;
        }
        TempoGain = tempo;
        Log.i(TAG, String.format("Tempo now is %.3f", TempoGain));

        return e_rtn.Pass;
    }


    TrackFollowUser mTrackFollowUser = new TrackFollowUser();
    /**
     * Track the user by rotating head/base without locomotion. The location of the user is calculated by vision system
     *
     * @param cvYawAngle   the angle of the user in yaw direction in the image (radian)
     * @param cvPitchAngle the angle of the user in pitch direction in the image (radian)
     * @return >0 Pass; <0 Fail
     */
    public int trackUserBridge(float cvYawAngle, float cvPitchAngle, boolean ACFlag) throws RemoteException {

        Log.i(TAG, String.format("trackUser(cvYawAngle, cvPitchAngle, ACFlag) = (%.3f, %.3f, %b)", cvYawAngle, cvPitchAngle, ACFlag));
        // clear over current, temperature, and load flag
        clearProtection(true, true);

        String cmdTrackUser = mTrackFollowUser.trackUser(cvYawAngle, cvPitchAngle, ACFlag, SensorData);
        if ((cmdTrackUser) == null) {
            return e_rtn.Pass;
        } else {
            return sendCommand(cmdTrackUser);
        }
    }

    private boolean followUserSafetyFlag = true;  // In case, this flag and safety-checking process should be done in TrackFollowUser.java

    public int initFollowUserBridge() {

        Stop(e_MotorNo.All, 0.1f);
        mTrackFollowUser.initFollowUser(SensorData);

        BumpingStatus = e_BumpingStatus.Nothing;
        followUserSafetyFlag = true;
        setAvoidanceMode(e_AvoidMode.ByPass);
        clearProtection(true, true);    // Clear protection OCP, OLP and OTP flags of motors at both neck and base.
        return e_rtn.Pass;
    }

    cvPose3D cvRawPose3D = new cvPose3D(0, 0, 0);

    /**
     * Follow a user by inputting the speed commands for joints at yaw, pitch and both wheels,
     * in which the obstacle-avoidance algorithm based on APF is only relied on five ultrasonic sensors.
     *
     * @param cvRadius     the location of the user in Radius direction in image coordinate (m)
     * @param cvYawAngle   the location of the user in Yaw direction in image coordinate (radian)
     * @param cvPitchAngle the location of the user in Pitch direction in image coordinate (radian)
     * @return >0 Pass; <0 Fail/Warning
     */

    public int followUserBridge(float cvYawAngle, float cvPitchAngle, float cvRadius, boolean PersonDetectFlag, boolean ACFlag) throws RemoteException {

        cvRawPose3D.setcvPose3D(cvYawAngle, cvPitchAngle, cvRadius);
        return followUser(cvRawPose3D, PersonDetectFlag, ACFlag);
    }

    private int followUser(cvPose3D cvRawPose3D, boolean PersonDetectFlag, boolean ACFlag) {
        int result;

        // Calculate joint speed at the neck and task-space speed at the base

        // Only execute while the SafetyFlag is true. If not, the coordinator should do something and execute initFollowUserBridge() first!
        if (followUserSafetyFlag) {
            result = mSafetyManager.checkSafety(SensorData, StatusData, BumpingStatus, e_SafetyManager.FOLLOW_USER);
            if ((result <= e_rtn.OC_Neck_Yaw && result >= e_rtn.OL_All) || result == e_rtn.Trapping || result == e_rtn.Bumping) {      // If OCP, OLP, OTP or bumping is triggered, the process should be terminated and stopped
                followUserSafetyFlag = false;
                setTaskSpaceVel(0, 0, 0.1f, e_AvoidMode.Normal);
            } else {    // In following case, the robot can move or/and rotate
                String cmdFollowUser;
                if (result >= e_rtn.Initial) {
                    cmdFollowUser = mTrackFollowUser.followUser(cvRawPose3D, PersonDetectFlag, 0x03, ACFlag, SensorData, StatusData);  // 0x03: both linear and rotational speed allowed

                    if (cmdFollowUser != null && cmdFollowUser.substring(12).equals("00000000"))
                        result = e_rtn.Pass;    // While the robot is close to the user, but stop in front of the user.
                } else {    // The linear speed is strictly limited = 0 while drop IR sensors are detected or sonar sensors are detected.
                    cmdFollowUser = mTrackFollowUser.followUser(cvRawPose3D, PersonDetectFlag, 0x02, ACFlag, SensorData, StatusData);  // 0x02: only rotational speed allowed
                }

                // Only send the command which is different from previous one.  If the command is the same with the previous one (==null), then just skip it
                if (cmdFollowUser != null) {
                    if (sendCommand(cmdFollowUser) < e_rtn.Initial) {
                        result = e_rtn.FailSendCmdData;
                    }
                }
            }
        } else {
            result = e_rtn.FailFollowUser_Safety;
        }

        Log.i(TAG, String.format("followUser(%.3f, %.3f, %.3f, %b, %b), result = %d", cvRawPose3D.yaw, cvRawPose3D.pitch, cvRawPose3D.rho, PersonDetectFlag, ACFlag, result));
        return result;
    }



    private boolean flag_FollowObject = true;

    FollowObject mFollowObject = new FollowObject();
    /**
     * Follow an object by inputting the speed commands for joints at yaw, pitch and both wheels,
     * in which the obstacle-avoidance algorithm based on APF is only relied on five ultrasonic sensors.
     *
     * @return >0 Pass; <0 Fail/Warning
     */

    public int initFollowObjectBridge() {
        float Vmax = 0.3f, Amax = 0.2f;
        Stop(e_MotorNo.All, 0.1f);
        mFollowObject.initFollowObject(Vmax, Amax, SensorData);

        BumpingStatus = e_BumpingStatus.Nothing;
        setAvoidanceMode(e_AvoidMode.ByPass);
        clearProtection(true, true);    // Clear protection OCP, OLP and OTP flags of motors at both neck and base.
        return e_rtn.Pass;
    }

    public int followObjectBridge() throws RemoteException {
        return followObject();
    }

    private int followObject() {
        int result = e_rtn.Pass;
        flag_FollowObject = true;
        try {
            while (flag_FollowObject) {
                result = mSafetyManager.checkSafety(SensorData, StatusData, BumpingStatus, e_SafetyManager.FOLLOW_OBJECT);
                if (result < e_rtn.Initial) {      // If OCP, OLP, OTP, bumping and drop are triggered, the process should be terminated and stopped
                    break;
                } else {    // In following case, the robot can move or/and rotate
                    String cmdFollowUser;
                    cmdFollowUser = mFollowObject.followObject(SensorData);  // 0x03: both linear and rotational speed allowed

                    if (cmdFollowUser != null && cmdFollowUser.substring(12).equals("00000000"))
                        result = e_rtn.Pass;    // While the robot is close to the user, but stop in front of the user.

                    // Only send the command which is different from previous one.  If the command is the same with the previous one (==null), then just skip it
                    if (cmdFollowUser != null) {
                        if (sendCommand(cmdFollowUser) < e_rtn.Initial)
                            result = e_rtn.FailSendCmdData;
                    }
                    Log.i(TAG, String.format("followObject, result = %d: ", result) + cmdFollowUser);
                    Thread.sleep(60);
                }
            }
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        setTaskSpaceVel(0, 0, 1.0f, e_AvoidMode.Normal);
        return result;
    }

    public int stopFollowObjectBridge() throws RemoteException {
        flag_FollowObject = false;
        setAvoidanceMode(e_AvoidMode.Normal);
        Log.i(TAG, "stopFollowObjectBridge()");
        return e_rtn.Pass;
    }



    /**
     * LineFollowing Flag & Parameter
     */
    private boolean lineFollowing_flag = true;
    private ParamLineTracking sParamLineTracking = new ParamLineTracking();

    /**
     * calLineFollower
     *
     * @param color
     * @param refIntensity
     * @param avoidanceMode
     * @return
     */

    public float calLineFollowerBridge(int color, float refIntensity, int avoidanceMode) {
        return calibrationLineFollower(color, refIntensity, avoidanceMode);
    }

    private float calibrationLineFollower(int color, float refIntensity, int avoidanceMode) {
        byte[] iCmdWhiteData0 =  {0x14, 0x00, (byte) 0xD4, 0x03};//980
        byte[] iCmdWhiteData1 =  {0x14, 0x01, (byte) 0xD4, 0x03};
        byte[] iCmdWhiteData2 =  {0x14, 0x02, (byte) 0xD4, 0x03};
        byte[] iCmdBlackData0 =  {0x16, 0x00, 0x22, 0x00};//34
        byte[] iCmdBlackData1 =  {0x16, 0x01, 0x22, 0x00};
        byte[] iCmdBlackData2 =  {0x16, 0x02, 0x22, 0x00};
        try {
            switch (color){
                case 0:
                    sendRawDataBridge(0x40, iCmdWhiteData0);
                    Thread.sleep(20);
                    sendRawDataBridge(0x40, iCmdWhiteData1);
                    Thread.sleep(20);
                    sendRawDataBridge(0x40, iCmdWhiteData2);
                    Thread.sleep(20);

                    Log.i(TAG+" calLineFollowing", "WhiteData");
                    break;
                case 1:
                    sendRawDataBridge(0x40, iCmdBlackData0);
                    Thread.sleep(20);
                    sendRawDataBridge(0x40, iCmdBlackData1);
                    Thread.sleep(20);
                    sendRawDataBridge(0x40, iCmdBlackData2);
                    Thread.sleep(20);
                    Log.i(TAG+" calLineFollowing", "BlackData");
                    break;
            }
        } catch (RemoteException | InterruptedException e) {
                e.printStackTrace();
        }
        return 1;
//        switch (color){
//            case 0 :
//                //calibration black tape
//                sParamLineTracking.param_boundary[sParamLineTracking.e_bl] = SensorData[e_Sensor.DropIR_Rate_L70];
//                sParamLineTracking.param_boundary[sParamLineTracking.e_br] = SensorData[e_Sensor.DropIR_Rate_R70];
//                break;
//            case 1 :
//                //calibration white floor
//                sParamLineTracking.param_boundary[sParamLineTracking.e_gl] = SensorData[e_Sensor.DropIR_Rate_L70];
//                sParamLineTracking.param_boundary[sParamLineTracking.e_gr] = SensorData[e_Sensor.DropIR_Rate_R70];
//                break;
//        }
//        return (SensorData[e_Sensor.DropIR_Rate_L70] + SensorData[e_Sensor.DropIR_Rate_R70] / 2);
    }


    /**
     * initLineFollower
     *
     * @param color
     * @param refIntensity
     * @param avoidanceMode
     * @return
     */

    public float initLineFollowerBridge(int color, float refIntensity, int avoidanceMode) {
        return initLineFollower(color, refIntensity, avoidanceMode);
    }

    private float initLineFollower(int color, float refIntensity, int avoidanceMode) {
        setTaskSpaceVel(0.0f, 0.25f, 0.005f, avoidanceMode);
        long init_time = System.currentTimeMillis();
        float time_out = 0.0f, error_sum = 0.0f, error_avg = 0.0f, error_std = 0.0f;
        ArrayList<Float> array_error_p = new ArrayList<Float>();
        array_error_p.clear();
        ProximitySensor p_sensor = new ProximitySensor();
        while ((array_error_p.size() < 120) && ( time_out < 8000.0f )){
            p_sensor = getUpdatePValue(p_sensor);
            if(p_sensor.changed){
                ProximitySensor p_sensor_nor = normalizePValue(p_sensor);
                array_error_p.add(p_sensor_nor.pr - p_sensor_nor.pl);
                // Log.i(TAG+"initLineFollower", String.format("initLineFollower array_error_p size = %d",array_error_p.size()));
            }
            time_out = System.currentTimeMillis()-init_time;
        }
        setTaskSpaceVel(0.0f, 0.0f, 0.005f, avoidanceMode);
        for(int i = 0; i < array_error_p.size(); i++) error_sum += array_error_p.get(i);
        error_avg = error_sum / array_error_p.size();
        for(int i = 0; i < array_error_p.size(); i++) error_std = error_std + (float) Math.pow( (array_error_p.get(i) - error_avg), 2);
        error_std = (float) Math.pow( (error_std / array_error_p.size()), 0.5);
        Log.i(TAG, "initLineFollower" + String.format("initLineFollower error_avg, error_std = %.3f, %.3f", error_avg, error_std));
        sParamLineTracking.w_std = error_std;
        return error_std;
    }
    /**
     * Given the black line, control robot to follow the line
     *
     * @param refDistance
     * @param refIntensity
     * @param avoidanceMode
     * @return
     */
    LineFollower mLineFollower = new LineFollower();

    public int startLineFollowerBridge(float refDistance, float refIntensity, int avoidanceMode) {
        return startLineFollower(refDistance, refIntensity, avoidanceMode);
    }

    private int startLineFollower(float refDistance, float refIntensity, int avoidanceMode) {
        Log.i(TAG, String.format("StartLineFollower"));
        int result = e_rtn.Pass;
        lineFollowing_flag = true;
        final String LineFollowing = "LineFollowing", Right = "Right", Left = "Left", Stop = "Stop", UTurn = "UTurn";
        boolean on_line_flag = true;
        float color_r_gain = 1.399f/0.652f, color_b_gain = 1.399f/1.021f;
        float[] rgb ,hsl;
        long last_color_time =  System.currentTimeMillis(), last_color_time_interval= 0, last_on_line_time = System.currentTimeMillis();
        int color, last_color = 0;
        ArrayList<Integer> RGB_temp = new ArrayList<Integer>();
        String behavior = "LineFollowing", color_tmp = "";
        // init ProximitySensor
        ProximitySensor p_sensor = new ProximitySensor();
        ProximitySensor p_sensor_nor = new ProximitySensor();
        try {
            while (lineFollowing_flag) {
                ////////////////////////////////////////RGB Calibration & RGB to HSL & RecognizeColor//////////////////////////////////////////////
                RGBSensor rgb_center = new RGBSensor();
                rgb_center.name = "Center";
                getUpdatedRGBValue(rgb_center);
                if(rgb_center.changed == true) {
                    float[] rgb_raw = {SensorData[e_Sensor.DropIR_Dist_R70] * 1000.f * color_r_gain, SensorData[e_Sensor.DropIR_Dist_L70] * 1000.f, SensorData[e_Sensor.DropIR_Dist_B60] * 1000.f * color_b_gain};
                    rgb = getRGB(rgb_raw);
                    hsl = getHSL(rgb);
                    color = recognizeColor(hsl);
                    /////////////////////////////////////////Check timeout/////////////////////////////////////////////
                    if (System.currentTimeMillis() - last_on_line_time > 3000){
                        Log.i(TAG + " Linefollower", String.format("Time out and stop because can not follow line 3 secs" ));
                        lineFollowing_flag =false;
                        result = e_rtn.FailTrackLineTimeOut;
                        break;
                    }
                    /////////////////////////////////////////Decide Behavior/////////////////////////////////////////
                    if ((color!= 0) && (RGB_temp.size() < 3)) {
                        last_on_line_time = System.currentTimeMillis();
                        if(((System.currentTimeMillis() - last_color_time) > 300) && (RGB_temp.size()>0)){
                            RGB_temp.clear();
                            last_color = 0;
                            Log.i(TAG + " Linefollower", String.format("RGB_temp clear, color = %d, last_color_time_interval = " + (System.currentTimeMillis() - last_color_time), color));
                        }
                        if(color == 4){
                            Log.i(TAG + " Linefollower", String.format("Following Black Line"));
                        }else{
                            last_color_time_interval = System.currentTimeMillis() - last_color_time;
                            last_color_time = System.currentTimeMillis();
                            if (color == last_color) {
                                Log.i(TAG + " Linefollower", String.format("RGB_temp skip, color = %d, last_color_time_interval =" + last_color_time_interval, color));
                            } else {
                                RGB_temp.add(color);
                                last_color = color;
                                Log.i(TAG + " Linefollower", String.format("RGB_temp add, color = %d, last_color_time_interval =" + last_color_time_interval, color));
                            }
                        }
                    }

                    if (RGB_temp.size() == 3) {
                        for (int i = 0; i < RGB_temp.size(); i++)
                            color_tmp = color_tmp + RGB_temp.get(i);
                        Log.i(TAG+" Linefollower", String.format("RGB_temp == 3, New behavior, color_tmp = %s ", color_tmp));
                        switch (color_tmp){
                            case "323": behavior = Stop; break;
                            case "232": behavior = UTurn; break;
                            case "212": behavior = Right; break;
                            case "313": behavior = Left; break;
                        }
                        RGB_temp.clear();
                        last_color = 0;
                        color_tmp = "";
                    }
                }
                /////////////////////////////////////////////////Behavior Content/////////////////////////////////////
                p_sensor = getUpdatePValue(p_sensor);
                p_sensor_nor = normalizePValue(p_sensor);
                Log.i(TAG+ " Linefollower", String.format("behavior = %s, pr, pl = %.3f, %.3f",behavior ,p_sensor_nor.pr, p_sensor_nor.pl));
                float vx = 0.0f, vz = 0.0f, error_pr_pl = 0.0f;
                switch (behavior) {
                    case LineFollowing:
                        if (p_sensor.changed == true) {
                            error_pr_pl = p_sensor_nor.pr - p_sensor_nor.pl;
                            vx = sParamLineTracking.vel_vx[sParamLineTracking.e_max] * generateVx(error_pr_pl, sParamLineTracking.w_std * 1.0f, sParamLineTracking.vx_xb, sParamLineTracking.vx_yb);
                            vz = sParamLineTracking.vel_vz[sParamLineTracking.e_max] * generateVz(error_pr_pl, sParamLineTracking.w_std * 3.0f, sParamLineTracking.vz_xb, sParamLineTracking.vz_ya);
                            Log.i(TAG +" Linefollower", String.format("linefollowing : (vx, vz, pr, pl, error) = (%.3f, %.3f, %.3f, %.3f, %.3f)", vx, vz, p_sensor_nor.pr, p_sensor_nor.pl, error_pr_pl ));
                        }
                        break;
                    case Stop:
                        setTaskSpaceVel(0, 0, 0.500f , avoidanceMode);
                        Thread.sleep(900);
                        behavior = LineFollowing;
                        break;
                    case Left:
                        if((p_sensor_nor.pr < 0.1f) && (p_sensor_nor.pl < 0.1f)){
                            setTaskSpaceVel(0.02f, 1.57f, 0.005f , avoidanceMode);
                            Thread.sleep(900);
                            behavior = LineFollowing;
                        }else{
                            if (p_sensor.changed == true) {
                                error_pr_pl = p_sensor_nor.pr - p_sensor_nor.pl;
                                vx = sParamLineTracking.vel_vx[sParamLineTracking.e_max] * generateVx(error_pr_pl, sParamLineTracking.w_std * 1.0f, sParamLineTracking.vx_xb, sParamLineTracking.vx_yb);
                                vz = sParamLineTracking.vel_vz[sParamLineTracking.e_max] * generateVz(error_pr_pl, sParamLineTracking.w_std * 3.0f, sParamLineTracking.vz_xb, sParamLineTracking.vz_ya);
                                Log.i(TAG +" Linefollower", String.format("linefollowing : (vx, vz, pr, pl, error) = (%.3f, %.3f, %.3f, %.3f, %.3f)", vx, vz, p_sensor_nor.pr, p_sensor_nor.pl, error_pr_pl ));
                            }
                        }
                        break;
                    case Right:
                        if((p_sensor_nor.pr < 0.1f) && (p_sensor_nor.pl < 0.1f)){
                            setTaskSpaceVel(0.02f, -1.57f, 0.005f , avoidanceMode);
                            Thread.sleep(900);
                            behavior = LineFollowing;
                        }else{
                            if (p_sensor.changed == true) {
                                error_pr_pl = p_sensor_nor.pr - p_sensor_nor.pl;
                                vx = sParamLineTracking.vel_vx[sParamLineTracking.e_max] * generateVx(error_pr_pl, sParamLineTracking.w_std * 1.0f, sParamLineTracking.vx_xb, sParamLineTracking.vx_yb);
                                vz = sParamLineTracking.vel_vz[sParamLineTracking.e_max] * generateVz(error_pr_pl, sParamLineTracking.w_std * 3.0f, sParamLineTracking.vz_xb, sParamLineTracking.vz_ya);
                                Log.i(TAG +" Linefollower", String.format("linefollowing : (vx, vz, pr, pl, error) = (%.3f, %.3f, %.3f, %.3f, %.3f)", vx, vz, p_sensor_nor.pr, p_sensor_nor.pl, error_pr_pl ));
                            }
                        }
                        break;
                    case UTurn:
                        if((p_sensor_nor.pr < 0.1f) && (p_sensor_nor.pl < 0.1f)){
                            setTaskSpaceVel(0, 1.57f, 0.005f , avoidanceMode);
                            Thread.sleep(1900);
                            behavior = LineFollowing;
                        }else{
                            if (p_sensor.changed == true) {
                                error_pr_pl = p_sensor_nor.pr - p_sensor_nor.pl;
                                vx = sParamLineTracking.vel_vx[sParamLineTracking.e_max] * generateVx(error_pr_pl, sParamLineTracking.w_std * 1.0f, sParamLineTracking.vx_xb, sParamLineTracking.vx_yb);
                                vz = sParamLineTracking.vel_vz[sParamLineTracking.e_max] * generateVz(error_pr_pl, sParamLineTracking.w_std * 3.0f, sParamLineTracking.vz_xb, sParamLineTracking.vz_ya);
                                Log.i(TAG +" Linefollower", String.format("linefollowing : (vx, vz, pr, pl, error) = (%.3f, %.3f, %.3f, %.3f, %.3f)", vx, vz, p_sensor_nor.pr, p_sensor_nor.pl, error_pr_pl ));
                            }
                        }
                        break;
                }

                ///////////////////////////////////////// setTaskSpaceVel safty Check /////////////////////////////////////////////
                result = mSafetyManager.checkSafety(SensorData, StatusData, BumpingStatus, e_SafetyManager.CTRL_BASE_VEL);
                if (result < e_rtn.Initial)
                    break;
                else
                    setTaskSpaceVel(vx, vz, (0.005f+0.145f*Math.abs(error_pr_pl)), 0);

                //////////////////////////////Finish//////////////////////////////////
                if(!lineFollowing_flag){
                    break;
                }
                Thread.sleep(20);
            }
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        setTaskSpaceVel(0, 0, 0.500f , avoidanceMode);
        return result;
    }

    public int stopLineFollowerBridge() {
        return stopLineFollower();
    }

    /**
     * Stop robot following line
     *
     * @return
     */
    private int stopLineFollower() {
        lineFollowing_flag = false;
        Log.i(TAG, String.format("StopLineFollower"));
        setTaskSpaceVel(0.0f, 0.0f, 0.0f, 1);
        return e_rtn.Pass;
    }


    //TODO: LeoCY need to refine ***************************************
    public ProximitySensor normalizePValue(ProximitySensor p_sensor) {
        ProximitySensor p_sensor_nor = new ProximitySensor();
        p_sensor_nor.pr = (p_sensor.pr - sParamLineTracking.param_boundary[sParamLineTracking.e_br]) * ((sParamLineTracking.param_boundary[sParamLineTracking.e_g0] - sParamLineTracking.param_boundary[sParamLineTracking.e_b0]) / (sParamLineTracking.param_boundary[sParamLineTracking.e_gr] - sParamLineTracking.param_boundary[sParamLineTracking.e_br]));
        p_sensor_nor.pl = (p_sensor.pl - sParamLineTracking.param_boundary[sParamLineTracking.e_bl]) * ((sParamLineTracking.param_boundary[sParamLineTracking.e_g0] - sParamLineTracking.param_boundary[sParamLineTracking.e_b0]) / (sParamLineTracking.param_boundary[sParamLineTracking.e_gl] - sParamLineTracking.param_boundary[sParamLineTracking.e_bl]));
        return p_sensor_nor;
    }

    public ProximitySensor getUpdatePValue(ProximitySensor p) {
//        Log.i(TAG, "getUpdatePValue, input p = " + String.format("%.3f, %.3f", p.pl, p.pr));
        if (p.pl != SensorData[e_Sensor.DropIR_Rate_L70] || p.pr != SensorData[e_Sensor.DropIR_Rate_R70]) {
            p.changed = true;
            p.pl = SensorData[e_Sensor.DropIR_Rate_L70];
            p.pr = SensorData[e_Sensor.DropIR_Rate_R70];
        } else p.changed = false;
//        Log.i(TAG, "getUpdatePValue, output p = " + String.format("%b, %.3f, %.3f", p.changed, p.pl, p.pr));
        return p;
    }

    public RGBSensor getUpdatedRGBValue(RGBSensor rgb) {
        switch (rgb.name){
            case "Center" :
//                Log.i(TAG, "getUpdatedRGBValue, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb.r, rgb.g, rgb.b));
                if (rgb.r != SensorData[e_Sensor.DropIR_Dist_R70] || rgb.g != SensorData[e_Sensor.DropIR_Dist_L70] || rgb.b != SensorData[e_Sensor.DropIR_Dist_B60]) {
                    rgb.changed = true;
                    rgb.r = SensorData[e_Sensor.DropIR_Dist_R70];
                    rgb.g = SensorData[e_Sensor.DropIR_Dist_L70];
                    rgb.b = SensorData[e_Sensor.DropIR_Dist_B60];
                } else rgb.changed = false;
//                Log.i(TAG, "getUpdatedRGBValue, output rgb = " + String.format("%b, %.3f, %.3f, %.3f", rgb.changed, rgb.r, rgb.g, rgb.b));
                break;
            case "Left" :
                break;
            case"Right" :
                break;
            case"Null" :
                Log.i(TAG, String.format("rgb_name = %s", rgb.name ) + " Please Define it");
                break;
        }
        return rgb;
    }

    public float [] generateVel(float x, float xa, float xb, float ya) {
        float [] vel = {1.0f, 0.0f};
        float abs_x = Math.abs(x);
        if (xa > xb) vel[sParamLineTracking.e_vz] = 1.0f;
        else if (abs_x <= xa) vel[sParamLineTracking.e_vz] = 0.0f;
        else if (abs_x >= xb) vel[sParamLineTracking.e_vz] = 1.0f;
        else vel[sParamLineTracking.e_vz] = ya + (1.0f - ya) * (abs_x - xa) / (xb - xa);
        if (x < 0.0f) vel[sParamLineTracking.e_vz] = -1.0f * vel[sParamLineTracking.e_vz];
        vel[sParamLineTracking.e_vx] = 1.0f - Math.abs(vel[sParamLineTracking.e_vz]);
        return vel;
    }

    public float generateVx(float x, float xa, float xb, float yb) {
        float vx;
        float abs_x = Math.abs(x);
        if (xa > xb) vx = yb;
        else if (abs_x <= xa) vx = 1.0f;
        else if (abs_x >= xb) vx = yb;
        else vx = yb + (1.0f - yb) * (abs_x - xb) / (xa - xb);
        return vx;
    }

    public float generateVz(float x, float xa, float xb, float ya) {
        float vz;
        float abs_x = Math.abs(x);
        if (xa > xb) vz = 1.0f;
        else if (abs_x <= xa) vz = 0.0f;
        else if (abs_x >= xb) vz = 1.0f;
        else vz = ya + (1.0f - ya) * (abs_x - xa) / (xb - xa);
        if (x < 0.0f) vz = -1.0f * vz;
        return vz;
    }

    public float[] getRGB(float [] rgb_raw) {
//        Log.i(TAG, "getRGB, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb_raw[sParamLineTracking.e_r], rgb_raw[sParamLineTracking.e_g], rgb_raw[sParamLineTracking.e_b]));
        float [] rgb = rgb_raw;
        float max_rgb = Math.max(Math.max(rgb_raw[sParamLineTracking.e_r], rgb_raw[sParamLineTracking.e_g]), rgb_raw[sParamLineTracking.e_b]);
        if (max_rgb > 255.0f) {
            for (int i = 0; i < 3; i++)
                rgb[i] = 255.0f * rgb[i] / max_rgb;
        }
//        Log.i(TAG, "getRGB, output rgb = " + Arrays.toString(rgb));
        return rgb;
    }

    public float[] getHSL(float [] rgb) {
//        Log.i(TAG, "getHSL, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb[sParamLineTracking.e_r], rgb[sParamLineTracking.e_g], rgb[sParamLineTracking.e_b]));
        float[] hsl = {0.0f, 0.0f, 0.0f};
        rgb[sParamLineTracking.e_r] = rgb[sParamLineTracking.e_r] / 255.0f;
        rgb[sParamLineTracking.e_g] = rgb[sParamLineTracking.e_g] / 255.0f;
        rgb[sParamLineTracking.e_b] = rgb[sParamLineTracking.e_b] / 255.0f;
        float max_rgb = Math.max(Math.max(rgb[sParamLineTracking.e_r], rgb[sParamLineTracking.e_g]), rgb[sParamLineTracking.e_b]);
        float min_rgb = Math.min(Math.min(rgb[sParamLineTracking.e_r], rgb[sParamLineTracking.e_g]), rgb[sParamLineTracking.e_b]);
        // get h
        if (max_rgb == min_rgb)
            hsl[sParamLineTracking.e_h] = 0.0f;
        else if ((max_rgb == rgb[sParamLineTracking.e_r]) && (rgb[sParamLineTracking.e_g] >= rgb[sParamLineTracking.e_b]))
            hsl[sParamLineTracking.e_h] = 60.0f * (rgb[sParamLineTracking.e_g] - rgb[sParamLineTracking.e_b]) / (max_rgb - min_rgb);
        else if ((max_rgb == rgb[sParamLineTracking.e_r]) && (rgb[sParamLineTracking.e_g] < rgb[sParamLineTracking.e_b]))
            hsl[sParamLineTracking.e_h] = 60.0f * (rgb[sParamLineTracking.e_g] - rgb[sParamLineTracking.e_b]) / (max_rgb - min_rgb) + 360.0f;
        else if (max_rgb == rgb[sParamLineTracking.e_g])
            hsl[sParamLineTracking.e_h] = 60.0f * (rgb[sParamLineTracking.e_b] - rgb[sParamLineTracking.e_r]) / (max_rgb - min_rgb) + 120.0f;
        else if (max_rgb == rgb[sParamLineTracking.e_b])
            hsl[sParamLineTracking.e_h] = 60.0f * (rgb[sParamLineTracking.e_r] - rgb[sParamLineTracking.e_g]) / (max_rgb - min_rgb) + 240.0f;
        // get l
        hsl[sParamLineTracking.e_l] = 0.5f * (max_rgb + min_rgb);
        // get s
        if ((hsl[sParamLineTracking.e_l] == 0.0f) || (max_rgb == min_rgb))
            hsl[sParamLineTracking.e_s] = 0.0f;
        else if ((hsl[sParamLineTracking.e_l] > 0.0f) && (hsl[sParamLineTracking.e_l] <= 0.5f))
            hsl[sParamLineTracking.e_s] = (max_rgb - min_rgb) / (max_rgb + min_rgb);
        else if (hsl[sParamLineTracking.e_l] > 0.5f)
            hsl[sParamLineTracking.e_s] = (max_rgb - min_rgb) / (2.0f - max_rgb - min_rgb);
//        Log.i(TAG, "getHSL, output hsl = " + Arrays.toString(hsl));
        return hsl;
    }

    public float getGray(float[] rgb){
        float gray = 0;
        for(int i = 0; i<3; i++) gray = gray+rgb[i];
        gray = gray/3;
        return gray;
    }

    public int recognizeColor(float [] hsl) {
        // r, g, b, k, other = 1, 2, 3, 4, 0
//        Log.i(TAG, "recognizeColor, input hsl = " + String.format("%.3f, %.3f, %.3f", hsl[sParamLineTracking.e_h], hsl[sParamLineTracking.e_s], hsl[sParamLineTracking.e_l]));
        int color = sParamLineTracking.e_color_other;
        if (hsl[sParamLineTracking.e_h] > 0.0f && hsl[sParamLineTracking.e_h] < 20.0f && hsl[sParamLineTracking.e_s] > 0.20f && hsl[sParamLineTracking.e_l] > 0.30f && hsl[sParamLineTracking.e_l] < 0.80f)
            color = sParamLineTracking.e_color_r;
        else if (hsl[sParamLineTracking.e_h] > 300.0f && hsl[sParamLineTracking.e_s] > 0.20f && hsl[sParamLineTracking.e_l] > 0.30f && hsl[sParamLineTracking.e_l] < 0.80f)
            color = sParamLineTracking.e_color_r;
        else if (hsl[sParamLineTracking.e_h] > 90.0f && hsl[sParamLineTracking.e_h] < 170.0f && hsl[sParamLineTracking.e_s] > 0.10f && hsl[sParamLineTracking.e_l] > 0.15f && hsl[sParamLineTracking.e_l] < 0.80f)
            color = sParamLineTracking.e_color_g;
        else if (hsl[sParamLineTracking.e_h] > 180.0f && hsl[sParamLineTracking.e_h] < 255.0f && hsl[sParamLineTracking.e_s] > 0.10f && hsl[sParamLineTracking.e_l] > 0.15f && hsl[sParamLineTracking.e_l] < 0.80f)
            color = sParamLineTracking.e_color_b;
        else if (hsl[sParamLineTracking.e_l] < 0.5f)
            color = sParamLineTracking.e_color_k;
//        Log.i(TAG, "recognizeColor, output color = " + String.format("%d", color));
        return color;
    }

    public class ProximitySensor {
        boolean changed = false;
        float pl = 0.0f;
        float pr = 0.0f;
    }

    public static class RGBSensor {
        String name = "Null";// Center, Left, Right
        boolean changed = false;
        float r = 0.0f;
        float g = 0.0f;
        float b = 0.0f;
    }

    public class ParamLineTracking {
        // enum
        int e_h = 0;
        int e_s = 1;
        int e_l = 2;
        int e_vx = 0;
        int e_vz = 1;
        int e_r = 0;
        int e_g = 1;
        int e_b = 2;
        int e_color_other = 0;
        int e_color_r = 1;
        int e_color_g = 2;
        int e_color_b = 3;
        int e_color_k = 4;
        int e_br = 0;
        int e_bl = 1;
        int e_gr = 2;
        int e_gl = 3;
        int e_g0 = 4;
        int e_b0 = 5;
        int e_min = 0;
        int e_max = 1;
        // white
        float w_std = 0.0f;
        // velocity boundary
        float [] vel_vz = {0.15f, 1.00f};
        float [] vel_vx = {0.00f, 0.15f};
        // control parameters
        float vz_xb = 0.80f;//rotation parameter
        float vz_ya = vel_vz[0] / vel_vz[1];
        float vx_xb = 0.80f;//rotation parameter
        float vx_yb = vel_vx[0] / vel_vx[1];
        // boundary
        // BR = 3.70f, BL = 4.00f, GR = 6.00f, GL = 6.50f, G0 = 1.00f, B0 = 0.00f;  tape K1
        // BR = 0.70f, BL = 0.72f, GR = 6.00f, GL = 6.50f, G0 = 1.00f, B0 = 0.00f;  tape K2
        // BR = 0.90f, BL = 0.90f, GR = 10.00f, GL = 10.70f, G0 = 1.00f, B0 = 0.00f; paper
        float [] param_boundary = {0.70f, 0.72f, 6.00f, 6.50f, 1.00f, 0.00f};
    }
    public int stopLineFollowerBridge() {
        return stopLineFollower();
    }

    /**
     * Stop robot following line
     *
     * @return
     */
    private int stopLineFollower() {

        //TODO LeoCY implement here
        lineFollowing_flag = false;
        Log.i(TAG, String.format("StopLineFollower"));
        setTaskSpaceVel(0.0f, 0.0f, 0.0f, 1);
        return e_rtn.Pass;
    }
    //TODO: LeoCY need to refine ***************************************



    /**
     * Parameter setting or key-in commands w/o defined APIs
     */
    public int sendRawDataBridge(int CmdID, byte[] CmdData) throws RemoteException {
        String str = "";
        for (int i = 0; i < CmdData.length; i++) str += String.format("%d, ", CmdData[i]);
        Log.i(TAG, String.format("sendRawDataBridge: (%d, %d), mCmdData(byte): ", CmdID, CmdData.length) + str);

        return sendCommandDirect(CmdID, CmdData.length, CmdData);
    }

    public int setMotorParameterBridge(int CmdID, short MotorNo, short Type, float[] CmdData) throws RemoteException {
        return sendCommand(setMCUPara(CmdID, MotorNo, Type, CmdData));
    }

    /**
     * Revise motor velocity bound in MCU
     *
     * @param MotorNo motor serial number
     * @param CmdData new velocity bound
     * @return
     * @throws RemoteException
     */
    public int setMotorVelocityBridge(short MotorNo, float[] CmdData) throws RemoteException {
        mRobotSpec.setVmax(CmdData[0]);
        Log.i(TAG, String.format("setMotorVelocityBridge: ", Arrays.toString(CmdData)));
        int CmdID = e_CmdID.ControllerLimit;
        short Type = e_MCUPara.Velocity;

        return sendCommand(setMCUPara(CmdID, MotorNo, Type, CmdData));
    }

    /**
     * Revise base velocity bound in MCU
     *
     * @param CmdData new velocity bound
     * @throws RemoteException
     */
    private void setBaseVelocityBridge(float[] CmdData) throws RemoteException { //set velocity for both Wheel_L and Wheel_R
        setMotorVelocityBridge(e_MotorNo.Wheel_L, CmdData);
        setMotorVelocityBridge(e_MotorNo.Wheel_R, CmdData);
    }

    /**
     * Revise motor acceleration bound in MCU
     *
     * @param MotorNo motor serial number
     * @param CmdData new acceleration bound
     * @return
     * @throws RemoteException
     */
    public int setMotorAccelerationBridge(short MotorNo, float[] CmdData) throws RemoteException {
        int CmdID = e_CmdID.ControllerLimit;
        short Type = e_MCUPara.Acceleration;

        return sendCommand(setMCUPara(CmdID, MotorNo, Type, CmdData));
    }

    /**
     * Revise base acceleration bound in MCU
     *
     * @param CmdData new acceleration bound
     * @return
     * @throws RemoteException
     */
    private void setBaseAccelerationBridge(float[] CmdData) throws RemoteException { //set Acceleration for both Wheel_L and Wheel_R
        setMotorAccelerationBridge(e_MotorNo.Wheel_L, CmdData);
        setMotorAccelerationBridge(e_MotorNo.Wheel_R, CmdData);
    }

    /**
     * Reset odometry of robot in MCU
     *
     * @param CmdData odometry(x, y, theta)
     * @return
     * @throws RemoteException
     */
    public int setOdometryBridge(float[] CmdData) throws RemoteException {
        int CmdID = e_CmdID.SetOdometry;
        int result = sendCommand(setMCUPara(CmdID, (short) 0, (short) 0, CmdData));
        try {
            Thread.sleep(100); // communication time
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        Log.i(TAG, String.format("setOdometry(%.3f, %.3f, %.3f) result: %d MobileStatus: %d", CmdData[0], CmdData[1], CmdData[2], result, StatusData[e_Status.BaseStatus]));

        return result;
    }

    private String setMCUPara(int CmdID, short MotorNo, short Type, float[] CmdData) {
        short[] targetPose;
        String cmdHex = null;
        switch (CmdID) {
            case e_CmdID.ControllerLimit:
                if (MotorNo < 2) {  // e_MotorNo.NeckYaw = 0, // e_MotorNo.NeckPitch = 1;
                    targetPose = new short[]{(short) (MotorNo << 8 | Type), (short) (Math.toDegrees(CmdData[0]) * MCU_UNIT_DEG), (short) (Math.toDegrees(CmdData[1]) * MCU_UNIT_DEG)};
                } else {   // e_MotorNo.Wheel_L = 2, e_MotorNo.Wheel_R = 3;
                    targetPose = new short[]{(short) (MotorNo << 8 | Type), (short) (CmdData[0] * MCU_UNIT_M), (short) (CmdData[1] * MCU_UNIT_M)};
                }
                Log.i(TAG, String.format("ControllerLimit:(motor, type, max, min) = (%d, %d, %d, %d)", MotorNo, Type, targetPose[1], targetPose[2]));
                cmdHex = MotionUtil.cmdBytesToHex(e_CmdID.ControllerLimit, targetPose);
                break;
            case e_CmdID.ControllerGain:
                targetPose = new short[]{(short) (MotorNo << 8 | Type), (short) CmdData[0], (short) CmdData[1], (short) CmdData[2]};
                Log.i(TAG, String.format("ControllerGain:(motor, type, P, I, D) = (%d, %d, %d, %d, %d)", MotorNo, Type, targetPose[1], targetPose[2], targetPose[3]));
                cmdHex = MotionUtil.cmdBytesToHex(e_CmdID.ControllerGain, targetPose);
                break;
            case e_CmdID.SetOdometry:
                // The X, Y, Theta in MCU is int_32, so we have to desperate the data into low(last 16 bits) and high(first 16 bits) part
                short lowShort_X = (short) (CmdData[0] * MCU_UNIT_M);
                short highShort_X = (short) ((short) (CmdData[0] * MCU_UNIT_M) >> 16);
                short lowShort_Y = (short) (CmdData[1] * MCU_UNIT_M);
                short highShort_Y = (short) ((short) (CmdData[1] * MCU_UNIT_M) >> 16);
                short lowShort_Theta = (short) (Math.toDegrees(CmdData[2]) * MCU_UNIT_DEG);
                short highShort_Theta = (short) ((short) (Math.toDegrees(CmdData[2]) * MCU_UNIT_DEG) >> 16);
                targetPose = new short[]{(short) (MotorNo << 8 | Type), lowShort_X, highShort_X, lowShort_Y, highShort_Y, lowShort_Theta, highShort_Theta};
                Log.i(TAG, String.format("SetOdometry:(X, Y, Theta) = (%.3f(m), %.3f(m), %.3f(deg))", CmdData[0], CmdData[1], Math.toDegrees(CmdData[2])));
                cmdHex = MotionUtil.cmdBytesToHex(e_CmdID.SetOdometry, targetPose);
                break;
            default:
                break;
        }

        return cmdHex;
    }


    /**
     * @param AvoidanceMode
     * @return
     */
    public int setAvoidanceModeBridge(int AvoidanceMode) {

        return setAvoidanceMode(AvoidanceMode);
    }

    private int setAvoidanceMode(int AvoidanceMode) {

        short[] CmdData = {01, (short) AvoidanceMode};   // AvoidanceMode = 0x01, 0x02
        Log.i(TAG, String.format("setAvoidanceMode(%d)", AvoidanceMode));
        return sendCommand(MotionUtil.cmdBytesToHex(e_CmdID.AvoidanceMode, CmdData));
    }

    public int createDummyCoordinateBridge(boolean DummyCoordinate) {
        return createDummyCoordinate(DummyCoordinate);
    }

    /**
     * Record current odometry as reference coordinate for absMoveTo
     *
     * @param DummyCoordinate
     * @return
     */
    private int createDummyCoordinate(boolean DummyCoordinate) {
        if (DummyCoordinate) {
            DummyOdometryX = SensorData[e_Sensor.Odometry_X];
            DummyOdometryY = SensorData[e_Sensor.Odometry_Y];
            DummyOdometryTheta = SensorData[e_Sensor.Odometry_Theta];
            Log.i(TAG, String.format("Dummy Coordinate(%.3f, %.3f, %.3f)", DummyOdometryX, DummyOdometryY, DummyOdometryTheta));
        } else {
            DummyOdometryX = 0;
            DummyOdometryY = 0;
            DummyOdometryTheta = 0;
        }

        return e_rtn.Pass;
    }

    public int absMoveToBridge(float absX, float absY, float absTheta) throws RemoteException {
        return absMoveTo(absX, absY, absTheta);
    }

    /**
     * Move base in assigned absolute distance based on current odometry
     *
     * @param absX     is distance of movement in current robot facing direction, unit: m
     * @param absY     is distance of movement in current robot side direction, unit: m
     * @param absTheta is angular distance of movement, unit: rad
     * @return
     * @throws RemoteException
     */
    private int absMoveTo(float absX, float absY, float absTheta) throws RemoteException {
        int result = e_rtn.Initial;
        float OdometryX = SensorData[e_Sensor.Odometry_X];
        float OdometryY = SensorData[e_Sensor.Odometry_Y];
        float OdometryTheta = SensorData[e_Sensor.Odometry_Theta];
        float tempX = (float) (DummyOdometryX + absX * Math.cos(DummyOdometryTheta) - absY * Math.sin(DummyOdometryTheta));
        float tempY = (float) (DummyOdometryY + absX * Math.sin(DummyOdometryTheta) + absY * Math.cos(DummyOdometryTheta));
        float tempTheta = DummyOdometryTheta + absTheta;
        float relX = (float) ((tempX - OdometryX) * Math.cos(OdometryTheta) + (tempY - OdometryY) * Math.sin(OdometryTheta));
        float relY = (float) ((tempY - OdometryY) * Math.cos(OdometryTheta) - (tempX - OdometryX) * Math.sin(OdometryTheta));
        float relTheta = tempTheta - OdometryTheta;
        Log.i(TAG, String.format("absMoveTo(tempX, tempY, tempTheta, relX, relY, relTheta) = (%.3f, %.3f, %.3f, %.3f, %.3f, %.3f)", tempX, tempY, Math.toDegrees(tempTheta), relX, relY, Math.toDegrees(relTheta)));
        result = relMoveToBridge(relX, relY, relTheta, 0);

        return result;
    }

    public int enableAntiDroppingBridge(byte DropIRNo, boolean mode) {
        return enableAntiDropping(DropIRNo, mode);
    }

    private int enableAntiDropping(byte DropIRNo, boolean mode) {
        byte[] iCmdData;
        int result = e_rtn.Initial;
        if (mode) {
            iCmdData = new byte[]{00, 03, 00, 01, 01, DropIRNo, 00, 00};    // 00: Enable the Anti-Dropping mechanism
        } else {
            iCmdData = new byte[]{00, 03, 00, 01, 01, DropIRNo, 01, 00};    // 01: Disable the Drop IR functions
        }

        try {
            result = sendRawDataBridge(e_CmdID.Vendor, iCmdData);
            Thread.sleep(100);
        } catch (RemoteException | InterruptedException e) {
            e.printStackTrace();
        }
        if (mode) { // Enable the anti-dropping mechanism
            Log.i(TAG, String.format("Enable Drop IR(%d) %d, %d, %d, %d, %d, %d, %d", e_CmdID.Vendor, iCmdData[0], iCmdData[1], iCmdData[2], iCmdData[3], iCmdData[4], iCmdData[5], iCmdData[6]));
        } else {
            Log.i(TAG, String.format("Disable Drop IR(%d) %d, %d, %d, %d, %d, %d, %d", e_CmdID.Vendor, iCmdData[0], iCmdData[1], iCmdData[2], iCmdData[3], iCmdData[4], iCmdData[5], iCmdData[6]));
        }

        return result;
    }

    /**
     * Create arrays to collect sensor(sensor manager) and status data(robot control manager)
     */
    private static final int receivedSensorDataSize = 50;

    private float[] SensorData = new float[receivedSensorDataSize];
    private int[] StatusData = new int[receivedSensorDataSize];
    private int BumpingStatus = 0;

    @Override
    public void onSensorChanged(float[] sensorData) {
        SensorData = sensorData;
    }

    @Override
    public void onStatusChanged(int[] statusData) {
        StatusData = statusData;
    }

    @Override
    public void onCollisionDetected(int collisionMode) {
        BumpingStatus = collisionMode;
    }

    private int checkNeckStatus(int status, int executedTime) {
        int timeStamp = TIME_SLEEP / 2;
        int count = 0, CounterOfLowerBound = (int) Math.floor(executedTime / timeStamp * 0.9f);   // Check the status after 90% of the max. of yawTime or pitchTime
        int CounterOfTimeout = (int) Math.ceil((executedTime + TIME_RESPOND) / timeStamp);
        do {
            try {
                Thread.sleep(timeStamp);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
            if (status > e_rtn.Initial) {
                status = mSafetyManager.checkSafety(SensorData, StatusData, BumpingStatus, e_SafetyManager.CONTRL_NECK);
                if (count >= CounterOfLowerBound && (StatusData[e_Status.NeckStatus] & e_Neck.PitchBusy) == 0) {
                    break;    // Finish the neck motion and status
                } else if (!(status == e_rtn.OC_Neck_Pitch || status == e_rtn.OL_Neck_Pitch)) {
                    status = e_rtn.Pass; //Just return status about neck motors
                }
            }
            count++;
        }
        while (count < CounterOfTimeout && status >= 0 && NeckStopFlag == 0);   // NeckStopFlag added while StopNeck is triggered on 2017/7/13

        if (status > e_rtn.Initial && count >= CounterOfTimeout) {
            Log.i(TAG, String.format("Time out(%d, %d) with NeckStatus: %d, OCP/OLP/OTP = (%d, %d)", count, CounterOfTimeout, StatusData[e_Status.NeckStatus], StatusData[e_Status.CurrentFlag], StatusData[e_Status.TempFlag]));
            status = e_rtn.FailTimeout;
        } else if (NeckStopFlag == 1) {
            Log.i(TAG, "Terminated by stop command: Stop(motorNo = 5 or 6, stopTime = xxx) ");
            NeckStopFlag = 0;   // Reset the flag as 0 for the following process.
        }

        return status;
    }

    /**
     * Check the Safety status while performing BasePosCtrl
     *
     * @return >0 Pass; <0 Fail
     */
    private int checkBasePosCtrlStatus() {
        int status = e_rtn.Pass;
        // due to AP team request, even if alarm is triggered, they hope robot still finish left task or movement.
        // therefore, put the checkObstacleAvoidance and checkAntiDrop in the last.
        try {
            do {
                Thread.sleep(100);
                status = mSafetyManager.checkSafety(SensorData, StatusData, BumpingStatus, e_SafetyManager.BASE_POS_CTRL);
                if(status < e_rtn.Initial) break;
            }
            while (((StatusData[e_Status.BaseStatus] & e_Base.Busy) > 0) && (status > e_rtn.Initial));

            if(status > e_rtn.Initial)
                status = mSafetyManager.checkObstacleAvoidance(SensorData, StatusData, e_SafetyManager.BASE_POS_CTRL);
            if(status > e_rtn.Initial)
                status = mSafetyManager.checkAntiDrop(StatusData);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        Log.i(TAG, String.format("checkBasePosCtrlStatus: status = %d, BaseStatus = %d ; DropIRFlag = %d", status, StatusData[e_Status.BaseStatus], StatusData[e_Status.DropIRFlag]) + MotionUtil.generateSensorInfoString(SensorData, StatusData));
        return status;
    }

    /**
     * Check the Safety status while performing RelMoveTo
     *
     * @return >0 Pass; <0 Fail
     */
    private int checkLocomotionStatus() {
        int status = e_rtn.Initial;

        do {
            try {
                // Only print out the log while the bumping is detected.
                if (BumpingStatus != e_BumpingStatus.Nothing)
                    Log.i(TAG, String.format("checkLocomotionStatus DataScienceDetectionStatus: %d", BumpingStatus));
                Thread.sleep(TIME_SLEEP);
                status = mSafetyManager.checkSafety(SensorData, StatusData, BumpingStatus, e_SafetyManager.REL_MOVE_TO); // Check locomotion safety including drop, bumping and protection
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        while (((StatusData[e_Status.BaseStatus] & e_Base.Busy) > 0) /*&& (status > e_rtn.Initial)*/);

        // Check and analyze the base status
//        status = mSafetyManager.checkBaseSafety(status, mRobotSensorManager.mSensorInfo);
        if (status > e_rtn.Initial)
            status = mSafetyManager.checkObstacleAvoidanceTimeout(StatusData);
            Log.i(TAG, String.format("checkLocoMotionStatus : BaseStatus = %d ; return = %d", StatusData[e_Status.BaseStatus], status));
        return status;
    }

    /**
     * Clear previous OLP/OCP/OTP flag in MUC
     *
     * @param NeckFlag
     * @param BaseFlag
     */
    private void clearProtection(boolean NeckFlag, boolean BaseFlag) {
        int CmdID = e_CmdID.Vendor;

        try {
            BumpingStatus = e_BumpingStatus.Nothing;
            if (StatusData[e_Status.CurrentFlag] > 0 || StatusData[e_Status.TempFlag] > 0) {      // Only execute while any OCP/OLP/OTP flag at neck or base is raised.
                for (byte type = 0; type < 3; type++) {                                            // type = 0 (OCP), 1 (OLP), 2 (OTP)
                    if (NeckFlag) {
                        byte[] CmdData = {0, 3, 0, 1, 2, type, 3, 0, 0, 0};                         // 0x03 for yaw and pitch bits (0x01 and 0x02)
                        sendRawDataBridge(CmdID, CmdData);
                    }
                    if (BaseFlag) {
                        byte[] CmdData = {0, 3, 0, 1, 2, type, 12, 0, 0, 0};                        // 0x12 for left- and right-wheel bits (0x04 and 0x08)
                        sendRawDataBridge(CmdID, CmdData);
                    }
                }
            }
        } catch (RemoteException e) {
            e.printStackTrace();
        }

        // Sleep 20 ms for making sure that the status is updated and clear after the command is sent.
        try {
            Thread.sleep(20);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    /**
     * Input safety check for overflow or under control tolerance
     *
     * @param x     moving distance that in robot facing direction
     * @param y     moving distance that in robot side direction
     * @param theta angular distance
     * @return
     */
    public int blockNonsenseCommand(float x, float y, float theta) {
        int result = e_rtn.Initial;
        short x_Cmd = (short) (MCU_UNIT_M * x), y_Cmd = (short) (MCU_UNIT_M * y), theta_Cmd = (short) (MCU_UNIT_DEG * Math.toDegrees(theta));
        if (Math.abs(x_Cmd) >= Short.MAX_VALUE - 1 || Math.abs(y_Cmd) >= Short.MAX_VALUE - 1 || Math.abs(theta_Cmd) >= Short.MAX_VALUE - 1) {
            Log.i(TAG, String.format("The input command is overflow!"));
            result = e_rtn.FailOverflow;
        } else {
            float distance_Cmd = (float) Math.sqrt(x * x + y * y);
            if (distance_Cmd <= RobotSpec.distance_min && Math.abs(theta) <= RobotSpec.angle_min) {
                Log.i(TAG, String.format("The input command is too small!"));
                result = e_rtn.BlockCommand;
            } else result = e_rtn.Pass;
        }

        return result;
    }

    /**
     * Send a byte-array command given by user to MCU. This command is not used or defined in MotionService.
     *
     * @param CmdID   Command ID defined by MCU
     * @param CmdSize Command size of the transmitted data
     * @param CmdData Command data in byte array (less than 10 bytes) defined in MCU
     * @return >0 Pass; <0 Fail
     */
    private int sendCommandDirect(int CmdID, int CmdSize, byte[] CmdData) throws RemoteException {
        short[] temp_CmdData = new short[CmdSize];
        short[] mCmdData = new short[CmdSize / 2];
        String str = "";

        for (int i = 0; i < CmdSize; i++) {
            temp_CmdData[i] = (short) (CmdData[i] & 0xFF); // In order to be unsigned byte
        }
        for (int i = 0; i < CmdSize / 2; i++) {
            mCmdData[i] = (short) (temp_CmdData[2 * i + 1] << 8 | temp_CmdData[2 * i]);
            str += String.format("%d, ", mCmdData[i]);
        }
//        short[] mCmdData = new short[]{(short) (temp_CmdData[1] << 8 | temp_CmdData[0]), (short) (temp_CmdData[3] << 8 | temp_CmdData[2]), (short) (temp_CmdData[5] << 8 | temp_CmdData[4]), (short) (temp_CmdData[7] << 8 | temp_CmdData[6]), (short) (temp_CmdData[9] << 8 | temp_CmdData[8])};
        Log.i(TAG, String.format("sendCommand = CmdID: %d; CmdSize: %d; mCmdData(short): ", CmdID, CmdSize) + str);

        return sendCommand(sendCommandDirect((short) CmdID, (short) CmdSize / 2, mCmdData));
    }

    /**
     * Send a command given by user to MCU
     *
     * @param CmdID
     * @param CmdSize
     * @param CmdData
     * @return
     */
    private String sendCommandDirect(int CmdID, int CmdSize, short CmdData[]) {
        String cmdHex = MotionUtil.cmdBytesToHex((short) CmdID, CmdData);
        return (cmdHex);
    }

    /**
     * aa55 + LengthByte + (CmdID + CmdSize + CmdData) + CheckSum, where CheckSum = bytesToHex( XOR(textCommandPacket) ).substring(6, 8)
     *
     * @param CmdPacket
     * @return e_rtn
     */
    private int sendCommand(String CmdPacket) {
        int count = 0, result;
        String LengthByte = MotionUtil.bytesToHex((ByteBuffer.allocate(4).putInt(CmdPacket.length() / 2).array())).substring(6, 8);    // Only take the last two byte, that is, 0xFFFFFFFF -> 0xFF
        String textCommandPacket = LengthByte + CmdPacket;
        String sendCommandPacket = "aa55" + textCommandPacket + MotionUtil.bytesToHex(MotionUtil.CheckSum(textCommandPacket)).substring(6, 8);
        do {
            try {
                mRobotControlManager.writeCommand(MotionUtil.hexStringToByteArray(sendCommandPacket));
                Log.d(TAG, "--sendCommand()--> Success: " + sendCommandPacket);
                result = e_rtn.Pass;
                break;
            } catch (Exception e) {
                count++;
                Log.d(TAG, String.format("--sendCommand()--> failed: " + sendCommandPacket + ", retry = %d", count));
                result = e_rtn.FailSendCmdData;

                try {
                    Thread.sleep(5);
                } catch (InterruptedException e1) {
                    e1.printStackTrace();
                }
            }
        } while (count < 3); //Fail and retry 3 times
        Log.d(TAG, String.format("--sendCommand()--> " + sendCommandPacket + ", result = %d", result));
        return result;
    }
}
