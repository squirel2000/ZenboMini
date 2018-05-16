package com.asus.controlapi;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.RemoteException;
import android.util.Log;

import com.asus.android.robot.RobotControlManager;
import com.asus.controlapi.constant.e_CmdID;
import com.asus.controlapi.constant.e_Neck;
import com.asus.controlapi.constant.e_Sensor;
import com.asus.controlapi.constant.e_Status;
import com.asus.controlapi.constant.e_rtn;
import com.asus.controlapi.listener.SensorListener;

import java.nio.ByteBuffer;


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
     * About time constant
     */
    private static final int TIME_SLEEP = 100;
    private final static int TIME_RESPOND = 3000; // OLP detect time

    private float[] curNeckJointAngle = {0, 0};
    /**
     * Creates a MotionAPI with the arguments
     *
     * @param context             scene of the app
     * @param robotControlManager communication interface to mcu in order to send command
     */
    ///Leocy LineFollowing
    private boolean Go_startLF = true; //Leocy GO_LineFollower
    private float R45_threshold = (float) (4.5 + 6.9) / 2; // ( min + max)/2
    private float L45_threshold = (float) ((4.5 + 7.1) / 2); // ( min + max)/2
    private int avoidanceModetemp = 0;
    private Thread Thread_LineFollower = null;
    private Runnable Go_LineFollower= new Runnable() {
        @Override
        public void run() {

        }
    };

    public MotionAPI(Context context, RobotControlManager robotControlManager) {
        this.mContext = context;
        this.mRobotControlManager = robotControlManager;
    }

    public int ctrlNeckJointBridge(float yawAngle, float yawTime, float pitchAngle, float pitchTime) {
        Log.i(TAG, String.format("Neck before action(%.3f, %.3f)", Math.toDegrees(SensorData[e_Sensor.NeckYawEnc]), Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc])));
        Log.i(TAG, String.format("ctrlNeckJoint(yaw, yawTime, pitch, pitchTime) = (%3.3f, %3.3f, %3.3f, %3.3f)", Math.toDegrees(yawAngle), yawTime, Math.toDegrees(pitchAngle), pitchTime));
        long startTimeStamp1 = System.currentTimeMillis();
        int result = sendCommand(ctrlNeckJoint(yawAngle, yawTime, pitchAngle, pitchTime));
        if(result >= e_rtn.Pass){
            int executedTime = (int) (Math.max(yawTime, pitchTime) * MCU_UNIT_MSEC);
            result = checkNeckStatus(result, executedTime);
            long startTimeStamp2 = System.currentTimeMillis();
            if (result > e_rtn.Initial) {
                curNeckJointAngle = new float[]{yawAngle, pitchAngle};
            } else {
                curNeckJointAngle = new float[]{SensorData[e_Sensor.NeckYawEnc], SensorData[e_Sensor.NeckPitchEnc]};
            }
            Log.i(TAG, String.format("Neck after action(%.3f, %.3f) and Time(%d, %d) and result: %d", Math.toDegrees(SensorData[e_Sensor.NeckYawEnc]), Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc]), (System.currentTimeMillis() - startTimeStamp1), (System.currentTimeMillis() - startTimeStamp2), result));
        }

        return result;
    }

    private String ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) {
        short targetPose[] = {(short) (Math.toDegrees(yawAngle) * MCU_UNIT_DEG), (short) (Math.toDegrees(pitchAngle) * MCU_UNIT_DEG), (short) (yawTime * MCU_UNIT_MSEC), (short) (pitchTime * MCU_UNIT_MSEC)};  // Convert to 0.1 deg and msec

        return MotionUtil.cmdBytesToHex(e_CmdID.NeckJointCtrl, targetPose);
    }

    public int startLineFollowerBridge(float refDistance, float refIntensity, int avoidanceMode) {
        return startLineFollower(refDistance, refIntensity, avoidanceMode);
    }

    private int startLineFollower(float refDistance, float refIntensity, int avoidanceMode) {
        //TODO LeoCY implement here
        Log.i(TAG, String.format("StartLineFollower"));
        avoidanceModetemp = avoidanceMode;
        Go_startLF = true;
        while (Go_startLF) {
            if (SensorData[e_Sensor.DropIR_Rate_R45] <= R45_threshold) {
                setBaseVel(0.01f, -0.2f, 0.005f, avoidanceModetemp);
            } else if (SensorData[e_Sensor.DropIR_Rate_L45] <= L45_threshold) {
                setBaseVel(0.01f, 0.2f, 0.005f, avoidanceModetemp);
            } else if ((SensorData[e_Sensor.DropIR_Rate_L45] > L45_threshold)&&(SensorData[e_Sensor.DropIR_Rate_R45] > R45_threshold) ) {
                setBaseVel(0.1f, 0f, 0.005f, avoidanceModetemp);
            }else{
                setBaseVel(0.01f, 0f, 0.005f, avoidanceModetemp);
            }
            Log.i(TAG, String.format("Go_startLF = true"));
            if(Go_startLF == false)break;
        }
//        Thread_LineFollower = new Thread(Go_LineFollower);
//        Thread_LineFollower.start();
        Log.i(TAG, String.format("New Thread_LineFollower"));
        return e_rtn.Pass;
    }

    public int stopLineFollowerBridge() {
        return stopLineFollower();
    }

    private int stopLineFollower() {
        //TODO LeoCY implement here
        Go_startLF = false;
//        if (Thread_LineFollower != null) {
//            Thread_LineFollower.interrupt();
//            Thread_LineFollower = null;
//            Log.i(TAG, String.format("Thread_LineFollower = null"));
//        }
        Log.i(TAG, String.format("StopLineFollower"));

        setBaseVel(0.0f, 0f, 0, 1);

        return e_rtn.Pass;
    }

    /**
     * Parameter setting or key-in commands w/o defined APIs
     */
    public int sendRawDataBridge(int CmdID, byte[] CmdData) throws RemoteException {
        String str = "";
        for (int i = 0; i < CmdData.length; i++) str += String.format("%d, ", CmdData[i]);
        Log.i(TAG, String.format("sendRawDataBridge: (%d, %d), mCmdData(byte): ", CmdID, CmdData.length) + str);
        return sendCommandDirect(CmdID, CmdData.length, CmdData);
    }

    public int setBaseVelBridge(float vx, float wz, float time, int avoidanceMode) {
        return setBaseVel(vx, wz, time, avoidanceMode);
    }

    /**
     * Ask mcu to do base velocity control within assigned time.
     * This function will not check safety.
     *
     * @param vx            linear velocity (m/s)
     * @param wz            angular velocity (rad/s)
     * @param time          acceleration time (sec)
     * @param avoidanceMode enable/disable obstacle-avoidance
     * @return
     */
    private int setBaseVel(float vx, float wz, float time, int avoidanceMode) {
        if (time < 0.005) time = 0.005f;   // If time = 0.0f, the robot may not stop 2017/03/21
        short[] targetPose = new short[]{(short) (vx * MCU_UNIT_M), (short) (Math.toDegrees(wz) * MCU_UNIT_DEG), (short) (time * MCU_UNIT_MSEC), (short) avoidanceMode};
        Log.i(TAG, String.format("setBaseVel (vx, wz, time) = (%.3f(m/s), %.3f(deg/s), %.3f(s)), AvoidMode = %d", vx, (Math.toDegrees(wz)), time, avoidanceMode));

        return sendCommand(MotionUtil.cmdBytesToHex(e_CmdID.TaskSpaceVelCtrl, targetPose));
    }


    /**
     * Create arrays to put sensor(sensor manager) and status data(robot control manager)
     */
    private static final int receivedSensorDataSize = 50;

    private float[] SensorData = new float[receivedSensorDataSize];
    private int[] StatusData = new int[receivedSensorDataSize];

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
                //TODO implement safety check
