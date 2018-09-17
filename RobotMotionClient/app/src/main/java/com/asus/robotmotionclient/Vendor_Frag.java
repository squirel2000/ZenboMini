package com.asus.robotmotionclient;

import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.os.Bundle;
import android.os.Handler;
import android.os.RemoteException;
import android.support.v4.app.Fragment;
import android.support.v7.app.AlertDialog;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.asus.robot.motionservice.aidl.IMotionControl;
import com.asus.robotmotionclient.constant.e_MotorNo;
import com.asus.robotmotionclient.constant.e_Sensor;
import com.asus.robotmotionclient.constant.e_Status;
import com.asus.robotmotionclient.listener.ServiceConnectListener;

/**
 * Created by Justin_Liang on 2018/5/29.
 */

public class Vendor_Frag extends Fragment {
    /**
     * Log messages identifier
     */
    private static final String TAG = Vendor_Frag.class.getSimpleName();
    private static String msgs = "", msgs_QTRNeck = "", msgs_QTRBase = "";
    ;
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
    private static boolean sensorUpdateFlag = true;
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
                    SensorInfo = String.format(" TimeStamp: %.3f(sec), OverCurrent: %d, Drop: %d/%d, Sonar: %d, OverTemp: %d, Neck: %d, Mobile: %d, Docking: %d, Buffer: %d, EVB: %d\n" +
                                    " Task.x: %3.3f(m), y: %3.3f(m), theta: %3.1f(deg), IR_Dist: L60: %.3f(m), C60: %.3f(m), R60: %.3f(m)",
                            (float) (mStatusData[e_Status.TimeStamp] * 0.001),
                            mStatusData[e_Status.CurrentFlag], mStatusData[e_Status.DropIRFlag], mStatusData[e_Status.DropIRFlagSensorLevel], mStatusData[e_Status.SonarFlag], mStatusData[e_Status.TempFlag], mStatusData[e_Status.NeckStatus], mStatusData[e_Status.BaseStatus], mStatusData[e_Status.DockingStatus], mStatusData[e_Status.NeckBufferFlag], mStatusData[e_Status.ExceedVelBound],
                            mSensorData[e_Sensor.Odometry_X], mSensorData[e_Sensor.Odometry_Y], Math.toDegrees(mSensorData[e_Sensor.Odometry_Theta]),
                            mSensorData[e_Sensor.DropIR_Dist_L60], mSensorData[e_Sensor.DropIR_Dist_C60], mSensorData[e_Sensor.DropIR_Dist_R60]);
//                    mTxtSensorInfo.setText(SensorInfo);
                    displaySonarBar(mSensorData);


