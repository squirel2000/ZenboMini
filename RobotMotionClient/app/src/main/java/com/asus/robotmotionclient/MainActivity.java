package com.asus.robotmotionclient;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.support.design.widget.TabLayout;
import android.support.v4.app.FragmentPagerAdapter;
import android.support.v4.view.ViewPager;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.Toolbar;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;

import com.asus.android.robot.RobotControlCallback;
import com.asus.android.robot.RobotControlManager;
import com.asus.robotmotionclient.constant.e_Sensor;
//import com.asus.robotmotionservicebeta.IMotionControl;

public class MainActivity extends AppCompatActivity implements SensorEventListener {
    /**
     * Log messages identifier
     */
    private static final String TAG = MainActivity.class.getSimpleName();

//    /**
//     * The connection to the actual service
//     */
//    private Connection mConnection;
//
//    private IMotionControl mService;

    private static final int REQUEST_READ_EXTERNAL_PERMISSION = 1;
    private String[] permissions = new String[]{
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
    };

    private void requestPermission() {
        Log.i(TAG, "requestPermission: ");
        requestPermissions(permissions, REQUEST_READ_EXTERNAL_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String permissions[], int[] grantResults) {
        switch (requestCode) {
            case REQUEST_READ_EXTERNAL_PERMISSION:
                if (grantResults.length != 1 || grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                    Log.i(TAG, "Permission Granted, Now you can save image.");
                } else {
                    Log.i(TAG, "Permission Denied, You cannot save image.");
                }
                break;
            default:
                break;
        }
    }

    /**
     * To register sensor manager and control manager
     */
    private RobotControlManager mRobotControlManager;
    private SensorManager mSensorManager;


    /**
     * A array buffer to store data from sensor manager and control manager
     */
    private static final int receivedSensorDataSize = 50;
    private static float[] SensorData = new float[receivedSensorDataSize];

//    /**
//     * Service die listener
//     */
//    private BinderDieListener mBinderDieListener = new BinderDieListener();
//
//    private class BinderDieListener implements IBinder.DeathRecipient {
//
//        @Override
//        public void binderDied() {
//            mService = null;
//            mConnection = null;
//            Log.d(TAG, "RobotMotionService is dead");
//        }
//    }

//    /**
//     * Service manager binds service
//     */
//    private class Connection implements ServiceConnection {
//
//        @Override
//        public void onServiceConnected(ComponentName name, IBinder service) {
//            try {
//                service.linkToDeath(mBinderDieListener, 0);
//            } catch (RemoteException e) {
//                e.printStackTrace();
//            }
//            mService = IMotionControl.Stub.asInterface(service);
//            Log.i(TAG, "onServiceConnected - Success");
//        }
//
//        @Override
//        public void onServiceDisconnected(ComponentName name) {
//            mService = null;
//            mConnection = null;
//            Log.i(TAG, "onServiceDisconnected - Success");
//        }
//    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestPermission();
        setContentView(R.layout.activity_main);
        findViews();
        mRobotControlManager = (RobotControlManager) getSystemService(Context.ROBOTCONTROL_SERVICE);
        mSensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        mRobotControlManager.registerFeedbackPacketCallback(robotControlCallback);
        initSensorManager();
        sensorManagerRegister();

        Log.i(TAG, "onCreate");
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.menu_control_activity, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        // Handle action bar item clicks here. The action bar will
        // automatically handle clicks on the Home/Up button, so long
        // as you specify a parent activity in AndroidManifest.xml.
        int id = item.getItemId();

        //noinspection SimplifiableIfStatement
        if (id == R.id.action_settings) {
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mRobotControlManager.unregisterFeedbackPacketCallback(robotControlCallback);
        mSensorManager.unregisterListener(this);
        Log.i(TAG, "onDestroy");
    }

    /**
     * The {@link android.support.v4.view.PagerAdapter} that will provide
     * fragments for each of the sections. We use a
     * {@link FragmentPagerAdapter} derivative, which will keep every
     * loaded fragment in memory. If this becomes too memory intensive, it
     * may be best to switch to a
     * {@link android.support.v4.app.FragmentStatePagerAdapter}.
     */
    // Create the adapter that will return a fragment for each of the three primary sections of the activity.
    private int NumOfTabs = 4;
    final TabPagerAdapter mTabPagerAdapter = new TabPagerAdapter(getSupportFragmentManager(), NumOfTabs);//tabLayout.getTabCount()

    /**
     * The {@link ViewPager} that will host the section contents.
     */
    private Toolbar toolbar;
    private TabLayout tabLayout;
    private ViewPager mViewPager;

    private void findViews() {
        toolbar = (Toolbar) findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        tabLayout = (TabLayout) findViewById(R.id.tab_layout);
        tabLayout.addTab(tabLayout.newTab().setText("SENSOR INFO."));
        tabLayout.addTab(tabLayout.newTab().setText("BASIC"));
        tabLayout.addTab(tabLayout.newTab().setText("MODERATE"));
        tabLayout.addTab(tabLayout.newTab().setText("ADVANCE"));
        tabLayout.setTabGravity(TabLayout.GRAVITY_CENTER);
        //tabLayout.setupWithViewPager(mViewPager);
        mViewPager = (ViewPager) findViewById(R.id.container);
        // Set up the ViewPager with the sections adapter.
        mViewPager.setAdapter(mTabPagerAdapter);
        mViewPager.addOnPageChangeListener(new TabLayout.TabLayoutOnPageChangeListener(tabLayout));
        tabLayout.setOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                mViewPager.setCurrentItem(tab.getPosition());
                // figure out which fragment is shown to user
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {

            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {

            }
        });
    }

