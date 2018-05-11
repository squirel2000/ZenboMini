package com.asus.robotmotionclient;

import android.graphics.Color;
import android.graphics.PorterDuff;
import android.os.Bundle;
import android.os.Handler;
import android.support.v4.app.Fragment;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.asus.robotmotionclient.constant.e_Sensor;
import com.asus.robotmotionclient.constant.e_Status;
import com.asus.robotmotionmanager.RobotMotionManager;
import com.asus.robotmotionmanager.request.ActionRequest;

import static com.asus.robotmotionmanager.RobotMotionManager.BUNDLE_KEY_NECK_POS_CTRL;


/**
 * Created by Justin_Liang on 2018/5/10.
 */

public class Moderate_Frag extends Fragment {
    /**
     * Log messages identifier
     */
    private static final String TAG = Moderate_Frag.class.getSimpleName();
    private static String msgs = "";
    private static String commands = "";

    private View mModerateView;

    public Moderate_Frag() {
        // Required empty public constructor
    }

    private RobotMotionManager mRobotMotionManager;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        super.onCreateView(inflater, container, savedInstanceState);
        mModerateView = inflater.inflate(R.layout.moderate_frag, container, false);
        findView();
        setButtonOnClick();
        mRobotMotionManager = RobotMotionManager.createRobotMotionManager(getActivity().getApplicationContext());
        mHandlerSensor.postDelayed(SensorRunnable, 1000);

        Log.i(TAG, "onCreateView()");

        return mModerateView;
    }

    /**
     * Note that if user swipe app out, the state of lifecycle is not to be onDestoryView!
     */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mHandlerSensor.removeCallbacks(SensorRunnable); //for Sensor timer
        mRobotMotionManager.release();
        Log.i(TAG, "onDestroyView()");
    }

    // For updating sensor information every 100 msec
    float[] SensorData;
    int[] SensorStatus;
    private Handler mHandlerSensor = new Handler();
    private Runnable SensorRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 20 msec
            SensorData = ((MainActivity) getActivity()).getSensorData();
            SensorStatus = ((MainActivity) getActivity()).getSensorStatus();
