package com.asus.robotmotionclient;

import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.os.Bundle;
import android.os.Handler;
import android.os.RemoteException;
import android.support.v4.app.Fragment;
import android.support.v7.app.AlertDialog;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.asus.robotmotionclient.constant.e_MCUIndex;
import com.asus.robotmotionclient.constant.e_Sensor;
import com.asus.robotmotionclient.constant.e_Status;
import com.asus.robotmotionclient.listener.ServiceConnectListener;
import com.asus.robotmotionservicebeta.IMotionControl;

/**
 * Created by Justin_Liang on 2018/5/10.
 */

public class Sensor_Frag extends Fragment {
    /**
     * Log messages identifier
     */
    private static final String TAG = Sensor_Frag.class.getSimpleName();
    private static String msgs = "";

    public Sensor_Frag() {
        // Required empty public constructor
    }

    private View mSensorView;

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
        // Inflate the layout for this fragment
        mSensorView = inflater.inflate(R.layout.sensor_frag, container, false);
        findViews();
        setButtonOnClick();
        mServiceConnector = ServiceConnector.createServiceConnector(getActivity().getApplicationContext());
        mServiceConnector.setServiceListener(internalServiceListener);
        mHandlerSensor.postDelayed(SensorRunnable, 1000);

        return mSensorView;
    }

    /**
     * Note that if user swipe app out, the state of lifecycle is not to be onDestoryView!
     */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mServiceConnector.release();
        mHandlerSensor.removeCallbacks(SensorRunnable); //for Sensor timer
    }

    private View.OnClickListener btnFWVersionOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            int CmdID = 9;
            int CmdSize = 10;
            byte[] CmdData = {2, 0, 0, 0, 0, 0, 0, 0, 0, 0};
//            try {
//                mControlInterface.directSend(CmdID, CmdSize,CmdData);
//            CmdData = new byte[]{4, 0, 0, 0, 0, 0, 0, 0, 0, 0}; // 0x04: Require DropIR Type
//                mControlInterface.directSend(CmdID, CmdSize,CmdData);
//                Thread.sleep(100);
//            } catch (RemoteException | InterruptedException e) {
//                e.printStackTrace();
//            }
            try {
                mService.sendRawData(CmdID, CmdData);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private float[] mSensorData;
    private int[] mStatusData;
    private int[] mFirmwareInfo;
    private Runnable SensorRunnable = new Runnable() {
        @Override
        public void run() {
            mHandlerSensor.postDelayed(this, 100);  // Update rate 100 msec
            if (getActivity() != null) {
                mSensorData = ((MainActivity) getActivity()).getSensorData();
                mStatusData = ((MainActivity) getActivity()).getStatusData();
                mFirmwareInfo = ((MainActivity) getActivity()).getFirmwareInfo();
            }
            String sensorInfo = String.format(" TimeStamp: %.3f(sec)\n" +
                            " OCP: %d, OTP: %d, Drop: %d/%d, Sonar: %d, Neck: %d, Mobile: %d, Docking: %d, Buffer: %d, EVB: %d\n" +
                            " LeftWheel: %3.1f(deg), RightWheel: %3.1f(deg), NeckYaw: %3.1f(deg), NeckPitch: %3.1f(deg)\n" +
                            " Task.x/y/theta: %.3f(m), %.3f(m), %.1f(deg)\n" +
                            " IR_60 (Dist/Rate): L: %.3f(%.2f); C: %.3f(%.2f); R: %.3f(%.2f)\n" +
                            " AcceX/Y/Z: %.3f, %.3f, %.3f(m/s^2), GyroX/Y/Z: %.0f, %.0f, %.0f(DPS)\n" +
                            " FW.No: %d.%d.%d.%d",
                    (float) (mStatusData[e_Status.TimeStamp] * 0.001),
                    mStatusData[e_Status.CurrentFlag], mStatusData[e_Status.TempFlag], mStatusData[e_Status.DropIRFlag], mStatusData[e_Status.DropIRFlagSensorLevel], mStatusData[e_Status.SonarFlag], mStatusData[e_Status.NeckStatus], mStatusData[e_Status.BaseStatus], mStatusData[e_Status.DockingStatus], mStatusData[e_Status.NeckBufferFlag], mStatusData[e_Status.ExceedVelBound],
                    Math.toDegrees(mSensorData[e_Sensor.LeftWheelEnc]) * 0.01, Math.toDegrees(mSensorData[e_Sensor.RightWheelEnc]) * 0.01, Math.toDegrees(mSensorData[e_Sensor.NeckYawEnc]), Math.toDegrees(mSensorData[e_Sensor.NeckPitchEnc]),
                    mSensorData[e_Sensor.Odometry_X], mSensorData[e_Sensor.Odometry_Y], Math.toDegrees(mSensorData[e_Sensor.Odometry_Theta]),
                    mSensorData[e_Sensor.DropIR_Dist_L60], mSensorData[e_Sensor.DropIR_Rate_L60], mSensorData[e_Sensor.DropIR_Dist_C60], mSensorData[e_Sensor.DropIR_Rate_C60], mSensorData[e_Sensor.DropIR_Dist_R60], mSensorData[e_Sensor.DropIR_Rate_R60],
                    mSensorData[e_Sensor.AccelBody_X], mSensorData[e_Sensor.AccelBody_Y], mSensorData[e_Sensor.AccelBody_Z], Math.toDegrees(mSensorData[e_Sensor.GyroBody_X]), Math.toDegrees(mSensorData[e_Sensor.GyroBody_Y]), Math.toDegrees(mSensorData[e_Sensor.GyroBody_Z]),
                    mFirmwareInfo[e_MCUIndex.Firmware0], mFirmwareInfo[e_MCUIndex.Firmware1], mFirmwareInfo[e_MCUIndex.Firmware2], mFirmwareInfo[e_MCUIndex.Firmware3]);
            mTxtSensorInfo.setText(sensorInfo);
            displaySonarBar(mSensorData);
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

    private Button mBtnFWVersion;
    private TextView mTxtSensorInfo, mTxtStatusUpdate;
    private TextView mTxtSonarFR, mTxtSonarFC, mTxtSonarFL;
    private ProgressBar mProgressBar_SonarFL, mProgressBar_SonarFC, mProgressBar_SonarFR;

    private void findViews() {
        // Firmware version
        mBtnFWVersion = (Button) mSensorView.findViewById(R.id.btnFirmwareVersion);

        // Display sensor and status data
        mTxtSensorInfo = (TextView) mSensorView.findViewById(R.id.txtSensorInfo);
        mTxtStatusUpdate = (TextView) mSensorView.findViewById(R.id.txtStatusUpdate);
        // Sonar data display
        mProgressBar_SonarFL = (ProgressBar) mSensorView.findViewById(R.id.progressBar_SonarFL);
        mProgressBar_SonarFC = (ProgressBar) mSensorView.findViewById(R.id.progressBar_SonarFC);
        mProgressBar_SonarFR = (ProgressBar) mSensorView.findViewById(R.id.progressBar_SonarFR);

        mTxtSonarFR = (TextView) mSensorView.findViewById(R.id.txtSonarFR);
        mTxtSonarFC = (TextView) mSensorView.findViewById(R.id.txtSonarFC);
        mTxtSonarFL = (TextView) mSensorView.findViewById(R.id.txtSonarFL);
    }

    private void setButtonOnClick() {
        mBtnFWVersion.setOnClickListener(btnFWVersionOnClick);
    }
}