                    if ((mStatusData[e_Status.DropIRFlagSensorLevel] & e_Status.DropIR_Flag_L60) > 0) {
                        mImageViewJoker_L60.setVisibility(View.VISIBLE);
                        if (ReadAngleFlagL45) {
                            rotate_angle = Math.toDegrees(mSensorData[e_Sensor.Odometry_Theta]);
                            Log.i(TAG, String.format("rotate_angle1 = %f", rotate_angle));
                            ReadAngleFlagL45 = false;
                        }
                    } else {
                        mImageViewJoker_L60.setVisibility(View.INVISIBLE);
                        ReadAngleFlagL45 = true;
                    }
                    if ((mStatusData[e_Status.DropIRFlagSensorLevel] & e_Status.DropIR_Flag_C60) > 0) {
                        mImageViewJoker_C60.setVisibility(View.VISIBLE);
                    } else {
                        mImageViewJoker_C60.setVisibility(View.INVISIBLE);
                    }
                    if ((mStatusData[e_Status.DropIRFlagSensorLevel] & e_Status.DropIR_Flag_R60) > 0) {
                        mImageViewJoker_R60.setVisibility(View.VISIBLE);
                        if (ReadAngleFlagR45) {
                            rotate_angle = Math.toDegrees(mSensorData[e_Sensor.Odometry_Theta]);
                            Log.i(TAG, String.format("rotate_angle1 = %f", rotate_angle));
                            ReadAngleFlagR45 = false;
                        }
                    } else {
                        mImageViewJoker_R60.setVisibility(View.INVISIBLE);
                        ReadAngleFlagR45 = true;
                    }
                }

                countSensorInfo++;
            }
        }
    };

    private void displaySonarBar(float[] SensorData) {
        ProgressBar[] mProgressBar = new ProgressBar[]{mProgressBar_SonarFL, mProgressBar_SonarFC, mProgressBar_SonarFR};
        TextView[] mTextSonar = new TextView[]{mTxtSonarFL, mTxtSonarFC, mTxtSonarFR};

        for (int i = 0; i < 3; i++) {
            mTextSonar[i].setText(String.format("%.2f (m)", (SensorData[e_Sensor.Sonar_FL + i])));
            mTextSonar[i].setGravity(Gravity.CENTER_HORIZONTAL);
            mProgressBar[i].setProgress((int) (SensorData[e_Sensor.Sonar_FL + i] * 100));

            if (SensorData[e_Sensor.Sonar_FL + i] <= 0.35)
                mProgressBar[i].getProgressDrawable().setColorFilter(Color.RED, PorterDuff.Mode.SRC_IN);
            else if (SensorData[e_Sensor.Sonar_FL + i] > 0.60)
                mProgressBar[i].getProgressDrawable().setColorFilter(Color.LTGRAY, PorterDuff.Mode.SRC_IN);
            else
                mProgressBar[i].getProgressDrawable().setColorFilter(Color.GREEN, PorterDuff.Mode.SRC_IN);
        }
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


    // QTR Test

    private View.OnClickListener mBtnQTRStopOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {

            new Thread(new Runnable() {
                @Override
                public void run() {
                    QTRFlag = sensorUpdateFlag = false;
                    float iStopTime = 1.0f;
                    try {
                        mService.Stop(e_MotorNo.AllWheel, iStopTime);
                        mService.ctrlNeckJoint(0, iStopTime, (float) Math.toRadians(40), iStopTime);
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();

        }
    };

    private View.OnClickListener mBtnQTRTestOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            QTRNeckProcess();
            QTRBaseProcess();
        }
    };

    private void QTRNeckProcess() {
        // QTR for neck joints
        new Thread(new Runnable() {
            @Override
            public void run() {
                QTRFlag = true;
                int QTRNeckCount = 0;
                int QTRCycle = Integer.parseInt(mEdt_QTRNeckCycle.getText().toString());
                float[] NeckArray = {(float) Math.toRadians(Float.parseFloat(mEdt_QTRPitch0.getText().toString())),
                        (float) Math.toRadians(Float.parseFloat(mEdt_QTRPitch1.getText().toString()))};
                float QTRNecktime = Float.parseFloat(mEdt_QTRNeckTime.getText().toString());

                try {
                    while (QTRFlag && mCB_NeckCheck.isChecked() && QTRNeckCount < QTRCycle) {
                        int i = 0;
                        while (i < NeckArray.length && QTRFlag) {
                            msgs_QTRNeck = String.format("(%d) NeckJoint = (%.1f, %.1f)", QTRNeckCount, Math.toDegrees(NeckArray[i % NeckArray.length]), QTRNecktime);
                            msgs = msgs_QTRNeck + " ; " + msgs_QTRBase;
                            getActivity().runOnUiThread(updateMSG);
                            mService.ctrlNeckJoint(0, QTRNecktime, NeckArray[i % NeckArray.length], QTRNecktime);
                            i++;
                        }
                        QTRNeckCount++;
                    }
                    mService.ctrlNeckJoint(0, 2.0f, (float) Math.toRadians(40), 2.0f);     // Return back to the original direction
                } catch (RemoteException e) {
                    msgs = "NeckOnClick " + "RemoteException : " + e.toString();
                    getActivity().runOnUiThread(updateMSG);
                    e.printStackTrace();
                }
            }
        }).start();
    }


    private void QTRBaseProcess() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                int result;
                QTRCount = 0;
                QTRFlag = sensorUpdateFlag = true;

                int QTRBaseCount = 0;
                int QTRCycle = Integer.parseInt(mEdt_QTRBaseCycle.getText().toString());
                float[] BaseArray = {Float.parseFloat(mEdt_QTRBaseVel0.getText().toString()),
                        Float.parseFloat(mEdt_QTRBaseVel1.getText().toString())};
                float QTRBasetime = Float.parseFloat(mEdt_QTRBaseTime.getText().toString());

                try {
                    while (QTRFlag && mCB_BaseCheck.isChecked() && QTRBaseCount < QTRCycle) {
                        int i = 0;
                        while (i < BaseArray.length && QTRFlag) {
                            result = mService.setTaskSpaceVel(BaseArray[i % BaseArray.length], 0, QTRBasetime);
                            msgs_QTRBase = String.format("(%d) BaseVel = (%.1f, %.1f) with result = %d", QTRBaseCount, BaseArray[i % BaseArray.length], QTRBasetime, result);
                            msgs = msgs_QTRNeck + " ; " + msgs_QTRBase;
                            getActivity().runOnUiThread(updateMSG);
                            Thread.sleep((long) (QTRBasetime * 1000));
                            Log.i(TAG, String.format("%d, %.3f, %.3f", QTRBaseCount, QTRBasetime, BaseArray[i % BaseArray.length]));
                            i++;
                        }
                        QTRBaseCount++;
                    }
                    mService.ctrlNeckJoint(0, 2.0f, (float) Math.toRadians(40), 2.0f);     // Return back to the original direction
                } catch (RemoteException e) {
                    msgs = "NeckOnClick " + "RemoteException : " + e.toString();
                    getActivity().runOnUiThread(updateMSG);
                    e.printStackTrace();
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        }).start();
    }


    private boolean bLineFollowFlag = false;

    private View.OnClickListener mBtnLineFollowStopOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View view) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    bLineFollowFlag = false;
                    try {
                        mService.stopLineFollower();
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener mBtnLineFollowTestOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View view) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    Log.i(TAG, String.format("StartLineFollowTestOnClick()"));
                    commands = "mService.startLineFollower";
                    msgs = "waiting result";
                    mHandlerSensor.postDelayed(updateMSG, 100);
                    mHandlerSensor.postDelayed(updateCommand, 100);
                    int iLineFollowCycle = Integer.parseInt(mEdt_LineFollowCycle.getText().toString());
                    int iCycle = 0;
                    bLineFollowFlag = true;

                    while (bLineFollowFlag && iCycle < iLineFollowCycle) {
                        try {
                            mService.resetOdometry(0f, 0f, 0f);
                            int result = mService.startLineFollower(0);
                            msgs = String.format("Line Follow (%d / %d) w/ result = %d", iCycle, iLineFollowCycle, result);
                            mHandlerSensor.postDelayed(updateMSG, 100);
                            Log.i(TAG, msgs);

                            // Turn around 180 deg, move forward cross the tap and prepare for the next cycle
                            mService.relMoveTo(0, 0, (float) Math.toRadians(180), 0, 0);
                            Thread.sleep(500);
                            mService.relMoveTo(0.04f, 0, 0, 0, 0);
                            Thread.sleep(100);
                            mService.relMoveTo(0.10f, 0, 0, 0, 0);
                            Thread.sleep(400);
                            iCycle++;
                        } catch (RemoteException e) {
                            e.printStackTrace();
                        } catch (InterruptedException e) {
                            e.printStackTrace();
                        }
                    }
                    Log.i(TAG, String.format("FinishLineFollowTestOnClick()"));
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
        // Sonar data display
        mProgressBar_SonarFL = (ProgressBar) mVendorView.findViewById(R.id.progressBar_SonarFL);
        mProgressBar_SonarFC = (ProgressBar) mVendorView.findViewById(R.id.progressBar_SonarFC);
        mProgressBar_SonarFR = (ProgressBar) mVendorView.findViewById(R.id.progressBar_SonarFR);
        mTxtSonarFR = (TextView) mVendorView.findViewById(R.id.txtSonarFR);
        mTxtSonarFC = (TextView) mVendorView.findViewById(R.id.txtSonarFC);
        mTxtSonarFL = (TextView) mVendorView.findViewById(R.id.txtSonarFL);

        // Drop IR display
        mImageViewJoker_L60 = (ImageView) mVendorView.findViewById(R.id.imageView_Joker_L60);
        mImageViewJoker_R60 = (ImageView) mVendorView.findViewById(R.id.imageView_Joker_R60);
        mImageViewJoker_C60 = (ImageView) mVendorView.findViewById(R.id.imageView_Joker_C60);

        // QTR test
        mCB_NeckCheck = (CheckBox) mVendorView.findViewById(R.id.CB_NeckCheck);
        mCB_BaseCheck = (CheckBox) mVendorView.findViewById(R.id.CB_BaseCheck);
        mEdt_QTRNeckCycle = (EditText) mVendorView.findViewById(R.id.edt_QTRNeckCycle);
        mEdt_QTRPitch0 = (EditText) mVendorView.findViewById(R.id.edt_QTRPitch0);
        mEdt_QTRPitch1 = (EditText) mVendorView.findViewById(R.id.edt_QTRPitch1);
        mEdt_QTRNeckTime = (EditText) mVendorView.findViewById(R.id.edt_QTRNeckTime);

        mEdt_QTRBaseCycle = (EditText) mVendorView.findViewById(R.id.edt_QTRBaseCycle);
        mEdt_QTRBaseVel0 = (EditText) mVendorView.findViewById(R.id.edt_BaseVel0);
        mEdt_QTRBaseVel1 = (EditText) mVendorView.findViewById(R.id.edt_BaseVel1);
        mEdt_QTRBaseTime = (EditText) mVendorView.findViewById(R.id.edt_QTRBaseTime);
        mBtnQTRTest = (ImageButton) mVendorView.findViewById(R.id.btnQTRTest);
        mBtnQTRStop = (ImageButton) mVendorView.findViewById(R.id.btnQTRNeckStop);

        // Line Follow
        mBtnLineFollowStop = (ImageButton) mVendorView.findViewById(R.id.btnLineFollowStop);
        mCB_LineFollowDrop = (CheckBox) mVendorView.findViewById(R.id.CB_LineFollowDrop);
        mEdt_LineFollowCycle = (EditText) mVendorView.findViewById(R.id.edt_LineFollowCycle);
        mEdt_LineFollowDist = (EditText) mVendorView.findViewById(R.id.edt_LineFollowDist);
        mEdt_LineFollowTime = (EditText) mVendorView.findViewById(R.id.edt_LineFollowTime);
        mBtnLineFollowTest = (ImageButton) mVendorView.findViewById(R.id.btnLineFollowTest);

    }

    private void setButtonOnClick() {
        // ME
        mBtnMETestCW.setOnClickListener(mBtnMETestCWOnClick);
        mBtnMETestCCW.setOnClickListener(mBtnMETestCCWOnClick);
        mBtnAntiDrop_Q.setOnClickListener(mBtnAntiDropQOnClick);

        // QTR test
        mBtnQTRStop.setOnClickListener(mBtnQTRStopOnClick);
        mBtnQTRTest.setOnClickListener(mBtnQTRTestOnClick);

        // Line Follow
        mBtnLineFollowStop.setOnClickListener(mBtnLineFollowStopOnClick);
        mBtnLineFollowTest.setOnClickListener(mBtnLineFollowTestOnClick);
    }

    private TextView mTxtStatusUpdate, mTxtCommandInfo;
    private ProgressBar mProgressBar_SonarFL, mProgressBar_SonarFC, mProgressBar_SonarFR;
    private TextView mTxtSonarFR, mTxtSonarFC, mTxtSonarFL;
    // ME Test
    private EditText edt_METestDist;
    private ImageButton mBtnMETestCW, mBtnMETestCCW, mBtnAntiDrop_Q;
    private ImageView mImageViewJoker_L60, mImageViewJoker_C60, mImageViewJoker_R60;
    // QTR Test
    private CheckBox mCB_NeckCheck, mCB_BaseCheck;
    private EditText mEdt_QTRNeckCycle, mEdt_QTRPitch0, mEdt_QTRPitch1, mEdt_QTRNeckTime;
    private EditText mEdt_QTRBaseCycle, mEdt_QTRBaseVel0, mEdt_QTRBaseVel1, mEdt_QTRBaseTime;
    private ImageButton mBtnQTRStop, mBtnQTRTest;
    // Line Follow
    private CheckBox mCB_LineFollowDrop;
    private EditText mEdt_LineFollowCycle, mEdt_LineFollowDist, mEdt_LineFollowTime;
    private ImageButton mBtnLineFollowStop, mBtnLineFollowTest;
}