//            String sensorInfo = " "
            String sensorInfo = String.format(" Time: %.2f(sec), OCP: %d, OTP: %d, Drop: %d, Sonar: %d, Neck: %d, Mobile: %d, EVB: %d, PWM(Y/P): %d, %d, (L/R): %d, %d\n" +
                            " Task.x/y/theta: %.3f(m), %.3f(m), %.1f(deg), IR_45/70: R: %.3f(%.2f), %.3f(%.2f); L: %.3f(%.2f), %.3f(%.2f); B: %.3f(%.2f)",
                    (float) (SensorStatus[e_Status.TimeStamp] * 0.001),
                    SensorStatus[e_Status.CurrentFlag], SensorStatus[e_Status.TempFlag], SensorStatus[e_Status.DropIRFlag], SensorStatus[e_Status.SonarFlag], SensorStatus[e_Status.NeckStatus], SensorStatus[e_Status.BaseStatus], SensorStatus[e_Status.ExceedVelBound],
                    (int) SensorData[e_Sensor.MotorPWM_Yaw], (int) SensorData[e_Sensor.MotorPWM_Pitch], (int) SensorData[e_Sensor.MotorPWM_LeftWheel], (int) SensorData[e_Sensor.MotorPWM_RightWheel],
                    SensorData[e_Sensor.Odometry_X], SensorData[e_Sensor.Odometry_Y], Math.toDegrees(SensorData[e_Sensor.Odometry_Theta]),
                    SensorData[e_Sensor.DropIR_Dist_R45], SensorData[e_Sensor.DropIR_Rate_R45], SensorData[e_Sensor.DropIR_Dist_R70], SensorData[e_Sensor.DropIR_Rate_R70], SensorData[e_Sensor.DropIR_Dist_L45], SensorData[e_Sensor.DropIR_Rate_L45], SensorData[e_Sensor.DropIR_Dist_L70], SensorData[e_Sensor.DropIR_Rate_L70], SensorData[e_Sensor.DropIR_Dist_B60], SensorData[e_Sensor.DropIR_Rate_B60]);
            mTxtSensorInfo.setText(sensorInfo);
            displaySonarBar(SensorData);
            displayDropIRImage();

        }
    };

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

    private View.OnClickListener mBtnNeckControlOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final float iYawAngle = (float) Math.toRadians(Float.parseFloat(mEdtYawAngle.getText().toString()));
                    final float iYawTime = Float.parseFloat(mEdtYawTime.getText().toString());
                    final float iPitchAngle = (float) Math.toRadians(Float.parseFloat(mEdtPitchAngle.getText().toString()));
                    final float iPitchTime = Float.parseFloat(mEdtPitchTime.getText().toString());
                    commands = String.format("MOVE NECK(Yaw, YawTime, Pitch, PitchTime) = (%3.1f, %3.1f, %3.1f, %3.1f)", Math.toDegrees(iYawAngle), iYawTime, Math.toDegrees(iPitchAngle), iPitchTime);
                    getActivity().runOnUiThread(updateCommand);
                    Log.i(TAG, String.format("ctrlNeckJoint before action (%3.3f, %3.3f)", Math.toDegrees(SensorData[e_Sensor.NeckYawEnc]), Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc])));
                    ActionRequest actionRequest = new ActionRequest.NeckPositionRequest()
                            .setYawAngle(iYawAngle).setYawTime(iYawTime)
                            .setPitchAngle(iPitchAngle).setPitchTime(iPitchTime).build();
                    mRobotMotionManager.execute(actionRequest);
                    msgs = "ctrlNeckJoint is executed now";
                    getActivity().runOnUiThread(updateMSG);
                    while (true){
                        try {
                            Thread.sleep(100);
                            if(!mRobotMotionManager.getRtnBundle().isEmpty())
                                if(mRobotMotionManager.getRtnBundle().containsKey(BUNDLE_KEY_NECK_POS_CTRL))
                                    break;
                        } catch (InterruptedException | NullPointerException e) {
                            e.printStackTrace();
                        }
                    }
                    int result = mRobotMotionManager.getRtnBundle().getInt(BUNDLE_KEY_NECK_POS_CTRL);
                    msgs = String.format("ctrlNeckJoint result: %d", result);
                    getActivity().runOnUiThread(updateMSG);
                }
            }).start();
        }
    };

    private View.OnClickListener mBtnSetVelocityOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {
            final float vx = Float.parseFloat(mEdt_vx.getText().toString());
            final float wz = Float.parseFloat(mEdt_wz.getText().toString());
            final float accTime = Float.parseFloat(mEdt_accTime.getText().toString());
            final int avoidanceMode = Integer.parseInt(mEdt_avoidanceMode.getText().toString());
            commands = String.format("SET BASE VEL(vx, wz, time, avoidance) = (%3.1f, %3.1f, %3.1f, %d)", vx, wz, accTime, avoidanceMode);
            getActivity().runOnUiThread(updateCommand);
            ActionRequest actionRequest = new ActionRequest.BaseSetVelocityRequest()
                    .setLinearVel(vx).setAngularVel(wz).setTime(accTime).setAvoidanceMode(avoidanceMode).build();
            mRobotMotionManager.execute(actionRequest);
            msgs = "setBaseVel is executed now";
            getActivity().runOnUiThread(updateMSG);
        }
    };

    private View.OnClickListener mBtnStopBaseOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {
            final float vx = 0;
            final float wz = 0;
            final float accTime = 0;
            final int avoidanceMode = 0;
            commands = "STOP BASE";
            getActivity().runOnUiThread(updateCommand);
            ActionRequest actionRequest = new ActionRequest.BaseSetVelocityRequest()
                    .setLinearVel(vx).setAngularVel(wz).setTime(accTime).setAvoidanceMode(avoidanceMode).build();
            mRobotMotionManager.execute(actionRequest);
            msgs = "Stop is executed now";
            getActivity().runOnUiThread(updateMSG);
        }
    };

    private void displaySonarBar(float[] SensorData) {
        ProgressBar[] mProgressBar = new ProgressBar[]{mProgressBar_SonarFL, mProgressBar_SonarFC, mProgressBar_SonarFR, mProgressBar_SonarLeft, mProgressBar_SonarRight, mProgressBar_SonarRear};
        TextView[] mTextSonar = new TextView[]{mTxtSonarFL, mTxtSonarFC, mTxtSonarFR, mTxtSonarLeft, mTxtSonarRight, mTxtSonarRear};

        for (int i = 0; i < 6; i++) {
            mTextSonar[i].setText(String.format("%.2f (m)", (SensorData[e_Sensor.Sonar_FL + i])));
            mProgressBar[i].setProgress((int) (SensorData[e_Sensor.Sonar_FL + i] * 100));

            if (SensorData[e_Sensor.Sonar_FL + i] <= 0.35)
                mProgressBar[i].getProgressDrawable().setColorFilter(Color.RED, PorterDuff.Mode.SRC_IN);
            else if (SensorData[e_Sensor.Sonar_FL + i] > 0.60)
                mProgressBar[i].getProgressDrawable().setColorFilter(Color.LTGRAY, PorterDuff.Mode.SRC_IN);
            else
                mProgressBar[i].getProgressDrawable().setColorFilter(Color.GREEN, PorterDuff.Mode.SRC_IN);
        }
    }

    private void displayDropIRImage() {
        if ((SensorStatus[e_Status.DropIRFlag] & e_Status.DropIR_Flag_L45) > 0) {
            mImageViewJoker_L45.setVisibility(View.VISIBLE);
        } else {
            mImageViewJoker_L45.setVisibility(View.INVISIBLE);
        }
        if ((SensorStatus[e_Status.DropIRFlag] & e_Status.DropIR_Flag_L70) > 0) {
            mImageViewJoker_L70.setVisibility(View.VISIBLE);
        } else {
            mImageViewJoker_L70.setVisibility(View.INVISIBLE);
        }
        if ((SensorStatus[e_Status.DropIRFlag] & e_Status.DropIR_Flag_R45) > 0) {
            mImageViewJoker_R45.setVisibility(View.VISIBLE);
        } else {
            mImageViewJoker_R45.setVisibility(View.INVISIBLE);
        }
        if ((SensorStatus[e_Status.DropIRFlag] & e_Status.DropIR_Flag_R70) > 0) {
            mImageViewJoker_R70.setVisibility(View.VISIBLE);
        } else {
            mImageViewJoker_R70.setVisibility(View.INVISIBLE);
        }
        if ((SensorStatus[e_Status.DropIRFlag] & e_Status.DropIR_Flag_B60) > 0) {
            mImageViewJoker_B60.setVisibility(View.VISIBLE);
        } else {
            mImageViewJoker_B60.setVisibility(View.INVISIBLE);
        }
    }

    private void findView() {
        // Sensor information, callback result and command information
        mTxtSensorInfo = (TextView) mModerateView.findViewById(R.id.txtSensorInfo);
        mTxtStatusUpdate = (TextView) mModerateView.findViewById(R.id.txtStatusUpdate);
        mTxtCommandInfo = (TextView) mModerateView.findViewById(R.id.txtCommandInfo);

        // Neck control joint
        mEdtYawAngle = (EditText) mModerateView.findViewById(R.id.edtYawAngle);
        mEdtYawTime = (EditText) mModerateView.findViewById(R.id.edtYawTime);
        mEdtPitchAngle = (EditText) mModerateView.findViewById(R.id.edtPitchAngle);
        mEdtPitchTime = (EditText) mModerateView.findViewById(R.id.edtPitchTime);
        mBtnCtrlNeckJoint = (Button) mModerateView.findViewById(R.id.btnNeckCtrl);

        // Set base velocity
        mBtnSetVelocity = (Button) mModerateView.findViewById(R.id.btnSetBaseVel);
        mEdt_vx = (EditText) mModerateView.findViewById(R.id.edtVx);
        mEdt_wz = (EditText) mModerateView.findViewById(R.id.edtWz);
        mEdt_accTime = (EditText) mModerateView.findViewById(R.id.edtAccTime);
        mEdt_avoidanceMode = (EditText) mModerateView.findViewById(R.id.edtAvoidanceMode);
        mBtnStopBase = (Button) mModerateView.findViewById(R.id.btnStopBase);

        // Sonar data display
        mProgressBar_SonarLeft = (ProgressBar) mModerateView.findViewById(R.id.progressBar_SonarLeft);
        mProgressBar_SonarFL = (ProgressBar) mModerateView.findViewById(R.id.progressBar_SonarFL);
        mProgressBar_SonarFC = (ProgressBar) mModerateView.findViewById(R.id.progressBar_SonarFC);
        mProgressBar_SonarFR = (ProgressBar) mModerateView.findViewById(R.id.progressBar_SonarFR);
        mProgressBar_SonarRight = (ProgressBar) mModerateView.findViewById(R.id.progressBar_SonarRight);
        mProgressBar_SonarRear = (ProgressBar) mModerateView.findViewById(R.id.progressBar_SonarRear);
        mTxtSonarRight = (TextView) mModerateView.findViewById(R.id.txtSonarRight);
        mTxtSonarFR = (TextView) mModerateView.findViewById(R.id.txtSonarFR);
        mTxtSonarFC = (TextView) mModerateView.findViewById(R.id.txtSonarFC);
        mTxtSonarFL = (TextView) mModerateView.findViewById(R.id.txtSonarFL);
        mTxtSonarLeft = (TextView) mModerateView.findViewById(R.id.txtSonarLeft);
        mTxtSonarRear = (TextView) mModerateView.findViewById(R.id.txtSonarRear);

        // Drop IR display
        mImageViewJoker_L45 = (ImageView) mModerateView.findViewById(R.id.imageView_Joker_L45);
        mImageViewJoker_L70 = (ImageView) mModerateView.findViewById(R.id.imageView_Joker_L70);
        mImageViewJoker_R45 = (ImageView) mModerateView.findViewById(R.id.imageView_Joker_R45);
        mImageViewJoker_R70 = (ImageView) mModerateView.findViewById(R.id.imageView_Joker_R70);
        mImageViewJoker_B60 = (ImageView) mModerateView.findViewById(R.id.imageView_Joker_B60);

    }

    private void setButtonOnClick() {
        // Neck control joint
        mBtnCtrlNeckJoint.setOnClickListener(mBtnNeckControlOnClick);
        mBtnSetVelocity.setOnClickListener(mBtnSetVelocityOnClick);
        mBtnStopBase.setOnClickListener(mBtnStopBaseOnClick);
    }

    private Button mBtnCtrlNeckJoint, mBtnSetVelocity, mBtnStopBase;
    private EditText mEdt_vx, mEdt_wz, mEdt_accTime, mEdt_avoidanceMode, mEdtYawAngle, mEdtYawTime, mEdtPitchAngle, mEdtPitchTime;
    private TextView mTxtSensorInfo, mTxtStatusUpdate, mTxtCommandInfo;
    private TextView mTxtSonarRight, mTxtSonarFR, mTxtSonarFC, mTxtSonarFL, mTxtSonarLeft, mTxtSonarRear;
    private ImageView mImageViewJoker_L45, mImageViewJoker_L70, mImageViewJoker_R45, mImageViewJoker_R70, mImageViewJoker_B60;
    private ProgressBar mProgressBar_SonarLeft, mProgressBar_SonarFL, mProgressBar_SonarFC, mProgressBar_SonarFR, mProgressBar_SonarRight, mProgressBar_SonarRear;

}
