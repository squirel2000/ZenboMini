package com.asus.robotmotionservicebeta;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.IBinder;
import android.os.RemoteException;
import android.support.annotation.Nullable;
import android.util.Log;

import com.asus.android.robot.RobotControlCallback;
import com.asus.android.robot.RobotControlManager;
import com.asus.controlapi.MotionAPI;
import com.asus.controlapi.StatusParser;
import com.asus.controlapi.constant.e_Sensor;

import java.lang.ref.WeakReference;

/**
 * Created by Justin_Liang on 2018/5/8.
 */

public class RobotMotionService extends Service implements SensorEventListener {
    /**
     * Log messages identifier
     */
    private final static String TAG = RobotMotionService.class.getSimpleName();

    /**
     * Objects of SensorManager and RobotControlManager
     * To get sensor data and send command to mcu
     */
    private RobotControlManager mRobotControlManager;
    private SensorManager mSensorManager;

    /**
     * Object which is in charge of motion control
     */
    private MotionAPI mMotionAPI;

    /**
     * Binder of the RobotMotionService service
     */
    private RobotMotionServiceBinder mBinder = new RobotMotionServiceBinder(this);

    private final class RobotMotionServiceBinder extends IMotionControl.Stub {
        private final WeakReference<RobotMotionService> mServiceRef;

        public RobotMotionServiceBinder(RobotMotionService service) {
            mServiceRef = new WeakReference<RobotMotionService>(service);
        }

        public void clearReference() {
            mServiceRef.clear();
        }

        @Override
        public int ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) throws RemoteException {
            return mMotionAPI.ctrlNeckJointBridge(yawAngle, yawTime, pitchAngle, pitchTime);
        }

        @Override
        public int setBaseVel(float vx, float wz, float time, int avoidanceMode) throws RemoteException {
            return mMotionAPI.setBaseVelBridge(vx, wz, time, avoidanceMode);
        }

        @Override
        public int ctrlBaseVel(float vx, float wz, int avoidanceMode) throws RemoteException {
            return 0;
        }

        @Override
        public int remoteCtrlBase(int dir, int avoidanceMode) throws RemoteException {
            return 0;
        }

        @Override
        public int sendRawData(int cmdID, byte[] cmdData) throws RemoteException {
            return mMotionAPI.sendRawDataBridge(cmdID, cmdData);
        }

        @Override
        public float calibrationLineFollower(int color, float refIntensity, int avoidanceMode) {
            return mMotionAPI.calLineFollowerBridge(color, refIntensity, avoidanceMode);
        }

        @Override
        public float initLineFollower(int color, float refIntensity, int avoidanceMode) throws RemoteException {
            return mMotionAPI.initLineFollowerBridge(color, refIntensity, avoidanceMode);
        }

        @Override
        public int startLineFollower(float refDistance, float refIntensity, int avoidanceMode) throws RemoteException {
            return mMotionAPI.startLineFollowerBridge(refDistance, refIntensity, avoidanceMode);
        }

        @Override
        public int stopLineFollower() throws RemoteException {
            return mMotionAPI.stopLineFollowerBridge();
        }
    }

    public void onCreate() {
        super.onCreate();
        try {
            mRobotControlManager = (RobotControlManager) getSystemService(Context.ROBOTCONTROL_SERVICE);
            mRobotControlManager.registerFeedbackPacketCallback(robotControlCallback);
            mSensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
            initSensorManager();
            registerSensorManager();
            mMotionAPI = new MotionAPI(this.getApplicationContext(), mRobotControlManager);
        } catch (Exception e) {
            Log.e(TAG, String.format("onCreate catch exception: %s", e.toString()));
        }
        Log.i(TAG, String.format("onCreate..."));
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mRobotControlManager.unregisterFeedbackPacketCallback(robotControlCallback);
        mSensorManager.unregisterListener(this);
        Log.i(TAG, String.format("onDestroy..."));

    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        try {
            if (intent.getAction().equals("com.asus.robotmotionservicebeta.RobotMotionService")) {
                return mBinder;
            } else if (intent.getAction().equals("android.intent.action.MotionControl")) {
                //TODO For official release motion interface, return another binder
                return mBinder;
            } else {
                return null;
            }
        } catch (Exception e) {
            Log.e(TAG, String.format("onBind catch exception: %s", e.toString()));
            return null;
        }
    }

    @Override
    public boolean onUnbind(Intent intent) {
        return super.onUnbind(intent);
    }

    /**
     * Create arrays to put sensor(sensor manager) and status data(robot control manager)
     */
    private static final int receivedSensorDataSize = 50;

    private float[] SensorData = new float[receivedSensorDataSize];
    private int[] StatusData = new int[receivedSensorDataSize];
    //TODO implement in future if necessary
