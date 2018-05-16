package com.asus.robotmotionclient;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.support.v4.app.Fragment;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import com.asus.robotmotionclient.constant.e_MCUIndex;
import com.asus.robotmotionclient.constant.e_Sensor;
import com.asus.robotmotionclient.constant.e_Status;
import com.asus.robotmotionmanager.RobotMotionManager;
import com.asus.robotmotionmanager.request.ActionRequest;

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

    private RobotMotionManager mRobotMotionManager;

    private Thread Thread_LineFollower = null;
    private Runnable Go_LineFollower= new Runnable() {
        @Override
        public void run() {
            ActionRequest actionRequest = new ActionRequest.StartLineFollower().setRefDistance(1).setRefIntensity(1).setAvoidanceMode(0).build();
            mRobotMotionManager.execute(actionRequest);
        }
    };
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        super.onCreateView(inflater, container, savedInstanceState);
        // Inflate the layout for this fragment
        mAdvanceView = inflater.inflate(R.layout.advace_frag, container, false);
        findView();
        setButtonOnClick();
        mRobotMotionManager = RobotMotionManager.createRobotMotionManager(getActivity().getApplicationContext());
        mHandlerSensor.postDelayed(R45Runnable, 1000);
        mHandlerSensor.postDelayed(L45Runnable, 1000);

        return mAdvanceView;
    }
    /**
     * Note that if user swipe app out, the state of lifecycle is not to be onDestoryView!
     */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mRobotMotionManager.release();
        mHandlerSensor.removeCallbacks(R45Runnable); //for Sensor timer
        mHandlerSensor.removeCallbacks(L45Runnable); //for Sensor timer
    }

    private View.OnClickListener BtnStartFLOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            Log.i(TAG, String.format("StartFLOnClick"));
//            ActionRequest actionRequest = new ActionRequest.StartLineFollower().setRefDistance(1).setRefIntensity(1).setAvoidanceMode(0).build();
//            mRobotMotionManager.execute(actionRequest);
            Thread_LineFollower = new Thread(Go_LineFollower);
            Thread_LineFollower.start();
        }
    };

    private View.OnClickListener BtnStopFLOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            Log.i(TAG, String.format("StopFLOnClick"));
                if (Thread_LineFollower != null) {
                ActionRequest actionRequest = new ActionRequest.StopLineFollower().build();
                mRobotMotionManager.execute(actionRequest);
                Thread_LineFollower.interrupt();
                Thread_LineFollower = null;
                Log.i(TAG, String.format("Thread_LineFollower = null"));
            }
            }
    };

    private Button mBtnStartFL, mBtnStopFL;

    private TextView mTxtR45Info, mTxtL45Info;

    private void findView() {
        mBtnStartFL = (Button) mAdvanceView.findViewById(R.id.startLineFollowing);
        mBtnStopFL = (Button) mAdvanceView.findViewById(R.id.stopLineFollowing);
        mTxtL45Info = (TextView) mAdvanceView.findViewById(R.id.L45info);
        mTxtR45Info = (TextView) mAdvanceView.findViewById(R.id.R45info);
    }

    private void setButtonOnClick(){
        mBtnStartFL.setOnClickListener(BtnStartFLOnClick);
        mBtnStopFL.setOnClickListener(BtnStopFLOnClick);
    }

    private float[] mSensorData;

    private Runnable R45Runnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
            String R45Info = String.format(" R45 = %.3f",mSensorData[e_Sensor.DropIR_Rate_R45]);
            mTxtR45Info.setText(R45Info);
            if (mSensorData[e_Sensor.DropIR_Rate_R45] < ((4.5+6.9)/2)) {
                mTxtR45Info.setTextColor(Color.BLACK);
            }else{
                mTxtR45Info.setTextColor(Color.GRAY);
            }
        }
    };
    private Runnable L45Runnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
            }
            String L45Info = String.format(" L45 = %.3f",mSensorData[e_Sensor.DropIR_Rate_L45]);
            mTxtL45Info.setText(L45Info);
            if (mSensorData[e_Sensor.DropIR_Rate_L45] < ((4.5+7.1)/2) ) {
                mTxtL45Info.setTextColor(Color.BLACK);
            }else{
                mTxtL45Info.setTextColor(Color.GRAY);
            }
        }
    };


}
