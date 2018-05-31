package com.asus.robotmotionclient;

import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.RemoteException;
import android.support.v4.app.Fragment;
import android.support.v7.app.AlertDialog;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.asus.robotmotionclient.constant.e_Sensor;
import com.asus.robotmotionclient.constant.e_Status;
import com.asus.robotmotionclient.listener.ServiceConnectListener;
import com.asus.robotmotionservicebeta.IMotionControl;

/**
 * Created by Justin_Liang on 2018/5/29.
 */

public class Vendor_Frag extends Fragment {
    /**
     * Log messages identifier
     */
    private static final String TAG = Moderate_Frag.class.getSimpleName();
    private static String msgs = "";
    private static String commands = "";

    private View mVendorView;

    public Vendor_Frag() {
        // Required empty public constructor
    }

    private Handler mHandlerSensor = new Handler();

    // QTR Test
    private static boolean QTRFlag = false;
    public static int QTRCount;
    private static double rotate_angle = 0.0;
    private static boolean ReadAngleFlagL45 = true;
    private static boolean ReadAngleFlagR45 = true;

    /**
     * To ensure that service has been bound
     */
    private ServiceConnector mServiceConnector;
    private IMotionControl mService;
    private final InternalServiceListener internalServiceListener = new InternalServiceListener();

    private class InternalServiceListener implements ServiceConnectListener {

        @Override
        public void onConnected(IMotionControl motionControl) {
            mService = motionControl;
            msgs = "Service has been connected";
            getActivity().runOnUiThread(updateMSG);
        }

