package com.asus.robotmotionclient;

import android.annotation.SuppressLint;
import android.content.DialogInterface;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.RemoteException;
import android.support.v4.app.Fragment;
import android.support.v7.app.AlertDialog;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import com.asus.robotmotionclient.constant.e_MCUIndex;
import com.asus.robotmotionclient.listener.ServiceConnectListener;
import com.asus.robot.motionservice.aidl.IMotionControl;

import java.util.ArrayList;

/**
 * Created by Justin_Liang on 2018/5/10.
 */

public class Calibration_Frag extends Fragment{
    private static final String TAG = Calibration_Frag.class.getSimpleName();
    private static String msgs = "";
    private static String commands = "";

    public Calibration_Frag() {
        // Required empty public constructor
    }
    private View mCalibrationView;

    private Handler mHandlerSensor = new Handler();

    private Handler mHandlerCheck = new Handler();

    private Handler mHandlerbehavior = new Handler();

    private Handler mHandlercompute = new Handler();

    private int[] mFirmwareInfo;

    private float[] mSensorData;

    private LineFollower mLineFollower = new LineFollower();

    private String calInfo = "";

    private String BehaviorInfo = "";

    private int color_count = 0;
    private long lCalOnClickTime = System.currentTimeMillis();
    private int cal_count = 0;
    private int start_count = 0;