//    private int[] FirmwareData = new int[receivedSensorDataSize];

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_DROP_LASER) {
            SensorData[e_Sensor.DropIR_Dist_B60] = event.values[0];    // Distance of the drop IR
            SensorData[e_Sensor.DropIR_Dist_R70] = event.values[1];
            SensorData[e_Sensor.DropIR_Dist_R45] = event.values[2];
            SensorData[e_Sensor.DropIR_Dist_L70] = event.values[3];
            SensorData[e_Sensor.DropIR_Dist_L45] = event.values[4];
            SensorData[e_Sensor.DropIR_Rate_B60] = event.values[5];     // Reflection rate of the drop IR (mcps)
            SensorData[e_Sensor.DropIR_Rate_R70] = event.values[6];
            SensorData[e_Sensor.DropIR_Rate_R45] = event.values[7];
            SensorData[e_Sensor.DropIR_Rate_L70] = event.values[8];
            SensorData[e_Sensor.DropIR_Rate_L45] = event.values[9];
        } else if (event.sensor.getType() == Sensor.TYPE_SONAR) {
            SensorData[e_Sensor.Sonar_FC] = event.values[5];    // The original unit is meter.
            SensorData[e_Sensor.Sonar_FL] = event.values[4];
            SensorData[e_Sensor.Sonar_FR] = event.values[3];
            SensorData[e_Sensor.Sonar_Rear] = event.values[2];
            SensorData[e_Sensor.Sonar_Left] = event.values[1];
            SensorData[e_Sensor.Sonar_Right] = event.values[0];
        } else if (event.sensor.getType() == Sensor.TYPE_WHEEL_ENCODER) {  // Wheel position in degree
            SensorData[e_Sensor.LeftWheelEnc] = event.values[0];
            SensorData[e_Sensor.RightWheelEnc] = event.values[1];
        } else if (event.sensor.getType() == Sensor.TYPE_NECK_ENCODER) {   // Neck position in degree
            SensorData[e_Sensor.NeckYawEnc] = event.values[0];
            SensorData[e_Sensor.NeckPitchEnc] = event.values[1];
        } else if (event.sensor.getType() == Sensor.TYPE_ODOMETRY) {
            SensorData[e_Sensor.Odometry_X] = event.values[0];
            SensorData[e_Sensor.Odometry_Y] = event.values[1];
            SensorData[e_Sensor.Odometry_Theta] = event.values[2];  // radians
        } else if (event.sensor.getType() == Sensor.TYPE_ROBOT_BODY_ACCELEROMETER_RAW) {
            SensorData[e_Sensor.AccelBody_X] = event.values[0];                     // Accelerometer in m/s^2
            SensorData[e_Sensor.AccelBody_Y] = event.values[1];
            SensorData[e_Sensor.AccelBody_Z] = event.values[2];
        } else if (event.sensor.getType() == Sensor.TYPE_ROBOT_BODY_GYROSCOPE_RAW) {
            SensorData[e_Sensor.GyroBody_X] = event.values[0];                      // Gyroscope in rad/s
            SensorData[e_Sensor.GyroBody_Y] = event.values[1];
            SensorData[e_Sensor.GyroBody_Z] = event.values[2];
        } else if (event.sensor.getType() == Sensor.TYPE_ROBOT_MOTOR) {
            SensorData[e_Sensor.MotorCurrent_Yaw] = event.values[0];
            SensorData[e_Sensor.MotorCurrent_Pitch] = event.values[1];
            SensorData[e_Sensor.MotorCurrent_LeftWheel] = event.values[2];
            SensorData[e_Sensor.MotorCurrent_RightWheel] = event.values[3];
            SensorData[e_Sensor.MotorPWM_Yaw] = event.values[4];
            SensorData[e_Sensor.MotorPWM_Pitch] = event.values[5];
            SensorData[e_Sensor.MotorPWM_LeftWheel] = event.values[6];
            SensorData[e_Sensor.MotorPWM_RightWheel] = event.values[7];
        } else if (event.sensor.getType() == Sensor.TYPE_ROBOT_DOCK_IR) {
            SensorData[e_Sensor.DockIR_Right] = event.values[0];
            SensorData[e_Sensor.DockIR_Center] = event.values[1];
            SensorData[e_Sensor.DockIR_Left] = event.values[2];
        } else if (event.sensor.getType() == Sensor.TYPE_ROBOT_NECK_TRAJECTORY) {   // Ref. trajectory of yaw and pitch in rad
            SensorData[e_Sensor.RefTraj_Yaw] = event.values[0];
            SensorData[e_Sensor.RefTraj_Pitch] = event.values[1];
        } else if (event.sensor.getType() == Sensor.TYPE_ROBOT_WHEEL_TRAJECTORY) {
            SensorData[e_Sensor.RefSpeed_LeftWheel] = event.values[0];              // Ref. speed of wheels in m/s
            SensorData[e_Sensor.RefSpeed_RightWheel] = event.values[1];
        }
        mMotionAPI.onSensorChanged(SensorData);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {

    }

    private RobotControlCallback.Stub robotControlCallback = new RobotControlCallback.Stub() {

        @Override
        public void onFeedbackPacket(byte[] buffer) {  // buffer is the original packet including "aa55"
            StatusParser.onStatusChanged(buffer);
            StatusData = StatusParser.getStatusData();
            mMotionAPI.onStatusChanged(StatusData);
        }
    };

    // Initialize Sensor Manager
    // Sensors
    Sensor mSonar, mDropIR, mOdometry, mNeckEncoder, mWheelEncoder;
    Sensor mAccelerometerRaw, mGyroscopeRaw, mMotor, mDockIR, mNeckTrajectory, mWheelTrajectory;

    public void initSensorManager() {
        mDropIR = mSensorManager.getDefaultSensor(Sensor.TYPE_DROP_LASER);
        mSonar = mSensorManager.getDefaultSensor(Sensor.TYPE_SONAR);
        mOdometry = mSensorManager.getDefaultSensor(Sensor.TYPE_ODOMETRY);
        mNeckEncoder = mSensorManager.getDefaultSensor(Sensor.TYPE_NECK_ENCODER);
        mWheelEncoder = mSensorManager.getDefaultSensor(Sensor.TYPE_WHEEL_ENCODER);
        mAccelerometerRaw = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_BODY_ACCELEROMETER_RAW);
        mGyroscopeRaw = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_BODY_GYROSCOPE_RAW);
        mMotor = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_MOTOR);
        mDockIR = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_DOCK_IR);
        mNeckTrajectory = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_NECK_TRAJECTORY);
        mWheelTrajectory = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_WHEEL_TRAJECTORY);
    }

    // Register Sensor Manager
    public void registerSensorManager() {
        mSensorManager.registerListener(this, mSonar, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mDropIR, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mOdometry, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mNeckEncoder, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mWheelEncoder, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mAccelerometerRaw, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mGyroscopeRaw, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mMotor, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mDockIR, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mNeckTrajectory, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mWheelTrajectory, SensorManager.SENSOR_DELAY_FASTEST);
    }
}