    public float[] getSensorData() {
        return SensorData;
    }

    public int[] getSensorStatus() {
        return StatusParser.getStatusData();
    }

    public int[] getFirmwareInfo() {
        return StatusParser.getFirmwareInfo();
    }

//    public IMotionControl getService(){
//        return mService;
//    }

    private RobotControlCallback.Stub robotControlCallback = new RobotControlCallback.Stub() {

        @Override
        public void onFeedbackPacket(byte[] buffer) {  // buffer is the original packet including "aa55"
            StatusParser.onStatusChanged(buffer);
        }
    };

    // Sensor manager
    Sensor mSonar, mDropIR, mOdometry, mNeckEncoder, mWheelEncoder, mAvoidTarget;
    Sensor mAccelerometerRaw, mGyroscopeRaw, mMotor, mDockIR, mNeckTrajectory, mWheelTrajectory;

    public void initSensorManager() {
        mDropIR = mSensorManager.getDefaultSensor(Sensor.TYPE_DROP_LASER);
        mSonar = mSensorManager.getDefaultSensor(Sensor.TYPE_SONAR);
        mOdometry = mSensorManager.getDefaultSensor(Sensor.TYPE_ODOMETRY);
        mNeckEncoder = mSensorManager.getDefaultSensor(Sensor.TYPE_NECK_ENCODER);
        mWheelEncoder = mSensorManager.getDefaultSensor(Sensor.TYPE_WHEEL_ENCODER);
        mAvoidTarget = mSensorManager.getDefaultSensor(Sensor.TYPE_AVOID_TARGET);
        mAccelerometerRaw = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_BODY_ACCELEROMETER_RAW);
        mGyroscopeRaw = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_BODY_GYROSCOPE_RAW);
        mMotor = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_MOTOR);
        mDockIR = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_DOCK_IR);
        mNeckTrajectory = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_NECK_TRAJECTORY);
        mWheelTrajectory = mSensorManager.getDefaultSensor(Sensor.TYPE_ROBOT_WHEEL_TRAJECTORY);
    }

    public void sensorManagerRegister() {
        mSensorManager.registerListener(this, mDropIR, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mSonar, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mOdometry, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mNeckEncoder, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mWheelEncoder, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mAvoidTarget, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mAccelerometerRaw, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mGyroscopeRaw, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mMotor, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mDockIR, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mNeckTrajectory, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mWheelTrajectory, SensorManager.SENSOR_DELAY_FASTEST);

    }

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
        } else if (event.sensor.getType() == Sensor.TYPE_WHEEL_ENCODER) {
            SensorData[e_Sensor.LeftWheelEnc] = event.values[0];
            SensorData[e_Sensor.RightWheelEnc] = event.values[1];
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
        } else if (event.sensor.getType() == Sensor.TYPE_AVOID_TARGET) {
            SensorData[e_Sensor.AvoidTarget_X] = event.values[0];
            SensorData[e_Sensor.AvoidTarget_Y] = event.values[1];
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
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {

    }
}