    LineFollower.RGBSensor mRGBCenter;
    LineFollower.RGBSensor mRGBLeft;
    LineFollower.RGBSensor mRGBRight;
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
        }

        @Override
        public void onDisConnected() {
            mService = null;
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
        // Inflate the layout for this fragment
        mCalibrationView = inflater.inflate(R.layout.calibration_frag, container, false);
        findView();
        setButtonOnClick();
        mServiceConnector = ServiceConnector.createServiceConnector(getActivity().getApplicationContext());
        mServiceConnector.setServiceListener(internalServiceListener);
        mHandlercompute.postDelayed(RGBDataRunnable, 100);
        mHandlerSensor.postDelayed(HSLRunnable, 100);
        mHandlercompute.postDelayed(ComputeAllDataRunnable, 20);
        mLineFollower.initLineFlower();
        Log.i(TAG, "onCreateView()");
        return mCalibrationView;
    }
    /**
     * Note that if user swipe app out, the state of lifecycle is not to be onDestoryView!
     */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mHandlercompute.removeCallbacks(RGBDataRunnable);
        mHandlerCheck.removeCallbacks(initRunnable);
        mHandlerSensor.removeCallbacks(HSLRunnable);
        mHandlerbehavior.removeCallbacks(BehaviorRunnable);
        mHandlercompute.removeCallbacks(ComputeAllDataRunnable);
        mServiceConnector.release();
        Log.i(TAG, "onDestroyView()");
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

    private View.OnClickListener BtnInitLFOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            Log.i(TAG, String.format("BtnInitLFOnClick()"));
            msgs = "Get the parameter of color sensors calibration ";
            commands = "InitLFOnClick";
            mHandlerSensor.postDelayed(updateMSG, 100);
            mHandlerSensor.postDelayed(updateCommand, 100);
            new Thread(new Runnable() {
                @Override
                public void run() {
                    mHandlerCheck.postDelayed(initRunnable, 1000);
                }
            }).start();
        }
    };

    private View.OnClickListener BtnCalOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            Log.i(TAG, String.format("CalLFOnClick : %d",cal_count));
            if (cal_count == 0) {
                cal_count++;
                lCalOnClickTime = System.currentTimeMillis();
            } else {
                if (System.currentTimeMillis() - lCalOnClickTime <= 1000) {
                    cal_count++;
                } else {
                    cal_count = 0;
                }
            }
            if (cal_count >= 7){
                new AlertDialog.Builder(getActivity(), R.style.DialogStyle)
                        .setTitle("Calibration on Click!")
                        .setMessage("Do you want calibrate RGB sensors")
                        .setNegativeButton("Yes", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                try {
                                    mService.calibrationLineFollower(color_count);
                                    Log.i(TAG, String.format("mService.calibrationLineFollower"));
                                    Log.i(TAG, String.format("color_count = " + color_count));
                                    mHandlerSensor.postDelayed(calRunnable, 100);
                                } catch (RemoteException e) {
                                    e.printStackTrace();
                                }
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
    };

    private View.OnClickListener BtnTestStartOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View view) {
            Log.i(TAG, String.format("StartLineFollowTestOnClick()"));
            start_count = 0;
            msgs = "Press bt Start to Start the test : " + String.format("%d",start_count);
            commands = "StartLineFollowTestOnClick";
            mHandlerSensor.postDelayed(updateMSG, 100);
            mHandlerSensor.postDelayed(updateCommand, 100);
        }
    };

    private View.OnClickListener BtnTestStopOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View view) {
            Log.i(TAG, String.format("FinishLineFollowTestOnClick()"));
            msgs = "Please collect logs";
            commands = "FinishLineFollowTestOnClick";
            mHandlerSensor.postDelayed(updateMSG, 100);
            mHandlerSensor.postDelayed(updateCommand, 100);
        }
    };

    private View.OnClickListener BtnStartFLOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            Log.i(TAG, String.format("StartFLOnClick"));
            start_count++;
            commands = "mService.startLineFollower : "+ String.format("%d",start_count);
            msgs = "waiting result";
            mHandlerSensor.postDelayed(updateMSG, 100);
            mHandlerSensor.postDelayed(updateCommand, 100);
            mHandlerbehavior.postDelayed(BehaviorRunnable, 100);
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        mService.resetOdometry(0f, 0f, 0f);
                        int result = mService.startLineFollower(0);
                        msgs = String.format("result = %d",result);
                        mHandlerSensor.postDelayed(updateMSG, 100);
                        Log.i(TAG, String.format("mService.startLineFollower = %d",result));
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener BtnStopFLOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            Log.i(TAG, String.format("StopFLOnClick"));
            commands = "StopFLOnClick";
            BehaviorInfo ="";
            mHandlerSensor.postDelayed(updateCommand, 100);
            mHandlerbehavior.postDelayed(BehaviorRunnable, 100);
            mHandlerbehavior.removeCallbacks(BehaviorRunnable);
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        mService.stopLineFollower();
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private Runnable ComputeAllDataRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlercompute.postDelayed(this, 20);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
            mLineFollower.computeAllSensors(mSensorData);
            mRGBCenter = mLineFollower.returnRGBValue(mLineFollower.mParam.e_center);
            mRGBRight = mLineFollower.returnRGBValue(mLineFollower.mParam.e_right);
            mRGBLeft = mLineFollower.returnRGBValue(mLineFollower.mParam.e_left);
        }
    };

    private Runnable RGBDataRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlercompute.postDelayed(this, 20);  // Update rate 100 msec
            if (getActivity() != null) {
                mFirmwareInfo = ((MainActivity) getActivity()).getFirmwareInfo();
            }

            ArrayList<Integer> RGB_rawdata = new ArrayList<Integer>();
            for(int i = 0; i < 9; i++) RGB_rawdata.add(mFirmwareInfo[e_MCUIndex.Color_Center_Raw_Red + i]);

            String CenterRGBInfo = String.format("Center_raw = %d, %d, %d" +" Center_cal = %.0f, %.0f, %.0f, "+"  %.2f", RGB_rawdata.get(0), RGB_rawdata.get(1), RGB_rawdata.get(2), mRGBCenter.r, mRGBCenter.g, mRGBCenter.b, mRGBCenter.gray/255);
            String LeftRGBInfo = String.format("Left_raw = %d, %d, %d" +"     Left_cal = %.0f, %.0f, %.0f, "+"  %.2f", RGB_rawdata.get(3), RGB_rawdata.get(4), RGB_rawdata.get(5), mRGBLeft.r, mRGBLeft.g, mRGBLeft.b, mRGBLeft.gray/255);
            String RightRGBInfo = String.format("Right_raw = %d, %d, %d" +"    Right_cal = %.0f, %.0f, %.0f, "+"  %.2f", RGB_rawdata.get(6), RGB_rawdata.get(7), RGB_rawdata.get(8), mRGBRight.r, mRGBRight.g, mRGBRight.b, mRGBRight.gray/255);
            mTxtCenterRGBInfo.setText(CenterRGBInfo);
            mTxtLeftRGBInfo.setText(LeftRGBInfo);
            mTxtRightRGBInfo.setText(RightRGBInfo);

        }
    };

    private Runnable HSLRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            LineFollower.RGBSensor mRGBCenter = mLineFollower.returnRGBValue(mLineFollower.mParam.e_center);
            float[] hsl = mLineFollower.getHSL(mRGBCenter);

            if(mRGBCenter.color == mLineFollower.mParam.e_color_r){
                mTxtRInfo.setTextColor(Color.RED);
                mTxtGInfo.setTextColor(Color.BLACK);
                mTxtBInfo.setTextColor(Color.BLACK);
            }else if (mRGBCenter.color  == mLineFollower.mParam.e_color_g){
                mTxtRInfo.setTextColor(Color.BLACK);
                mTxtGInfo.setTextColor(Color.GREEN);
                mTxtBInfo.setTextColor(Color.BLACK);
            }else if (mRGBCenter.color  == mLineFollower.mParam.e_color_b){
                mTxtRInfo.setTextColor(Color.BLACK);
                mTxtGInfo.setTextColor(Color.BLACK);
                mTxtBInfo.setTextColor(Color.BLUE);
            }else if (mRGBCenter.color  == mLineFollower.mParam.e_color_k){
                mTxtRInfo.setTextColor(Color.BLACK);
                mTxtGInfo.setTextColor(Color.BLACK);
                mTxtBInfo.setTextColor(Color.BLACK);
            }else{
                mTxtRInfo.setTextColor(Color.GRAY);
                mTxtGInfo.setTextColor(Color.GRAY);
                mTxtBInfo.setTextColor(Color.GRAY);
            }
            String RInfo, GInfo, BInfo;
            RInfo = String.format(" H = %.3f", hsl[0]);
            mTxtRInfo.setText(RInfo);
            GInfo = String.format(" S = %.3f", hsl[1]);
            mTxtGInfo.setText(GInfo);
            BInfo = String.format(" L = %.3f", hsl[2]);
            mTxtBInfo.setText(BInfo);
        }
    };

    private Runnable BehaviorRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerbehavior.postDelayed(this, 100);  // Update rate 100 msec
            int behavior = mLineFollower.lineFollowingBehavior();
            if (behavior == mLineFollower.mParam.e_behavior_left_turn) BehaviorInfo = "left_turn";
            else if (behavior == mLineFollower.mParam.e_behavior_right_turn) BehaviorInfo = "right_turn";
            else if (behavior == mLineFollower.mParam.e_behavior_u_turn) BehaviorInfo = "u_turn";
            else if (behavior == mLineFollower.mParam.e_behavior_stop) BehaviorInfo = "stop";
            mTxtBehaviorInfo.setText(BehaviorInfo);
        }
    };

    private Runnable calRunnable = new Runnable() {
        @Override
        public void run() {
            if(color_count == 0){
                color_count++;
                calInfo = "";
                calInfo = "N9.5 cal complete";
                commands = "calibration";
            }else if (color_count == 1){
                calInfo = calInfo+ "\nN2.0 cal complete";
                commands = "calibration";
                color_count = 0;
            }
            mHandlerSensor.postDelayed(updateCommand, 100);
            mTxCalInfo.setText(calInfo);
        }
    };


    private Runnable initRunnable = new Runnable() {
        @Override
        public void run() {
            byte cmdID = 0x41;
            byte type = 0x14, num = 0x00;//14~17 0~2
            byte[] cmdData = {type,num};
            boolean check_success = false;
            String initInfo = "";
            try {
                long check_time_out =  System.currentTimeMillis();

                mFirmwareInfo = ((MainActivity) getActivity()).getFirmwareInfo();
                for(int j = 0; j <= 3; j++) {
                    for (int i = 0; i <= 2; i++) {

                        type = 0x14;
                        num = 0x00;
                        type = (byte) (type + j);
                        num = (byte) (num + i);
                        cmdData = new byte[]{type, num};
                        mService.sendRawData(cmdID, cmdData);
                        check_success = false;

                        Log.i(TAG, String.format("sendRawdata, type = "+ type + ", num = " +num+", check_success = "+check_success));
                        Thread.sleep(10);

                        while (!check_success) {
                            int type_result = mFirmwareInfo[e_MCUIndex.CalibrationType];
                            int num_result = mFirmwareInfo[e_MCUIndex.CalibrationNumber];
                            if ((type_result == type) && (num_result == num)) {
                                Log.i(TAG, String.format("Check success, type = " + type + ", num = " + num + ", data = " + mFirmwareInfo[e_MCUIndex.CalibrationData]));
//                                int gain = 1000;
//                                if(type==23) gain=1;
                                if(num == 2){
                                    initInfo = initInfo + String.format(""+mFirmwareInfo[e_MCUIndex.CalibrationData]+ "\n");
                                }else{
                                    initInfo = initInfo + String.format(""+mFirmwareInfo[e_MCUIndex.CalibrationData]+ ", ");
                                }
                                mTxtInitInfo.setText(initInfo);
                                check_success = true;
                            }
                            if ((System.currentTimeMillis() - check_time_out) > 3000) check_success = true;
                        }
                    }
                }
                cmdData = new byte[]{(byte)0x00, (byte) 0x40};
                mService.sendRawData(0x09, cmdData);
            } catch (RemoteException e) {
                e.printStackTrace();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    };


    private Button mBtnStartFL, mBtnStopFL, mBtInitLF, mBtCalibration, mBtTestStart, mBtTestStop ;

    private TextView mTxtCenterRGBInfo, mTxtLeftRGBInfo,mTxtRightRGBInfo ,mTxtRInfo ,mTxtGInfo ,mTxtBInfo ,mTxtBehaviorInfo, mTxtInitInfo, mTxCalInfo, mTxtStatusUpdate, mTxtCommandInfo;

    private void findView() {
        mBtnStartFL = (Button) mCalibrationView.findViewById(R.id.startLineFollowing);
        mBtnStopFL = (Button) mCalibrationView.findViewById(R.id.stopLineFollowing);
        mBtInitLF = (Button) mCalibrationView.findViewById(R.id.initLineFollowing);
        mBtCalibration = (Button) mCalibrationView.findViewById(R.id.calibrationLineFollowing);
        mBtTestStart = (Button) mCalibrationView.findViewById(R.id.btTestStart);
        mBtTestStop = (Button) mCalibrationView.findViewById(R.id.btTestStop);
        mTxtStatusUpdate = (TextView) mCalibrationView.findViewById(R.id.txtStatusUpdate);
        mTxtCommandInfo = (TextView) mCalibrationView.findViewById(R.id.txtCommandInfo);
        mTxtCenterRGBInfo = (TextView) mCalibrationView.findViewById(R.id.Center_RGBinfo);
        mTxtLeftRGBInfo = (TextView) mCalibrationView.findViewById(R.id.Left_RGBinfo);
        mTxtRightRGBInfo = (TextView) mCalibrationView.findViewById(R.id.Right_RGBinfo);
        mTxtRInfo = (TextView) mCalibrationView.findViewById(R.id.Rinfo);
        mTxtGInfo = (TextView) mCalibrationView.findViewById(R.id.Ginfo);
        mTxtBInfo = (TextView) mCalibrationView.findViewById(R.id.Binfo);
        mTxtBehaviorInfo = (TextView) mCalibrationView.findViewById(R.id.Behaviorinfo);
        mTxtInitInfo = (TextView) mCalibrationView.findViewById(R.id.initinfo);
        mTxCalInfo = (TextView) mCalibrationView.findViewById(R.id.calinfo);
    }

    private void setButtonOnClick(){
        mBtnStartFL.setOnClickListener(BtnStartFLOnClick);
        mBtnStopFL.setOnClickListener(BtnStopFLOnClick);
        mBtInitLF.setOnClickListener(BtnInitLFOnClick);
        mBtTestStart.setOnClickListener(BtnTestStartOnClick);
        mBtTestStop.setOnClickListener(BtnTestStopOnClick);
        mBtCalibration.setOnClickListener(BtnCalOnClick);
    }
}
