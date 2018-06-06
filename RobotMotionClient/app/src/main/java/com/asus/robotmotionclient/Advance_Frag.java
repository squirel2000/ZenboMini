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

public class Advance_Frag extends Fragment{
    private static final String TAG = Advance_Frag.class.getSimpleName();

    public Advance_Frag() {
        // Required empty public constructor
    }
    private View mAdvanceView;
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
        mAdvanceView = inflater.inflate(R.layout.advace_frag, container, false);
        findView();
        setButtonOnClick();
        mServiceConnector = ServiceConnector.createServiceConnector(getActivity().getApplicationContext());
        mServiceConnector.setServiceListener(internalServiceListener);
        mHandlerSensor.postDelayed(R45Runnable, 1000);
        mHandlerSensor.postDelayed(L45Runnable, 1000);
        mHandlerSensor.postDelayed(RRunnable, 1000);
//        mHandlerSensor.postDelayed(GRunnable, 1000);
//        mHandlerSensor.postDelayed(BRunnable, 1000);
//        mHandlerSensor.postDelayed(ColorRunnable, 1000);
        return mAdvanceView;
    }
    /**
     * Note that if user swipe app out, the state of lifecycle is not to be onDestoryView!
     */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mHandlerSensor.removeCallbacks(R45Runnable); //for Sensor timer
        mHandlerSensor.removeCallbacks(L45Runnable); //for Sensor timer
//        mHandlerSensor.removeCallbacks(ColorRunnable);
        mHandlerSensor.removeCallbacks(RRunnable);
    }



    private View.OnClickListener BtnStartFLOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            Log.i(TAG, String.format("StartFLOnClick"));
            mHandlerSensor.postDelayed(ColorRunnable, 1000);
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

    private Button mBtnStartFL, mBtnStopFL;

    private TextView mTxtR45Info, mTxtL45Info ,mTxtRInfo ,mTxtGInfo ,mTxtBInfo ,mTxtColorInfo;

    private void findView() {
        mBtnStartFL = (Button) mAdvanceView.findViewById(R.id.startLineFollowing);
        mBtnStopFL = (Button) mAdvanceView.findViewById(R.id.stopLineFollowing);
        mTxtL45Info = (TextView) mAdvanceView.findViewById(R.id.L45info);
        mTxtR45Info = (TextView) mAdvanceView.findViewById(R.id.R45info);
        mTxtRInfo = (TextView) mAdvanceView.findViewById(R.id.Rinfo);
        mTxtGInfo = (TextView) mAdvanceView.findViewById(R.id.Ginfo);
        mTxtBInfo = (TextView) mAdvanceView.findViewById(R.id.Binfo);
        mTxtColorInfo = (TextView) mAdvanceView.findViewById(R.id.Colorinfo);
    }

    private void setButtonOnClick(){
        mBtnStartFL.setOnClickListener(BtnStartFLOnClick);
        mBtnStopFL.setOnClickListener(BtnStopFLOnClick);
    }

    private float[] mSensorData;
    private float PR = 0;
    private float PL = 0;
    private float BR = 0.87f; //BLACK P-R Sensor Raw data
    private float BL = 0.82f; //BLACK P-L Sensor Raw data
    private float GR = 14.98f; //White P-R Sensor Raw data
    private float GL = 16.78f; //White P-L Sensor Raw data
    private float G0 = 100;   //White Calibration Target Value
    private float B0 = 0;     //Black Calibration Target Value
    private float Color_R_gain = 1.399f/0.652f;
    private float Color_B_gain = 1.399f/1.021f;
    ArrayList<String> RGB_temp = new ArrayList<String>();
    String ColorInfo = String.format("");
    String lastcolor ="";
    String tmp ="";
    int No_Color_Count = 0 ;
    private Runnable R45Runnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
//            PR = mSensorData[e_Sensor.DropIR_Rate_R70];
              PR = (mSensorData[e_Sensor.DropIR_Rate_R70] -BR) * ( ( G0 - B0 ) / (GR-BR));

            String R45Info = String.format(" P-R = %.3f",PR);
            mTxtR45Info.setText(R45Info);
        }
    };

    private Runnable L45Runnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
