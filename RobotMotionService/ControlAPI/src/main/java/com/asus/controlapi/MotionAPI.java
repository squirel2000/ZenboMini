package com.asus.controlapi;

import android.content.Context;
import android.os.RemoteException;
import android.util.Log;

import com.asus.android.robot.RobotControlManager;
import com.asus.controlapi.constant.e_CmdID;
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
     * Creates a MotionAPI with the arguments
     *
     * @param context             scene of the app
     * @param robotControlManager communication interface to mcu in order to send command
     */
    public MotionAPI(Context context, RobotControlManager robotControlManager) {
        this.mContext = context;
        this.mRobotControlManager = robotControlManager;
    }

    public int startLineFollowerBridge(float refDistance, float refIntensity, int avoidanceMode) {
        return startLineFollower(refDistance, refIntensity, avoidanceMode);
    }

    private int startLineFollower(float refDistance, float refIntensity, int avoidanceMode) {
        //TODO LeoCY implement here

        return e_rtn.Pass;
    }

    public int stopLineFollowerBridge() {
        return stopLineFollower();
    }

    private int stopLineFollower() {
        //TODO LeoCY implement here

        return e_rtn.Pass;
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