//                status = checkSafety();
                if (count >= CounterOfLowerBound &&
                        ((StatusData[e_Status.NeckStatus] & e_Neck.YawBusy) | (StatusData[e_Status.NeckStatus] & e_Neck.PitchBusy)) == 0) {
                    break;    // Finish the neck motion and status
                } else if (!((status <= e_rtn.OT_Neck_Yaw && status > e_rtn.OT_Wheel_L) || (status <= e_rtn.OC_Neck_Yaw && status > e_rtn.OC_Wheel_L) || (status <= e_rtn.OL_Neck_Yaw && status >= e_rtn.OL_Wheel_L))) {
                    status = e_rtn.Pass; //Just return status about neck motors
                }
            }
            count++;
        }
        while (count < CounterOfTimeout && status >= 0 /*&& NeckStopFlag == 0*/ );   // NeckStopFlag added while StopNeck is triggered on 2017/7/13

        if (status > e_rtn.Initial && count >= CounterOfTimeout) {
            Log.i(TAG, String.format("Time out(%d, %d) with NeckStatus: %d, OCP/OLP/OTP = (%d, %d)", count, CounterOfTimeout, StatusData[e_Status.NeckStatus], StatusData[e_Status.CurrentFlag], StatusData[e_Status.TempFlag]));
            status = e_rtn.FailTimeout;
        }
//        else if (NeckStopFlag == 1) {
//            Log.i(TAG, String.format("Terminated by stop command: Stop(motorNo = 5 or 6, stopTime = xxx) "));
//            NeckStopFlag = 0;   // Reset the flag as 0 for the following process.
//        }

        return status;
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