        @Override
        public void onDisConnected() {
            mService = null;
            msgs = "Service has been disconnected";
            getActivity().runOnUiThread(updateMSG);
            new AlertDialog.Builder(getActivity(), R.style.DialogStyle)
                    .setTitle("Service has been disconnected due to some error...")
                    .setMessage("Rebind Service?")
                    .setNegativeButton("Rebind", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            mServiceConnector = ServiceConnector.createServiceConnector(getActivity().getApplicationContext());
                            mServiceConnector.setServiceListener(internalServiceListener);
                        }
                    })
                    .setPositiveButton("Cancel", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            //TODO nothing
                        }
                    }).show();
        }
    }


    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        super.onCreateView(inflater, container, savedInstanceState);
        mVendorView = inflater.inflate(R.layout.vendor_frag, container, false);
        findView();
        setButtonOnClick();
        mServiceConnector = ServiceConnector.createServiceConnector(getActivity().getApplicationContext());
        mServiceConnector.setServiceListener(internalServiceListener);
        mHandlerSensor.postDelayed(SensorRunnable, 1000);
        Log.i(TAG, "onCreateView()");

        return mVendorView;
    }

    /**
     * Note that if user swipe app out, the state of lifecycle is not to be onDestoryView!
     */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mHandlerSensor.removeCallbacks(SensorRunnable); //for Sensor timer
        mServiceConnector.release();
        Log.i(TAG, "onDestroyView()");
    }

    // For updating sensor information every 100 msec
    private static float[] mSensorData;
    private static int[] mStatusData;
    private static boolean sensorUpdateFlag = false;
    private static String SensorInfo;
    private static int countSensorInfo = 0;
    private Runnable SensorRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 20);  // Update rate 20 msec
            if (sensorUpdateFlag) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
                mStatusData = ((MainActivity) getActivity()).getStatusData();

                if (countSensorInfo >= 10) {
                    countSensorInfo = 0;
                    SensorInfo = String.format(" TimeStamp: %.3f(sec), OverCurrent: %d, Drop: %d, Sonar: %d, OverTemp: %d, Neck: %d, Mobile: %d, Docking: %d, Buffer: %d, EVB: %d\n" +
                                    " Task.x: %3.3f(m), y: %3.3f(m), theta: %3.1f(deg), IR_Dist: R45: %.3f(m), R70: %.3f(m), L45: %.3f(m), L70: %.3f(m), B60: %.3f(m), QTR: %d",
                            (float) (mStatusData[e_Status.TimeStamp] * 0.001),
                            mStatusData[e_Status.CurrentFlag], mStatusData[e_Status.DropIRFlag], mStatusData[e_Status.SonarFlag], mStatusData[e_Status.TempFlag], mStatusData[e_Status.NeckStatus], mStatusData[e_Status.BaseStatus], mStatusData[e_Status.DockingStatus], mStatusData[e_Status.NeckBufferFlag], mStatusData[e_Status.ExceedVelBound],
                            mSensorData[e_Sensor.Odometry_X], mSensorData[e_Sensor.Odometry_Y], Math.toDegrees(mSensorData[e_Sensor.Odometry_Theta]),
                            mSensorData[e_Sensor.DropIR_Dist_R45], mSensorData[e_Sensor.DropIR_Dist_R70], mSensorData[e_Sensor.DropIR_Dist_L45], mSensorData[e_Sensor.DropIR_Dist_L70], mSensorData[e_Sensor.DropIR_Dist_B60], QTRCount);
                    mTxtSensorInfo.setText(SensorInfo);
                    displaySonarBar(mSensorData);


                    if ((mStatusData[e_Status.DropIRFlag] & e_Status.DropIR_Flag_L45) > 0) {
                        mImageViewJoker_L45.setVisibility(View.VISIBLE);
                        if (ReadAngleFlagL45) {
                            rotate_angle = Math.toDegrees(mSensorData[e_Sensor.Odometry_Theta]);
                            Log.i(TAG, String.format("rotate_angle1 = %f", rotate_angle));
                            ReadAngleFlagL45 = false;
                        }
                    } else {
                        mImageViewJoker_L45.setVisibility(View.INVISIBLE);
                        ReadAngleFlagL45 = true;
                    }
                    if ((mStatusData[e_Status.DropIRFlag] & e_Status.DropIR_Flag_L70) > 0) {
                        mImageViewJoker_L70.setVisibility(View.VISIBLE);
                    } else {
                        mImageViewJoker_L70.setVisibility(View.INVISIBLE);
                    }
                    if ((mStatusData[e_Status.DropIRFlag] & e_Status.DropIR_Flag_R45) > 0) {
                        mImageViewJoker_R45.setVisibility(View.VISIBLE);
                        if (ReadAngleFlagR45) {
                            rotate_angle = Math.toDegrees(mSensorData[e_Sensor.Odometry_Theta]);
                            Log.i(TAG, String.format("rotate_angle1 = %f", rotate_angle));
                            ReadAngleFlagR45 = false;
                        }
                    } else {
                        mImageViewJoker_R45.setVisibility(View.INVISIBLE);
                        ReadAngleFlagR45 = true;
                    }
                    if ((mStatusData[e_Status.DropIRFlag] & e_Status.DropIR_Flag_R70) > 0) {
                        mImageViewJoker_R70.setVisibility(View.VISIBLE);
                    } else {
                        mImageViewJoker_R70.setVisibility(View.INVISIBLE);
                    }
                    if ((mStatusData[e_Status.DropIRFlag] & e_Status.DropIR_Flag_B60) > 0) {
                        mImageViewJoker_B60.setVisibility(View.VISIBLE);
                    } else {
                        mImageViewJoker_B60.setVisibility(View.INVISIBLE);
                    }
                }


                countSensorInfo++;
            }
        }
    };

    private void displaySonarBar(float[] SensorData) {

        mProgressBar_SonarLeft.setProgress((int) (SensorData[e_Sensor.Sonar_Left] * 100));
        mProgressBar_SonarFL.setProgress((int) (SensorData[e_Sensor.Sonar_FL] * 100));
        mProgressBar_SonarFC.setProgress((int) (SensorData[e_Sensor.Sonar_FC] * 100));
        mProgressBar_SonarFR.setProgress((int) (SensorData[e_Sensor.Sonar_FR] * 100));
        mProgressBar_SonarRight.setProgress((int) (SensorData[e_Sensor.Sonar_Right] * 100));
        mProgressBar_SonarRear.setProgress((int) (SensorData[e_Sensor.Sonar_Rear] * 100));

        mTxtSonarRight.setText(String.format("%.2f (m)", (SensorData[e_Sensor.Sonar_Right])));
        mTxtSonarFR.setText(String.format("%.2f (m)", (SensorData[e_Sensor.Sonar_FR])));
        mTxtSonarFC.setText(String.format("%.2f (m)", (SensorData[e_Sensor.Sonar_FC])));
        mTxtSonarFL.setText(String.format("%.2f (m)", (SensorData[e_Sensor.Sonar_FL])));
        mTxtSonarLeft.setText(String.format("%.2f (m)", (SensorData[e_Sensor.Sonar_Left])));
        mTxtSonarRear.setText(String.format("%.2f (m)", (SensorData[e_Sensor.Sonar_Rear])));
    }

    Runnable updateMSG = new Runnable() {
        @Override
        public void run() {
            if (msgs != null) {
                mTxtStatusUpdate.setText(msgs);
            } else {
                mTxtStatusUpdate.setText("Null message!");
            }
        }
    };

    Runnable updateCommand = new Runnable() {
        @Override
        public void run() {
            if (commands != null) {
                mTxtCommandInfo.setText(commands);
            } else {
                mTxtCommandInfo.setText("Null message!");
            }
        }
    };

    private void MEUMB_Array(int Dir) {   // Dir(Direction): -1: CW ; +1: CCW
        try {
            mService.resetOdometry(0, 0, 0);
            mSensorData = ((MainActivity) getActivity()).getSensorData();
            float UMBWidth = Float.parseFloat(edt_METestDist.getText().toString());
            float[][] PoseArray;
            int ArrayLength = 8;

            for (int index = 0; index < ArrayLength; index++) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
                PoseArray = new float[][]{{UMBWidth, 0, 0, 0},
                        {mSensorData[e_Sensor.Odometry_X], mSensorData[e_Sensor.Odometry_Y], (float) Math.toRadians(Dir * 90), 0},
                        {UMBWidth, Dir * UMBWidth, mSensorData[e_Sensor.Odometry_Theta], 0},
                        {mSensorData[e_Sensor.Odometry_X], mSensorData[e_Sensor.Odometry_Y], (float) Math.toRadians(Dir * 180), 0},
                        {0, Dir * UMBWidth, mSensorData[e_Sensor.Odometry_Theta], 0},
                        {mSensorData[e_Sensor.Odometry_X], mSensorData[e_Sensor.Odometry_Y], (float) Math.toRadians(Dir * 270), 0},
                        {0, 0, mSensorData[e_Sensor.Odometry_Theta], 0},
                        {mSensorData[e_Sensor.Odometry_X], mSensorData[e_Sensor.Odometry_Y], 0, 0}};

                mService.absMoveTo(PoseArray[index][0], PoseArray[index][1], PoseArray[index][2]); // AvoidMode is nonsense for relMoveTo.
            }
        } catch (RemoteException e) {
            e.printStackTrace();
        }
    }

    private View.OnClickListener mBtnMETestCWOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {

                    MEUMB_Array(-1);    // -1: CW
                }
            }).start();
        }
    };

    private View.OnClickListener mBtnMETestCCWOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {

                    MEUMB_Array(1);    // 1: CCW
                }
            }).start();
        }
    };

    private View.OnClickListener mBtnAntiDropQOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        commands = "ANTI-DROPIR TEST";
                        getActivity().runOnUiThread(updateCommand);
                        // Enable the anti-dropping mechanism
                        mService.setBaseMaxVelocity(0.5f);
                        msgs = String.format("Start Anti-Dropping Mechanism: (%.3f, %.3f, %.1f, %.1f) ", 3.0f, 0.0f, 0.0f, 0.0f);
                        getActivity().runOnUiThread(updateMSG);
                        mService.ctrlNeckJoint(0, 1, 0, 1);
                        int result = mService.relMoveTo(3, 0, 0, 0, 0);
                        mService.ctrlNeckJoint(0, 1, (float) Math.toRadians(50), 1);    // Let the head face to the user
                        Log.i(TAG, String.format("DropIR Status = %d", result));
                        msgs = String.format("Anti-DropIR test result: %d", result);
                        getActivity().runOnUiThread(updateMSG);
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private void findView() {
        // Sensor information, callback result and command information
        mTxtStatusUpdate = (TextView) mVendorView.findViewById(R.id.txtStatusUpdate);
        mTxtCommandInfo = (TextView) mVendorView.findViewById(R.id.txtCommandInfo);
        // ME test
        edt_METestDist = (EditText) mVendorView.findViewById(R.id.edt_METestDist);
        mBtnMETestCW = (ImageButton) mVendorView.findViewById(R.id.btnMETestCW);
        mBtnMETestCCW = (ImageButton) mVendorView.findViewById(R.id.btnMETestCCW);
        //QTR
        mBtnAntiDrop_Q = (ImageButton) mVendorView.findViewById(R.id.btnAntiDrop_Q);
    }

    private void setButtonOnClick() {
        // ME
        mBtnMETestCW.setOnClickListener(mBtnMETestCWOnClick);
        mBtnMETestCCW.setOnClickListener(mBtnMETestCCWOnClick);
        mBtnAntiDrop_Q.setOnClickListener(mBtnAntiDropQOnClick);
    }

    private TextView mTxtStatusUpdate, mTxtSensorInfo, mTxtCommandInfo;
    private ProgressBar mProgressBar_SonarLeft, mProgressBar_SonarFL, mProgressBar_SonarFC, mProgressBar_SonarFR, mProgressBar_SonarRight, mProgressBar_SonarRear;
    private ProgressBar mProgressBar_DockIR_R_R, mProgressBar_DockIR_R_C, mProgressBar_DockIR_R_L, mProgressBar_DockIR_C_R, mProgressBar_DockIR_C_C, mProgressBar_DockIR_C_L, mProgressBar_DockIR_L_R, mProgressBar_DockIR_L_C, mProgressBar_DockIR_L_L;
    private TextView mTxtSonarRight, mTxtSonarFR, mTxtSonarFC, mTxtSonarFL, mTxtSonarLeft, mTxtSonarRear;
    // ME Test
    private EditText edt_METestDist;
    private ImageButton mBtnMETestCW, mBtnMETestCCW, mBtnAntiDrop_Q;
    private ImageView mImageViewJoker_L45, mImageViewJoker_L70, mImageViewJoker_R45, mImageViewJoker_R70, mImageViewJoker_B60;
}