//            PL = mSensorData[e_Sensor.DropIR_Rate_L70];
            PL =  (mSensorData[e_Sensor.DropIR_Rate_L70] -BL) * ( ( G0 - B0 ) / (GL-BL));
            String L45Info = String.format(" P-L = %.3f",PL);
            mTxtL45Info.setText(L45Info);
        }
    };

    private Runnable RRunnable = new Runnable() {
        @SuppressLint("DefaultLocale")
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
            float R = mSensorData[e_Sensor.DropIR_Dist_R70] * 1000.f* Color_R_gain ;//
            float G = mSensorData[e_Sensor.DropIR_Dist_L70] * 1000.f ;
            float B = mSensorData[e_Sensor.DropIR_Dist_B60] * 1000.f * Color_B_gain;//
            float max_rgb = Math.max(Math.max(R, G), B);
            String RInfo, GInfo, BInfo;

            if (max_rgb > 255) {
                R = 255 * R / max_rgb;
                G = 255 * G / max_rgb;
                B = 255 * B / max_rgb;
                max_rgb = Math.max(Math.max(R, G), B);
            }

            if((max_rgb == R) && (R > 100)  && ((R - G) > 50) && ((R - B) > 50)){
                mTxtRInfo.setTextColor(Color.RED);
                mTxtGInfo.setTextColor(Color.BLACK);
                mTxtBInfo.setTextColor(Color.BLACK);
            }else if ((max_rgb == G) && (G > 63) && ((G - R) > 15) && ((G - B) > 15)){
                mTxtRInfo.setTextColor(Color.BLACK);
                mTxtGInfo.setTextColor(Color.GREEN);
                mTxtBInfo.setTextColor(Color.BLACK);
            }else if ((max_rgb == B) && (B > 100)  && ((B - R) > 50) && ((B - G) > 15)){
                mTxtRInfo.setTextColor(Color.BLACK);
                mTxtGInfo.setTextColor(Color.BLACK);
                mTxtBInfo.setTextColor(Color.BLUE);
            }else{
                mTxtRInfo.setTextColor(Color.BLACK);
                mTxtGInfo.setTextColor(Color.BLACK);
                mTxtBInfo.setTextColor(Color.BLACK);
            }
            RInfo = String.format(" R = %.3f", R);
            mTxtRInfo.setText(RInfo);
            GInfo = String.format(" G = %.3f", G);
            mTxtGInfo.setText(GInfo);
            BInfo = String.format(" B = %.3f", B);
            mTxtBInfo.setText(BInfo);
        }
    };

    private Runnable GRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
            String RInfo = String.format(" G = %.3f",mSensorData[e_Sensor.DropIR_Dist_L70]);
            mTxtGInfo.setText(RInfo);
        }
    };

    private Runnable BRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
            String RInfo = String.format(" B = %.3f",mSensorData[e_Sensor.DropIR_Dist_B60] * Color_B_gain);
            mTxtBInfo.setText(RInfo);
        }
    };
    private Runnable ColorRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
            float R = mSensorData[e_Sensor.DropIR_Dist_R70] * 1000.f* Color_R_gain ;//
            float G = mSensorData[e_Sensor.DropIR_Dist_L70] * 1000.f ;
            float B = mSensorData[e_Sensor.DropIR_Dist_B60] * 1000.f * Color_B_gain;//
            float max_rgb = Math.max(Math.max(R, G), B);

            if (max_rgb > 255) {
                R = 255 * R / max_rgb;
                G = 255 * G / max_rgb;
                B = 255 * B / max_rgb;
                max_rgb = Math.max(Math.max(R, G), B);
            }

            if ((max_rgb == R)&& (R > 100)  && ((R - G) > 50) && ((R - B) > 50) && (RGB_temp.size() < 3)) {
                if (Objects.equals(lastcolor, "R")) {
                    Log.i(TAG, String.format("lastcolor = %s", lastcolor));
                } else {
                    RGB_temp.add("R");
                    lastcolor = "R";
                    Log.i(TAG, String.format("Color : R"));
                }
            } else if ((max_rgb == G) && (G > 63) && ((G - R) > 15) && ((G - B) > 15) && (RGB_temp.size() < 3)) {
                if (Objects.equals(lastcolor, "G")) {
                    Log.i(TAG, String.format("lastcolor = %s", lastcolor));
                } else {
                    RGB_temp.add("G");
                    lastcolor = "G";
                    Log.i(TAG, String.format("Color : G"));
                }
            } else if ((max_rgb == B) && (B > 63)  && ((B - R) > 50) && ((B - G) > 15) && (RGB_temp.size() < 3)) {
                if (Objects.equals(lastcolor, "B")) {
                    Log.i(TAG, String.format("lastcolor = %s", lastcolor));
                } else {
                    RGB_temp.add("B");
                    lastcolor = "B";
                    Log.i(TAG, String.format("Color : B"));
                }
            } else {
                if ((RGB_temp.size() == 3) && (No_Color_Count > 40) ) {
                    for (int i = 0; i < RGB_temp.size(); i++) tmp = tmp + RGB_temp.get(i);
                    Log.i(TAG, String.format("tmp = %s ", tmp));
                    tmp =tmp +No_Color_Count;
                    mTxtColorInfo.setText(tmp);
                    RGB_temp.clear();
                    lastcolor = "";
                    tmp = "";
                    No_Color_Count = 0 ;
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e1) {
                        e1.printStackTrace();
                    }
                } else if ( RGB_temp.size() == 3){
                    No_Color_Count++;
                    Log.i(TAG, String.format("No_Color_Count = %s ", No_Color_Count));
                }
            }
            for (int i = 0; i < RGB_temp.size(); i++) ColorInfo = ColorInfo + RGB_temp.get(i);
            mTxtColorInfo.setText(ColorInfo);
            ColorInfo = "";
        }
    };
}
