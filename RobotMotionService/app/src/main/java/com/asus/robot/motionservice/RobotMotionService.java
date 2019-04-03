package com.asus.robot.motionservice;

import android.Manifest;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.support.v4.content.ContextCompat;
import android.util.Log;

import com.asus.android.robot.RobotControlCallback;
import com.asus.android.robot.RobotControlManager;
import com.asus.robot.datascience.aidl.IRobotDataScienceServiceCallBack;
import com.asus.robot.datascience.aidl.IRobotDataScienceServiceInterface;
import com.asus.robot.motionservice.aidl.IMotionControl;
import com.asus.robot.motionservice.control.MotionAPI;
import com.asus.robot.motionservice.control.StatusParser;
import com.asus.robot.motionservice.control.constant.e_BumpingStatus;
import com.asus.robot.motionservice.control.constant.e_MotorNo;
import com.asus.robot.motionservice.control.constant.e_Sensor;
import com.asus.robot.motionservice.control.constant.e_rtn;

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
     * The Getter of mMotionAPI
     */
    public MotionAPI getMotionAPI() {
        return mMotionAPI;
    }

    /**
     * Motion Interface Binder for Robot Framework
     */
    private MotionInterfaceBinder motionInterfaceBinder = new MotionInterfaceBinder(this);

    /**
     * Mobile neck remote control
     */
    public static float yawVel = 0, pitchVel = 0;
    public final static int UP = 1, DOWN = 2, LEFT = 3, RIGHT = 4;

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
        public int Stop(int motorNo, float stopTime) throws RemoteException {
            return mMotionAPI.StopBridge(motorNo, stopTime);
        }

        @Override
        public int ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) throws RemoteException {
            return mMotionAPI.ctrlNeckJointBridge(yawAngle, yawTime, pitchAngle, pitchTime);
        }

        @Override
        public int setTaskSpaceVel(float vx, float wz, float time) throws RemoteException {
            return mMotionAPI.setTaskSpaceVelBridge(vx, wz, time, 0);
        }

        @Override
        public int ctrlBaseVel(float vx, float wz, float time, int avoidanceMode) throws RemoteException {
            return mMotionAPI.ctrlBaseVelBridge(vx, wz, time, avoidanceMode);
        }

        @Override
        public int remoteCtrlBase(int dir, int avoidanceMode) throws RemoteException {
            return mMotionAPI.remoteCtrlBaseBridge(dir, avoidanceMode);
        }

        @Override
        public int ctrlNeckVel(float yawVel, float pitchVel) throws RemoteException {
            return mMotionAPI.ctrlNeckVelBridge(yawVel, pitchVel);
        }

        @Override
        public int remoteCtrlNeck(int dir) throws RemoteException {
            Log.i(TAG, String.format("remoteCtrlNeck(dir = %d)", dir));
            float stepYawVel = 0.1745f * 2, stepPitchVel = 0.1745f * 2;
            yawVel = 0;
            pitchVel = 0;
            switch (dir) {
                case UP:
                    pitchVel = stepPitchVel;
                    break;
                case DOWN:
                    pitchVel = -stepPitchVel;
                    break;
                case LEFT:
                    yawVel = stepYawVel;
                    break;
                case RIGHT:
                    yawVel = -stepYawVel;
                    break;
                default:
                    break;
            }
            return mMotionAPI.ctrlNeckVelBridge(yawVel, pitchVel);
        }

        @Override
        public int relMoveTo(float relX, float relY, float relTheta, float time, int AvoidMode) throws RemoteException {
            // block the command that under the tolerance of MCU
            int returnValue = mMotionAPI.blockNonsenseCommand(relX, relY, relTheta, time);
            if (returnValue == e_rtn.BlockCommand)
                return e_rtn.Pass;
            if (returnValue == e_rtn.Pass) {
                if (time == 0) {
                    return mMotionAPI.relMoveToBridge(relX, relY, relTheta, AvoidMode);
                } else {
                    return mMotionAPI.basePosCtrlBridge(relX, relY, relTheta, time, AvoidMode);
                }
            } else return returnValue;
        }

        @Override
        public int adjustTempo(float tempo) throws RemoteException {
            return mMotionAPI.adjustTempoBridge(tempo);
        }

        @Override
        public int controlSpecificAction(int ItemNo, boolean chargingStatus) throws RemoteException {
            return mMotionAPI.controlSpecificActionBridge(ItemNo, chargingStatus);
        }

        @Override
        public int controlSpecificActionStop(boolean CanStop) throws RemoteException {
            return mMotionAPI.controlSpecificActionStopBridge(CanStop);
        }

        public int trackUser(float cvYawAngle, float cvPitchAngle, boolean ACFlag) throws RemoteException {
            return mMotionAPI.trackUserBridge(cvYawAngle, cvPitchAngle, ACFlag);
        }

        @Override
        public int initFollowUser() throws RemoteException {
            return mMotionAPI.initFollowUserBridge();
        }

        @Override
        public int followUser(float cvYawAngle, float cvPitchAngle, float cvRadius, boolean PersonDetectFlag, boolean ACFlag) throws RemoteException {
            return mMotionAPI.followUserBridge(cvYawAngle, cvPitchAngle, cvRadius, PersonDetectFlag, ACFlag);
        }

        @Override
        public int initFollowObject(float Vmax, float Amax) throws RemoteException {
            return mMotionAPI.initFollowObjectBridge(Vmax, Amax);
        }

        @Override
        public int followObject(boolean ACFlag) throws RemoteException {
            return mMotionAPI.followObjectBridge(ACFlag);
        }

        @Override
        public int stopFollowObject() throws RemoteException {
            return mMotionAPI.stopFollowObjectBridge();
        }

        @Override
        public int sendRawData(int cmdID, byte[] cmdData) throws RemoteException {
            return mMotionAPI.sendRawDataBridge(cmdID, cmdData);
        }


        public int setParameters(int CmdID, float[] CmdData) throws RemoteException {
            return 0;
        }

        @Override
        public int setBaseMaxVelocity(float velocityMax) throws RemoteException {
            Log.i(TAG, String.format("setBaseMaxVelocity(%3.3f)", velocityMax));
            float[] CmdData = new float[2];
            CmdData[0] = velocityMax;   // Upper
            CmdData[1] = -velocityMax;   // Lower /* second data is the minimum velocity. it should be negative or smaller maximum velocity */
            mMotionAPI.setMotorVelocityBridge(e_MotorNo.Wheel_L, CmdData);
            return mMotionAPI.setMotorVelocityBridge(e_MotorNo.Wheel_R, CmdData);
        }

        @Override
        public int resetOdometry(float odomX, float odomY, float odomTheta) throws RemoteException {
            return mMotionAPI.setOdometryBridge(new float[]{odomX, odomY, odomTheta});
        }

        @Override
        public int setMotorParameter(int CmdID, int MotorNo, int Type, float[] CmdData) throws RemoteException {
            return mMotionAPI.setMotorParameterBridge(CmdID, (short) MotorNo, (short) Type, CmdData);
        }

        @Override
        public int setMotorVelocity(int MotorNo, float[] CmdData) throws RemoteException {
            return mMotionAPI.setMotorVelocityBridge((short) MotorNo, CmdData);
        }

        @Override
        public int setMotorAcceleration(int MotorNo, float[] CmdData) throws RemoteException {
            return mMotionAPI.setMotorAccelerationBridge((short) MotorNo, CmdData);
        }

        @Override
        public int absMoveTo(float absX, float absY, float absTheta) throws RemoteException {
            return mMotionAPI.absMoveToBridge(absX, absY, absTheta);
        }

        @Override
        public int createDummyCoordinate(boolean DummyCoordinate) throws RemoteException {
            return mMotionAPI.createDummyCoordinateBridge(DummyCoordinate);
        }

        @Override
        public String getVersionNO() throws RemoteException {
            String serviceVerName = "DEFAULT";
            try {
                PackageInfo mPackageInfo = getPackageManager().getPackageInfo(getPackageName(), 0);
                serviceVerName = mPackageInfo.versionName;
                Log.i(TAG, String.format("MotionServiceBeta version Name: %s", serviceVerName));
            } catch (PackageManager.NameNotFoundException e) {
                e.printStackTrace();
            }

            return serviceVerName;
        }

        @Override
        public int startLineFollower(int avoidanceMode) throws RemoteException {
            return mMotionAPI.startLineFollowerBridge(avoidanceMode);
        }

        @Override
        public int stopLineFollower() throws RemoteException {
            return mMotionAPI.stopLineFollowerBridge();
        }

        @Override
        public float calibrationLineFollower(int color) throws RemoteException {
            return mMotionAPI.calLineFollowerBridge(color);
        }

        @Override
        public int enableAntiDropping(byte DropIRNo, boolean mode) throws RemoteException {
            return mMotionAPI.enableAntiDroppingBridge(DropIRNo, mode);
        }
    }

    /**
     * Bind data science service to receive the bumping status
     */
    private IRobotDataScienceServiceInterface robotDataScienceServiceInterface = null;
    private ServiceConnection mConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            Log.i(TAG, String.format("Data Science Service Connected!"));
            robotDataScienceServiceInterface = IRobotDataScienceServiceInterface.Stub.asInterface(service);
            try {
                robotDataScienceServiceInterface.registerCallback(robotDataScienceServiceCallBack);
                robotDataScienceServiceInterface.main("test");

            } catch (RemoteException e) {
                e.printStackTrace();
            }

        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.i(TAG, String.format("Data Science Service Disconnected!"));
        }
    };

    /**
     * Implement callback function to handle the received data
     */
    private IRobotDataScienceServiceCallBack robotDataScienceServiceCallBack = new IRobotDataScienceServiceCallBack.Stub() {
        @Override
        public void reportDetectionStatus(int detectionStatus) throws RemoteException {
            // Log.d(TAG, "Detection Status: " + detectionStatus);
            if (mMotionAPI.getBumpingStatus() == e_BumpingStatus.Nothing)
                mMotionAPI.onCollisionDetected(detectionStatus);
            switch (detectionStatus) {
                case e_BumpingStatus.Trapping:
                    Log.i(TAG, "Detection Status: Trapping!");
                    break;
                case e_BumpingStatus.Bumping:
                    Log.i(TAG, "Detection Status: Bumping!");
                    break;
                case e_BumpingStatus.Nothing:
                    // Log.i(TAG, String.format("Detection Status: Nothing!"));
                    break;
                default:
                    break;
            }
        }
    };

    public void bindDataScienceService() {
        // open data science service
        Intent startIntent = new Intent("android.intent.action.RobotDataScienceService");
        startIntent.setPackage("com.asus.robot.datascience");
        startService(startIntent);
        Log.i(TAG, String.format("open data science service"));

        // bind data science service
        Intent bindIntent = new Intent("android.intent.action.RobotDataScienceService");
        bindIntent.setPackage("com.asus.robot.datascience");
        bindService(bindIntent, mConnection, BIND_AUTO_CREATE);
        Log.i(TAG, String.format("bind data science service"));
    }

    public void unbindDataScienceService() {
        Intent stopIntent = new Intent("android.intent.action.RobotDataScienceService");
        stopIntent.setPackage("com.asus.robot.datascience");
        stopService(stopIntent);
        if (robotDataScienceServiceInterface != null) {
            try {
                robotDataScienceServiceInterface.unregisterCallback(robotDataScienceServiceCallBack);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
        unbindService(mConnection);
        Log.i(TAG, String.format("unbind data science service"));
    }

    /**
     * Check process has permission that reads or writes SD card
     * Permissions can be found in AndroidManifest {@link Manifest}
     */
    private void checkSelfPermission() {
        if (ContextCompat.checkSelfPermission(getApplicationContext(),
                Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            Log.d(TAG, "runService: no permission");
            PermissionReceiver mPermissionReceiver = new PermissionReceiver();
            IntentFilter intentFilter = new IntentFilter();
            intentFilter.addAction("com.asus.robot.motionservice.permission");
            getApplicationContext().registerReceiver(mPermissionReceiver, intentFilter);

            Intent requestActivity = new Intent();
            requestActivity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            requestActivity.setClass(getApplicationContext(), PermissionHelper.class);
            startActivity(requestActivity);
        }
    }

    private class PermissionReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            Bundle bundle = intent.getExtras();
            String str = bundle.getString("PERMISSION");
            if (str != null && str.equals("pass")) {
                Log.i(TAG, "Get permission from user!");
            } else {
                Log.i(TAG, "Fail to get permission from user!");
            }
        }
    }

    public void onCreate() {
        super.onCreate();
        try {
            mRobotControlManager = (RobotControlManager) getSystemService(Context.ROBOTCONTROL_SERVICE);
            mRobotControlManager.registerFeedbackPacketCallback(robotControlCallback);
            mSensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
            this.registerReceiver(this.batteryInfoReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));

            IntentFilter intentFilterKIDNAP = new IntentFilter();
            intentFilterKIDNAP.addAction("android.asus.action.KIDNAP_LIFT_DETECTION");
            intentFilterKIDNAP.addAction("android.asus.action.KIDNAP_DETECTION");
            this.registerReceiver(this.kidnappingInfoReceiver, intentFilterKIDNAP);

            initSensorManager();
            registerSensorManager();
            mMotionAPI = new MotionAPI(this.getApplicationContext(), mRobotControlManager);
            bindDataScienceService();
            checkSelfPermission();

            motionInterfaceBinder.motionUri = Uri.parse(motionInterfaceBinder.MOTION_CONTENT_URI);
            getContentResolver().registerContentObserver(motionInterfaceBinder.motionUri, true, motionInterfaceBinder.motionContentObserver);
        } catch (Exception e) {
            Log.e(TAG, String.format("onCreate catch exception: %s", e.toString()));
        }
        Log.i(TAG, String.format("onCreate..."));
    }

    private BroadcastReceiver batteryInfoReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctxt, Intent intent) {

            String acOrUSB = "";
            int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            int voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);

            switch (plugged) {
                case BatteryManager.BATTERY_PLUGGED_AC:
                    acOrUSB = "AC";
                    motionInterfaceBinder.ACFlag = true;
                    break;
                case BatteryManager.BATTERY_PLUGGED_USB:
                    acOrUSB = "USB";
                    motionInterfaceBinder.ACFlag = false;
                    break;
                default:
                    acOrUSB = "None";
                    motionInterfaceBinder.ACFlag = false;
                    break;
            }

            Log.i(TAG, String.format("Battery status: %s %b, voltage: %d", acOrUSB, motionInterfaceBinder.ACFlag, voltage));
        }
    };

    private BroadcastReceiver kidnappingInfoReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctxt, Intent intent) {

            String kidnappingDetectionServiceAction = intent.getAction();
            Log.i(TAG, String.format("kidnappingInfoReceiver: %s,", kidnappingDetectionServiceAction));

            if (kidnappingDetectionServiceAction.compareTo("android.asus.action.KIDNAP_LIFT_DETECTION") == 0) {
                Log.i(TAG, String.format("kidnappingInfoReceiver: Lift up Zenbo from the floor"));
                motionInterfaceBinder.KidnappingFlag = true;
                try {

                    if (true == motionInterfaceBinder.PerformPredefinedActionFlag) {

                        getMotionAPI().controlSpecificActionStopBridge(true);

                    } else {

                        if (true == motionInterfaceBinder.FollowObjectFlag) {

                            Log.i(TAG, String.format("kidnappingInfoReceiver: stopFollowObjectBridge()"));
                            getMotionAPI().stopFollowObjectBridge();

                        } else if (true == motionInterfaceBinder.StartLineFollowerFlag) {

                            Log.i(TAG, String.format("kidnappingInfoReceiver: stopLineFollowerBridge()"));
                            getMotionAPI().stopLineFollowerBridge();

                        } else {

                            Log.i(TAG, String.format("kidnappingInfoReceiver: StopBridge(int motorNo, float stopTime)"));
                            getMotionAPI().StopBridge(e_MotorNo.AllNeck, (float) 0.2);
                            getMotionAPI().StopBridge(e_MotorNo.AllWheel, (float) 0.2);

                        }

                    }

                } catch (RemoteException e) {
                    Log.i(TAG, "RemoteException");
                }

                motionInterfaceBinder.updateBaseWheelStatusInDB(true);
            }

            if (kidnappingDetectionServiceAction.compareTo("android.asus.action.KIDNAP_DETECTION") == 0) {
                Log.i(TAG, String.format("kidnappingInfoReceiver: Put down Zenbo on the floor"));
                motionInterfaceBinder.KidnappingFlag = false;
            }

        }
    };


    @Override
    public void onDestroy() {
        super.onDestroy();
        mRobotControlManager.unregisterFeedbackPacketCallback(robotControlCallback);
        this.unregisterReceiver(this.batteryInfoReceiver);
        this.unregisterReceiver(this.kidnappingInfoReceiver);
        mSensorManager.unregisterListener(this);
        unbindDataScienceService();
        getContentResolver().unregisterContentObserver(motionInterfaceBinder.motionContentObserver);
        Log.i(TAG, String.format("onDestroy..."));

    }

    @Override
    public IBinder onBind(Intent intent) {
        try {
            if (intent.getAction().equals("com.asus.robot.motionservice.RobotMotionService")) {
                return mBinder;
            } else if (intent.getAction().equals("android.intent.action.MotionService")) {
                return motionInterfaceBinder;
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

    /**
     * The Getter of SensorData
     */
    public float[] getSensorData() {
        return SensorData;
    }

    /**
     * The Getter of StatusData
     */
    public int[] getStatusData() {
        return StatusData;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_DROP_LASER) {
            SensorData[e_Sensor.DropIR_Dist_R60] = event.values[0];    // Distance of the drop IR
            SensorData[e_Sensor.DropIR_Dist_L60] = event.values[1];
            SensorData[e_Sensor.DropIR_Dist_C60] = event.values[2];
            SensorData[e_Sensor.DropIR_Rate_R60] = event.values[3];
            SensorData[e_Sensor.DropIR_Rate_L60] = event.values[4];
            SensorData[e_Sensor.DropIR_Rate_C60] = event.values[5];     // Reflection rate of the drop IR (mcps)
        } else if (event.sensor.getType() == Sensor.TYPE_SONAR) {
            SensorData[e_Sensor.Sonar_FR] = event.values[0];
            SensorData[e_Sensor.Sonar_FL] = event.values[1];
            SensorData[e_Sensor.Sonar_FC] = event.values[2];    // The original unit is meter.
        } else if (event.sensor.getType() == Sensor.TYPE_WHEEL_ENCODER) {  // Wheel position in degree
            SensorData[e_Sensor.LeftWheelEnc] = event.values[0];
            SensorData[e_Sensor.RightWheelEnc] = event.values[1];
        } else if (event.sensor.getType() == Sensor.TYPE_NECK_ENCODER) {   // Neck position in degree
            SensorData[e_Sensor.NeckPitchEnc] = event.values[0];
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
            SensorData[e_Sensor.MotorCurrent_Pitch] = event.values[0];
            SensorData[e_Sensor.MotorCurrent_LeftWheel] = event.values[1];
            SensorData[e_Sensor.MotorCurrent_RightWheel] = event.values[2];
            SensorData[e_Sensor.MotorPWM_Pitch] = event.values[3];
            SensorData[e_Sensor.MotorPWM_LeftWheel] = event.values[4];
            SensorData[e_Sensor.MotorPWM_RightWheel] = event.values[5];
        } else if (event.sensor.getType() == Sensor.TYPE_ROBOT_NECK_TRAJECTORY) {   // Ref. trajectory of yaw and pitch in rad
            SensorData[e_Sensor.RefTraj_Pitch] = event.values[0];
        } else if (event.sensor.getType() == Sensor.TYPE_ROBOT_WHEEL_TRAJECTORY) {
            SensorData[e_Sensor.RefSpeed_LeftWheel] = event.values[0];              // Ref. speed of wheels in m/s
            SensorData[e_Sensor.RefSpeed_RightWheel] = event.values[1];
        } else if (event.sensor.getType() == Sensor.TYPE_ROBOT_COLOR) {
            SensorData[e_Sensor.Color_CR] = event.values[0];
            SensorData[e_Sensor.Color_CG] = event.values[1];
            SensorData[e_Sensor.Color_CB] = event.values[2];
            SensorData[e_Sensor.Color_LR] = event.values[3];
            SensorData[e_Sensor.Color_LG] = event.values[4];
            SensorData[e_Sensor.Color_LB] = event.values[5];
            SensorData[e_Sensor.Color_RR] = event.values[6];
            SensorData[e_Sensor.Color_RG] = event.values[7];
            SensorData[e_Sensor.Color_RB] = event.values[8];
            mMotionAPI.onColorSensorChanged();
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
    Sensor mSonar, mDropIR, mOdometry, mNeckEncoder, mWheelEncoder, mColor;
    Sensor mAccelerometerRaw, mGyroscopeRaw, mMotor, mNeckTrajectory, mWheelTrajectory;

    public void initSensorManager() {
        mDropIR = mSensorManager.getDefaultSensor(Sensor.TYPE_DROP_LASER);
        mSonar = mSensorManager.getDefaultSensor(Sensor.TYPE_SONAR);
        mOdometry = mSensorManager.getDefaultSensor(Sensor.TYPE_ODOMETRY);
        mNeckEncoder = mSensorManager.getDefaultSensor(Sensor.TYPE_NECK_ENCODER);
        mWheelEncoder = mSensorManager.getDefaultSensor(Sensor.TYPE_WHEEL_ENCODER);
        mAccelerometerRaw = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_BODY_ACCELEROMETER_RAW);
        mGyroscopeRaw = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_BODY_GYROSCOPE_RAW);
        mMotor = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_MOTOR);
        mNeckTrajectory = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_NECK_TRAJECTORY);
        mWheelTrajectory = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_WHEEL_TRAJECTORY);
        mColor = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_COLOR);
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
        mSensorManager.registerListener(this, mNeckTrajectory, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mWheelTrajectory, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mColor, SensorManager.SENSOR_DELAY_FASTEST);
    }
}
