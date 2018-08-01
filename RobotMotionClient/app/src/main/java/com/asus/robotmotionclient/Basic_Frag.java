package com.asus.robotmotionclient;

import android.content.DialogInterface;
import android.os.Bundle;
import android.os.RemoteException;
import android.support.v4.app.Fragment;
import android.support.v7.app.AlertDialog;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import com.asus.robotmotionclient.constant.e_MotorNo;
import com.asus.robotmotionclient.listener.ServiceConnectListener;
import com.asus.robot.motionservice.aidl.IMotionControl;

/**
 * Created by Justin_Liang on 2018/5/10.
 */

public class Basic_Frag extends Fragment {
    /**
     * Log messages identifier
     */
    private static final String TAG = Basic_Frag.class.getSimpleName();
    private static String msgs = "";
    private static String commands = "";
    private View mBasicView;

    public Basic_Frag() {
        // Required empty public constructor
    }

    /**
     * Constants for remote control
     */
    private final static int DIR_FORWARD = 1, DIR_BACK = 2, DIR_LEFT = 3, DIR_RIGHT = 4;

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
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        // Inflate the layout for this fragment
        mBasicView = inflater.inflate(R.layout.basic_frag, container, false);
        findViews();
        setButtonOnClick();
        mServiceConnector = ServiceConnector.createServiceConnector(getActivity().getApplicationContext());
        mServiceConnector.setServiceListener(internalServiceListener);

