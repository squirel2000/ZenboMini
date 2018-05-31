package com.asus.robotmotionclient;

import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.RemoteException;
import android.support.v4.app.Fragment;
import android.support.v7.app.AlertDialog;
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
                            " Task.x/y/theta: %.3f(m), %.3f(m), %.1f(deg), AvoidTarget.x: %3.3f(m), AvoidTarget.y: %3.3f(m)\n" +
                            " IR_45 70(Dist/Rate): R: %.3f(%.2f), %.3f(%.2f); L: %.3f(%.2f), %.3f(%.2f); B: %.3f(%.2f)\n" +
                            " AcceX/Y/Z: %.3f, %.3f, %.3f(m/s^2), GyroX/Y/Z: %.0f, %.0f, %.0f(DPS)\n" +
                            " FW.No: %d.%d.%d.%d",
                    (float) (mStatusData[e_Status.TimeStamp] * 0.001),
                    mStatusData[e_Status.CurrentFlag], mStatusData[e_Status.TempFlag], mStatusData[e_Status.DropIRFlag], mStatusData[e_Status.DropIRFlagSensorLevel], mStatusData[e_Status.SonarFlag], mStatusData[e_Status.NeckStatus], mStatusData[e_Status.BaseStatus], mStatusData[e_Status.DockingStatus], mStatusData[e_Status.NeckBufferFlag], mStatusData[e_Status.ExceedVelBound],
                    Math.toDegrees(mSensorData[e_Sensor.LeftWheelEnc]) * 0.01, Math.toDegrees(mSensorData[e_Sensor.RightWheelEnc]) * 0.01, Math.toDegrees(mSensorData[e_Sensor.NeckYawEnc]), Math.toDegrees(mSensorData[e_Sensor.NeckPitchEnc]),
                    mSensorData[e_Sensor.Odometry_X], mSensorData[e_Sensor.Odometry_Y], Math.toDegrees(mSensorData[e_Sensor.Odometry_Theta]), mSensorData[e_Sensor.AvoidTarget_X], mSensorData[e_Sensor.AvoidTarget_Y],
                    mSensorData[e_Sensor.DropIR_Dist_R45], mSensorData[e_Sensor.DropIR_Rate_R45], mSensorData[e_Sensor.DropIR_Dist_R70], mSensorData[e_Sensor.DropIR_Rate_R70], mSensorData[e_Sensor.DropIR_Dist_L45], mSensorData[e_Sensor.DropIR_Rate_L45], mSensorData[e_Sensor.DropIR_Dist_L70], mSensorData[e_Sensor.DropIR_Rate_L70], mSensorData[e_Sensor.DropIR_Dist_B60], mSensorData[e_Sensor.DropIR_Rate_B60],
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

    private Button mBtnFWVersion;
    private TextView mTxtSensorInfo, mTxtStatusUpdate;
    private TextView mTxtSonarRight, mTxtSonarFR, mTxtSonarFC, mTxtSonarFL, mTxtSonarLeft, mTxtSonarRear;
    private ProgressBar mProgressBar_SonarLeft, mProgressBar_SonarFL, mProgressBar_SonarFC, mProgressBar_SonarFR, mProgressBar_SonarRight, mProgressBar_SonarRear;

    private void findViews() {
        // Firmware version
        mBtnFWVersion = (Button) mSensorView.findViewById(R.id.btnFirmwareVersion);

        // Display sensor and status data
        mTxtSensorInfo = (TextView) mSensorView.findViewById(R.id.txtSensorInfo);
        mTxtStatusUpdate = (TextView) mSensorView.findViewById(R.id.txtStatusUpdate);
        // Sonar data display
        mProgressBar_SonarLeft = (ProgressBar) mSensorView.findViewById(R.id.progressBar_SonarLeft);
        mProgressBar_SonarFL = (ProgressBar) mSensorView.findViewById(R.id.progressBar_SonarFL);
        mProgressBar_SonarFC = (ProgressBar) mSensorView.findViewById(R.id.progressBar_SonarFC);
        mProgressBar_SonarFR = (ProgressBar) mSensorView.findViewById(R.id.progressBar_SonarFR);
        mProgressBar_SonarRight = (ProgressBar) mSensorView.findViewById(R.id.progressBar_SonarRight);
        mProgressBar_SonarRear = (ProgressBar) mSensorView.findViewById(R.id.progressBar_SonarRear);

        mTxtSonarRight = (TextView) mSensorView.findViewById(R.id.txtSonarRight);
        mTxtSonarFR = (TextView) mSensorView.findViewById(R.id.txtSonarFR);
        mTxtSonarFC = (TextView) mSensorView.findViewById(R.id.txtSonarFC);
        mTxtSonarFL = (TextView) mSensorView.findViewById(R.id.txtSonarFL);
        mTxtSonarLeft = (TextView) mSensorView.findViewById(R.id.txtSonarLeft);
        mTxtSonarRear = (TextView) mSensorView.findViewById(R.id.txtSonarRear);
    }

    private void setButtonOnClick() {
        mBtnFWVersion.setOnClickListener(btnFWVersionOnClick);
    }
}
