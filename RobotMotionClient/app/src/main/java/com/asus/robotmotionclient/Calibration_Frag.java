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

import com.asus.robotmotionclient.constant.e_Sensor;
import com.asus.robotmotionclient.listener.ServiceConnectListener;
import com.asus.robotmotionservicebeta.IMotionControl;

import java.util.ArrayList;
import java.util.Objects;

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
        mHandlerSensor.postDelayed(ProximityRunnable, 1000);
        mHandlerSensor.postDelayed(RGBRunnable, 1000);
//        mHandlerSensor.postDelayed(ColorRunnable, 1000);
        return mCalibrationView;
    }
    /**
     * Note that if user swipe app out, the state of lifecycle is not to be onDestoryView!
     */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mHandlerSensor.removeCallbacks(ProximityRunnable); //for Sensor timer
//        mHandlerSensor.removeCallbacks(ColorRunnable);
        mHandlerSensor.removeCallbacks(RGBRunnable);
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

    private float[] mSensorData;
    float BR = 0.9f, BL = 0.9f, GR = 10.00f, GL = 10.7f, G0 = 100, B0 = 0; /////Proximity sensor calibration parameter
    //BR = 3.7f, BL = 4.0f, GR = 6.00f, GL = 6.5f, G0 = 100, B0 = 0;  tape K1
    //BR = 0.7f, BL = 0.72f, GR = 6.00f, GL = 6.5f, G0 = 100, B0 = 0;  tape K2
    //BR = 0.9f, BL = 0.9f, GR = 10.00f, GL = 10.7f, G0 = 100, B0 = 0; paper
    private float PR = 0, PL = 0;
    String calInfo = "", initInfo ="";
    ArrayList<String> RGB_temp = new ArrayList<String>();
    String ColorInfo = String.format("");
    String lastcolor ="";
    String tmp ="";
    float error_std = 0;
    int No_Color_Count = 0 ;
    int color_count = 0;
    float p_value = 0;

    public ArrayList<Float> ColorDetermine(float R, float G, float B){
        ArrayList<Float> returData = new ArrayList<Float>(); //index(0, 1, 2, 3, 4, 5, 6, ) = (R, G, B, H, S, L, Color); Color=(1, 2, 3, 4, 5) = (Red, Green, Blue, Black,other)
        float Color_R_gain = 1.399f/0.652f;
        float Color_B_gain = 1.399f/1.021f;
        float h = -1.0f, s = -1.0f, l = -1.0f;
        R = mSensorData[e_Sensor.DropIR_Dist_R70] * 1000.f* Color_R_gain ;//
        G = mSensorData[e_Sensor.DropIR_Dist_L70] * 1000.f ;
        B = mSensorData[e_Sensor.DropIR_Dist_B60] * 1000.f * Color_B_gain;//
        float r = 0, g = 0, b = 0;
        float max_rgb = Math.max(Math.max(R, G), B);
        float min_rgb = Math.min(Math.max(R, G), B);
        if (max_rgb > 255) {
            R = 255 * R / max_rgb;
            G = 255 * G / max_rgb;
            B = 255 * B / max_rgb;
        }
        returData.add(R);
        returData.add(G);
        returData.add(B);
        ////////////////////////////////////////RGB to HSL/////////////////////////////////////////////////////
        r = R / 255f;
        g = G / 255f;
        b = B / 255f;
        max_rgb = Math.max(Math.max(r, g), b);
        min_rgb = Math.min(Math.min(r, g), b);
        //////////////H (0 ~ 360)//////////////////
        if (max_rgb == min_rgb) {
            h = 0.0f;
        }else if ((max_rgb == r) && (g >= b)) {
            h = 60.0f * (g - b) / (max_rgb - min_rgb);
        }else if ((max_rgb == r) && (g < b)) {
            h = 60.0f * (r - b) / (max_rgb - min_rgb) + 360.0f;
        }else if (max_rgb == g) {
            h = 60.0f * (b - r) / (max_rgb - min_rgb) + 120.0f;
        }else if (max_rgb == b) {
            h = 60.0f * (r - g) / (max_rgb - min_rgb) + 240.0f;
        }
        ////////////////L (0 ~ 1)////////////////
        l = 0.5f * (max_rgb + min_rgb);
        ////////////////S (0 ~ 1)///////////////
        if ((l == 0) || (max_rgb == min_rgb)) {
            s = 0;
        }else if ((l > 0) && (l <= 0.5)){
            s = (max_rgb - min_rgb) / (max_rgb + min_rgb);
        }else if (l > 0.5) {
            s = (max_rgb - min_rgb) / (2 - max_rgb - min_rgb);
        }
        returData.add(h);
        returData.add(s);
        returData.add(l);

        if(((h < 30f) || (h > 300f)) && (s > 0.20f) && ((l > 0.3f) && (l < 0.8f))){
            returData.add(1f);
        }else if (((h > 90f) && (h < 170f)) && (s > 0.10f) && ((l > 0.15f) && (l < 0.8f))){
            returData.add(2f);
        }else if (((h > 180f) && (h < 255f)) && (s > 0.1f) && ((l > 0.15f) && (l < 0.8f))){
            returData.add(3f);
        }else if ((l < 0.5f)){
            returData.add(4f);
        }else{
            returData.add(5f);
        }
        return returData;
    }

    private View.OnClickListener BtnInitLFOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Log.i(TAG, String.format("initLFOnClick"));
                        msgs = String.format("initLFOnClick");
                        getActivity().runOnUiThread(updateMSG);
                        error_std = 0;
                        mHandlerSensor.postDelayed(initRunnable, 100);
                        error_std = mService.initLineFollower(1,1f,1);
                        Log.i(TAG, String.format("mService.initLineFollower"));
                        mHandlerSensor.postDelayed(initRunnable, 100);
                        msgs = String.format("initLinefollower Complete");
                        getActivity().runOnUiThread(updateMSG);
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener BtnCalOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    Log.i(TAG, String.format("CalLFOnClick"));
                    try {
                        p_value = mService.calibrationLineFollower(color_count,1f,1);
                        Log.i(TAG, String.format("mService.calibrationLineFollower"));
                        mHandlerSensor.postDelayed(calRunnable, 100);
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener BtnStartFLOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            Log.i(TAG, String.format("StartFLOnClick"));
            mHandlerSensor.postDelayed(ColorRunnable, 100);
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        mService.startLineFollower(1f,1f,1);
                        Log.i(TAG, String.format("mService.startLineFollower"));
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
            mHandlerSensor.removeCallbacks(ColorRunnable);
            try {
                mService.stopLineFollower();
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private Button mBtnStartFL, mBtnStopFL, mBtInitLF, mBtCalibration;

    private TextView mTxtR45Info, mTxtL45Info ,mTxtRInfo ,mTxtGInfo ,mTxtBInfo ,mTxtColorInfo, mTxtInitInfo, mTxCalInfo, mTxtStatusUpdate, mTxtCommandInfo;

    private void findView() {
        mBtnStartFL = (Button) mCalibrationView.findViewById(R.id.startLineFollowing);
        mBtnStopFL = (Button) mCalibrationView.findViewById(R.id.stopLineFollowing);
        mBtInitLF = (Button) mCalibrationView.findViewById(R.id.initLineFollowing);
        mBtCalibration =(Button) mCalibrationView.findViewById(R.id.calibrationLineFollowing);
        mTxtStatusUpdate = (TextView) mCalibrationView.findViewById(R.id.txtStatusUpdate);
        mTxtCommandInfo = (TextView) mCalibrationView.findViewById(R.id.txtCommandInfo);
        mTxtL45Info = (TextView) mCalibrationView.findViewById(R.id.L45info);
        mTxtR45Info = (TextView) mCalibrationView.findViewById(R.id.R45info);
        mTxtRInfo = (TextView) mCalibrationView.findViewById(R.id.Rinfo);
        mTxtGInfo = (TextView) mCalibrationView.findViewById(R.id.Ginfo);
        mTxtBInfo = (TextView) mCalibrationView.findViewById(R.id.Binfo);
        mTxtColorInfo = (TextView) mCalibrationView.findViewById(R.id.Colorinfo);
        mTxtInitInfo = (TextView) mCalibrationView.findViewById(R.id.initinfo);
        mTxCalInfo = (TextView) mCalibrationView.findViewById(R.id.calinfo);
    }

    private void setButtonOnClick(){
        mBtnStartFL.setOnClickListener(BtnStartFLOnClick);
        mBtnStopFL.setOnClickListener(BtnStopFLOnClick);
        mBtInitLF.setOnClickListener(BtnInitLFOnClick);
        mBtCalibration.setOnClickListener(BtnCalOnClick);
    }

    private Runnable ProximityRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
//            PR = mSensorData[e_Sensor.DropIR_Rate_R70];
//            PL = mSensorData[e_Sensor.DropIR_Rate_L70];
            PR = mSensorData[e_Sensor.DropIR_Rate_R70];
            PL = mSensorData[e_Sensor.DropIR_Rate_L70];
            String L45Info = String.format(" P-L = %.3f",PL);
            mTxtL45Info.setText(L45Info);
            String R45Info = String.format(" P-R = %.3f",PR);
            mTxtR45Info.setText(R45Info);
        }
    };

    private Runnable RGBRunnable = new Runnable() {
        @SuppressLint("DefaultLocale")
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
            ArrayList<Float> ColorData = ColorDetermine(mSensorData[e_Sensor.DropIR_Dist_R70], mSensorData[e_Sensor.DropIR_Dist_L70], mSensorData[e_Sensor.DropIR_Dist_B60]);
            if(ColorData.get(6) == 1f){
                mTxtRInfo.setTextColor(Color.RED);
                mTxtGInfo.setTextColor(Color.BLACK);
                mTxtBInfo.setTextColor(Color.BLACK);
            }else if (ColorData.get(6) == 2f){
                mTxtRInfo.setTextColor(Color.BLACK);
                mTxtGInfo.setTextColor(Color.GREEN);
                mTxtBInfo.setTextColor(Color.BLACK);
            }else if (ColorData.get(6) == 3f){
                mTxtRInfo.setTextColor(Color.BLACK);
                mTxtGInfo.setTextColor(Color.BLACK);
                mTxtBInfo.setTextColor(Color.BLUE);
            }else if (ColorData.get(6) == 4f){
                mTxtRInfo.setTextColor(Color.BLACK);
                mTxtGInfo.setTextColor(Color.BLACK);
                mTxtBInfo.setTextColor(Color.BLACK);
            }else{
                mTxtRInfo.setTextColor(Color.GRAY);
                mTxtGInfo.setTextColor(Color.GRAY);
                mTxtBInfo.setTextColor(Color.GRAY);
            }
            String RInfo, GInfo, BInfo;
            RInfo = String.format(" R = %.3f", ColorData.get(3));
            mTxtRInfo.setText(RInfo);
            GInfo = String.format(" G = %.3f", ColorData.get(4));
            mTxtGInfo.setText(GInfo);
            BInfo = String.format(" B = %.3f", ColorData.get(5));
            mTxtBInfo.setText(BInfo);
        }
    };
    private Runnable ColorRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
            ArrayList<Float> ColorData = ColorDetermine(mSensorData[e_Sensor.DropIR_Dist_R70], mSensorData[e_Sensor.DropIR_Dist_L70], mSensorData[e_Sensor.DropIR_Dist_B60]);
            if ((ColorData.get(6)==1f) && (RGB_temp.size() < 3)) {
                if (Objects.equals(lastcolor, "R")) {
                    Log.i(TAG, String.format("lastcolor = %s", lastcolor));
                } else {
                    RGB_temp.add("R");
                    lastcolor = "R";
                    Log.i(TAG, String.format("Color : R"));
                }
            } else if ( (ColorData.get(6)==2f) && (RGB_temp.size() < 3)) {
                if (Objects.equals(lastcolor, "G")) {
                    Log.i(TAG, String.format("lastcolor = %s", lastcolor));
                } else {
                    RGB_temp.add("G");
                    lastcolor = "G";
                    Log.i(TAG, String.format("Color : G"));
                }
            } else if ((ColorData.get(6)==3f) && (RGB_temp.size() < 3)) {
                if (Objects.equals(lastcolor, "B")) {
                    Log.i(TAG, String.format("lastcolor = %s", lastcolor));
                } else {
                    RGB_temp.add("B");
                    lastcolor = "B";
                    Log.i(TAG, String.format("Color : B"));
                }
            } else {
                if ((RGB_temp.size() == 3) && (No_Color_Count > 10) ) {
                    for (int i = 0; i < RGB_temp.size(); i++) tmp = tmp + RGB_temp.get(i);
                    Log.i(TAG, String.format("tmp = %s ", tmp));
                    tmp =tmp +No_Color_Count;
                    mTxtColorInfo.setText(tmp);
                    RGB_temp.clear();
                    lastcolor = "";
                    tmp = "";
                    No_Color_Count = 0 ;
                } else if ( RGB_temp.size() == 3){
                    No_Color_Count++;
                    Log.i(TAG, String.format("No_Color_Count = %s ", No_Color_Count));
                }
            }
            for (int i = 0; i < RGB_temp.size(); i++) ColorInfo = ColorInfo + RGB_temp.get(i);
            mTxtColorInfo.setText(ColorInfo);
            ColorInfo = "ColorArray = ";
        }
    };
    private Runnable calRunnable = new Runnable() {
        @Override
        public void run() {
            if(color_count == 0){
                color_count++;
                calInfo = "";
                calInfo = "p_black = " + p_value;
            }else if (color_count == 1){
                calInfo = calInfo + "\r\np_white = " + p_value;
                color_count = 0;
            }
            mTxCalInfo.setText(calInfo);
        }
    };
    private Runnable initRunnable = new Runnable() {
        @Override
        public void run() {
            if (error_std != 0)initInfo = "initLineFollowing\r\n!!Complete!! error_std = " + error_std;
            else initInfo = "initLineFollowing";
            mTxtInitInfo.setText(initInfo);
        }
    };
}