        return mBasicView;
    }

    /**
     * Note that if user swipe app out, the state of lifecycle is not to be onDestoryView!
     */
    @Override
    public void onDestroyView() {
        super.onDestroyView();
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

    private View.OnClickListener mBtnArrowUpOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {

            try {
                commands = "Go forward";
                getActivity().runOnUiThread(updateCommand);
                msgs = "remote control is executed now";
                getActivity().runOnUiThread(updateMSG);
                int result = mService.remoteCtrlBase(DIR_FORWARD, AvoidMode);
                msgs = String.format("Stop all wheel result: %d", result);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private View.OnClickListener mBtnArrowLeftOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {

            try {
                commands = "Turn left";
                getActivity().runOnUiThread(updateCommand);
                msgs = "remote control is executed now";
                getActivity().runOnUiThread(updateMSG);
                int result = mService.remoteCtrlBase(DIR_LEFT, AvoidMode);
                msgs = String.format("Stop all wheel result: %d", result);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private View.OnClickListener mBtnArrowRightOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {

            try {
                commands = "Turn right";
                getActivity().runOnUiThread(updateCommand);
                msgs = "remote control is executed now";
                getActivity().runOnUiThread(updateMSG);
                int result = mService.remoteCtrlBase(DIR_RIGHT, AvoidMode);
                msgs = String.format("Stop all wheel result: %d", result);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private View.OnClickListener mBtnArrowDownOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {

            try {
                commands = "Go Backward";
                getActivity().runOnUiThread(updateCommand);
                msgs = "remote control is executed now";
                getActivity().runOnUiThread(updateMSG);
                int result = mService.remoteCtrlBase(DIR_BACK, AvoidMode);
                msgs = String.format("Stop all wheel result: %d", result);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private View.OnClickListener mBtnBaseStopOnclick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            float iStopTime = Float.parseFloat(mEdtStopTime.getText().toString());
            try {
                commands = "STOP ALL WHEEL!";
                getActivity().runOnUiThread(updateCommand);
                msgs = "Stop all wheel is executed now";
                getActivity().runOnUiThread(updateMSG);
                int result = mService.Stop(e_MotorNo.AllWheel, iStopTime);
                msgs = String.format("Stop all wheel result: %d", result);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private View.OnClickListener mBtnReleaseBaseOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            try {
                commands = "RELEASE ALL WHEEL!";
                getActivity().runOnUiThread(updateCommand);
                msgs = "Release all wheel is executed now";
                getActivity().runOnUiThread(updateMSG);
                int result = mService.Stop(e_MotorNo.ReleaseBase, 0);
                msgs = String.format("Release all wheel result: %d", result);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private View.OnClickListener mBtnNeckStopOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            float iStopTime = Float.parseFloat(mEdtStopTime.getText().toString());
            try {
                commands = "STOP ALL NECK!";
                getActivity().runOnUiThread(updateCommand);
                msgs = "Stop all neck is executed now";
                getActivity().runOnUiThread(updateMSG);
                int result = mService.Stop(e_MotorNo.NeckAll, iStopTime);
                msgs = String.format("Stop all neck result: %d", result);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }

        }
    };

    private View.OnClickListener mBtnReleaseNeckOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            try {
                commands = "RELEASE ALL NECK!";
                getActivity().runOnUiThread(updateCommand);
                msgs = "Release all neck is executed now";
                getActivity().runOnUiThread(updateMSG);
                int result = mService.Stop(e_MotorNo.ReleaseNeck, 0);
                msgs = String.format("Release all neck result: %d", result);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private static int AvoidMode = 1;
    private View.OnClickListener CB_AvoidModeOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            if (((CheckBox) v).isChecked())
                AvoidMode = 1;
            else
                AvoidMode = 0;
        }
    };

    private void findViews() {
        // callback result and command information
        mTxtStatusUpdate = (TextView) mBasicView.findViewById(R.id.txtBasic_StatusUpdate);
        mTxtCommandInfo = (TextView) mBasicView.findViewById(R.id.txtCommandInfo);
        // RemoteCtrlBase
        mBtnArrowLeft = (ImageButton) mBasicView.findViewById(R.id.btnArrowLeft);
        mBtnArrowRight = (ImageButton) mBasicView.findViewById(R.id.btnArrowRight);
        mBtnArrowUp = (ImageButton) mBasicView.findViewById(R.id.btnArrowUp);
        mBtnArrowDown = (ImageButton) mBasicView.findViewById(R.id.btnArrowDown);
        mBtnReleaseNeck = (ImageButton) mBasicView.findViewById(R.id.btnReleaseNeck);
        mBtnReleaseBase = (ImageButton) mBasicView.findViewById(R.id.btnReleaseBase);
        mBtnNeckStop = (ImageButton) mBasicView.findViewById(R.id.btnNeckStop);
        mBtnCheveronDoubleDown = (ImageButton) mBasicView.findViewById(R.id.btnChevronDoubleDown);
        mBtnBaseStop = (ImageButton) mBasicView.findViewById(R.id.btnBaseStop);
        mEdtStopTime = (EditText) mBasicView.findViewById(R.id.edt_stopTime);
        mCB_AvoidMode = (CheckBox) mBasicView.findViewById(R.id.CB_AvoidMode);
    }

    private void setButtonOnClick() {
        mBtnArrowUp.setOnClickListener(mBtnArrowUpOnClick);
        mBtnArrowLeft.setOnClickListener(mBtnArrowLeftOnClick);
        mBtnArrowRight.setOnClickListener(mBtnArrowRightOnClick);
        mBtnArrowDown.setOnClickListener(mBtnArrowDownOnClick);
        mBtnNeckStop.setOnClickListener(mBtnNeckStopOnClick);
        mBtnCheveronDoubleDown.setOnClickListener(mBtnBaseStopOnclick);
        mBtnBaseStop.setOnClickListener(mBtnBaseStopOnclick);
        mBtnReleaseNeck.setOnClickListener(mBtnReleaseNeckOnClick);
        mBtnReleaseBase.setOnClickListener(mBtnReleaseBaseOnClick);
        mCB_AvoidMode.setOnClickListener(CB_AvoidModeOnClick);
    }

    private TextView mTxtStatusUpdate, mTxtCommandInfo;
    private ImageButton mBtnArrowLeft, mBtnArrowRight, mBtnArrowUp, mBtnArrowDown, mBtnNeckStop, mBtnCheveronDoubleDown, mBtnBaseStop, mBtnReleaseNeck, mBtnReleaseBase;
    private EditText mEdtStopTime;
    private CheckBox mCB_AvoidMode;
}
