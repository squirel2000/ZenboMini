package com.asus.robotmotionclient;

import android.Manifest;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.support.design.widget.TabLayout;
import android.support.v4.app.Fragment;
import android.support.v4.app.FragmentPagerAdapter;
import android.support.v4.view.ViewPager;
import android.support.v7.app.AlertDialog;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.Toolbar;
import android.util.Log;
import android.view.InputDevice;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.animation.AnimationUtils;
import android.widget.Toast;

import com.asus.android.robot.RobotControlCallback;
import com.asus.android.robot.RobotControlManager;
import com.asus.robotmotionclient.constant.e_Sensor;

import java.util.ArrayList;

public class MainActivity extends AppCompatActivity implements SensorEventListener {
    /**
     * Log messages identifier
     */
    private static final String TAG = MainActivity.class.getSimpleName();
    private static final String SERVICE_PACKAGE = "com.asus.robot.motionservice";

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

    /**
     * Store devices if them are detected
     */
    private ArrayList gamePadDeviceIDs = new ArrayList();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        requestPermission();
        setContentView(R.layout.activity_main);
        findViews();
        mRobotControlManager = (RobotControlManager) getSystemService(Context.ROBOTCONTROL_SERVICE);
        mSensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        mRobotControlManager.registerFeedbackPacketCallback(robotControlCallback);
        initSensorManager();
        sensorManagerRegister();
        ensureConnectToGamePadDialog();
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
        try {
            if (id == R.id.serviceVersionName) {
                PackageInfo mPackageInfo = this.getPackageManager().getPackageInfo(SERVICE_PACKAGE, PackageManager.GET_CONFIGURATIONS);
                Toast.makeText(getApplicationContext(), mPackageInfo.versionName, Toast.LENGTH_SHORT).show();
            }
            if (id == R.id.clientVersionName) {
                PackageInfo mPackageInfo = this.getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_CONFIGURATIONS);
                Toast.makeText(getApplicationContext(), mPackageInfo.versionName, Toast.LENGTH_SHORT).show();
            }
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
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
    private int NumOfTabs = 7;
    final TabPagerAdapter mTabPagerAdapter = new TabPagerAdapter(getSupportFragmentManager(), NumOfTabs);//tabLayout.getTabCount()
    private Fragment mCurrentFragment;

    /**
     * The {@link ViewPager} that will host the section contents.
     */
    private Toolbar toolbar;
    private TabLayout tabLayout;
    private ViewPager mViewPager;

    private void findViews() {
        toolbar = (Toolbar) findViewById(R.id.toolbar);
        toolbar.startAnimation(AnimationUtils.loadAnimation(getApplicationContext(), R.anim.anim_alpha));
        setSupportActionBar(toolbar);

        tabLayout = (TabLayout) findViewById(R.id.tab_layout);
        tabLayout.addTab(tabLayout.newTab().setText("SENSOR INFO."));
        tabLayout.addTab(tabLayout.newTab().setText("BASIC"));
        tabLayout.addTab(tabLayout.newTab().setText("MODERATE"));
        tabLayout.addTab(tabLayout.newTab().setText("ADVANCE"));
        tabLayout.addTab(tabLayout.newTab().setText("VENDOR"));
        tabLayout.addTab(tabLayout.newTab().setText("CALIBRATION"));
        tabLayout.addTab(tabLayout.newTab().setText("SETTING"));
        tabLayout.setTabGravity(TabLayout.GRAVITY_CENTER);
        tabLayout.startAnimation(AnimationUtils.loadAnimation(getApplicationContext(), R.anim.anim_alpha));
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
                mCurrentFragment = mTabPagerAdapter.getItem(tab.getPosition());
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {

            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {

            }
        });
    }

    public ArrayList getGameControllerIds() {
        ArrayList gameControllerDeviceIds = new ArrayList();
        int[] deviceIds = InputDevice.getDeviceIds();
        for (int deviceId : deviceIds) {
            InputDevice dev = InputDevice.getDevice(deviceId);
            int sources = dev.getSources();

            // Verify that the device has game pad buttons, control sticks, or both.
            if (((sources & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD)
                    || ((sources & InputDevice.SOURCE_JOYSTICK)
                    == InputDevice.SOURCE_JOYSTICK)) {
                // This device is a game controller. Store its device ID.
                if (!gameControllerDeviceIds.contains(deviceId)) {
                    gameControllerDeviceIds.add(deviceId);
                    Log.i(TAG, String.format("GamePad device ID: %d", deviceId));
                }
            }
        }
        return gameControllerDeviceIds;
    }

    private void ensureConnectToGamePadDialog() {
        if (gamePadDeviceIDs != null) return;

        AlertDialog.Builder gamePadDialog = new AlertDialog.Builder(this, R.style.GamePadStyle);
        gamePadDialog.setTitle("Ensure game pad has been connected to this device if you want to control");
        gamePadDialog.setPositiveButton("Yes", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                gamePadDeviceIDs = getGameControllerIds();
            }
        });
        gamePadDialog.setNegativeButton("No", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                gamePadDeviceIDs = null;
            }
        });
        gamePadDialog.show();
    }

    @Override
    public boolean onGenericMotionEvent(MotionEvent event) {
        if (gamePadDeviceIDs == null) return false;
        if (mCurrentFragment instanceof Basic_Frag) {
            return Basic_Frag.onGenericMotionEvent(event);
        }
        return false;
    }

    public float[] getSensorData() {
        return SensorData;
    }

    public int[] getStatusData() {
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

    public void sensorManagerRegister() {
        mSensorManager.registerListener(this, mDropIR, SensorManager.SENSOR_DELAY_FASTEST);
        mSensorManager.registerListener(this, mSonar, SensorManager.SENSOR_DELAY_FASTEST);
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
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {

    }
}
