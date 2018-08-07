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
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import com.asus.robotmotionclient.listener.ServiceConnectListener;
import com.asus.robot.motionservice.aidl.IMotionControl;


/**
 * Created by Justin_Liang on 2018/5/10.
 */

public class Advance_Frag extends Fragment {
    /**
     * Log messages identifier
     */
    private static final String TAG = Advance_Frag.class.getSimpleName();
    private static String msgs = "";
    private static String commands = "";
    private boolean bCanStop = true;

    private View mAdvanceView;

    public Advance_Frag() {
        // Required empty public constructor
    }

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
        mAdvanceView = inflater.inflate(R.layout.advance_frag, container, false);
        findView();
        setButtonOnClick();
        mServiceConnector = ServiceConnector.createServiceConnector(getActivity().getApplicationContext());
        mServiceConnector.setServiceListener(internalServiceListener);
        Log.i(TAG, "onCreateView()");

        return mAdvanceView;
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

    private View.OnClickListener mBtnSpecificActionOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {
            final int iNeckItemNo = Integer.parseInt(mEdtSpecificAction.getText().toString());
            new Thread(new Runnable() {
                @Override
                public void run() {
                    int iActionCycle = Integer.parseInt(mEdtActionCycle.getText().toString());
                    int iCycle = 1;
                    boolean bCanStop = false;
                    try {
                        while (iCycle <= iActionCycle && !bCanStop) {
                            commands = String.format("No. %d. SPECIFIC ACTION # %d", iCycle, iNeckItemNo);
                            getActivity().runOnUiThread(updateCommand);
                            msgs = "Specific action is executed now";
                            getActivity().runOnUiThread(updateMSG);
                            int result = mService.controlSpecificAction(iNeckItemNo, mCB_ChargingStatus.isChecked());
                            msgs = String.format("Specific action result: %d", result);
                            getActivity().runOnUiThread(updateMSG);
                            iCycle++;
                        }
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }

            }).start();
        }
    };

    private View.OnClickListener mBtnCanStopOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    bCanStop = true;
                    try {
                        commands = "STOP SPECIFIC ACTION";
                        getActivity().runOnUiThread(updateCommand);
                        msgs = "Stop specific action is executed now";
                        getActivity().runOnUiThread(updateMSG);
                        int result = mService.controlSpecificActionStop(true);
                        msgs = String.format("Stop specific action result: %d", result);
                        getActivity().runOnUiThread(updateMSG);
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }

            }).start();
        }
    };

    private View.OnClickListener mBtnAdjustTempoOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {
            final float Tempo = Float.parseFloat(mEdtTempo.getText().toString());
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        commands = "ADJUST SPECIFIC ACTION TEMPO";
                        getActivity().runOnUiThread(updateCommand);
                        msgs = String.format("Tempo is changed to %3.3f", Tempo);
                        getActivity().runOnUiThread(updateMSG);
                        mService.adjustTempo(Tempo);
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }

            }).start();
        }
    };


    private View.OnClickListener btnInitFollowObjectOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        mService.initFollowObject(Float.parseFloat(mEdt_Vmax.getText().toString()), Float.parseFloat(mEdt_Amax.getText().toString()));
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener btnFollowObjectOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        mService.followObject(mCB_FO_ACFlag.isChecked());
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener btnStopFollowObjectOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        mService.stopFollowObject();
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private void findView() {
        // Sensor information, callback result and command information
        mTxtStatusUpdate = (TextView) mAdvanceView.findViewById(R.id.txtStatusUpdate);
        mTxtCommandInfo = (TextView) mAdvanceView.findViewById(R.id.txtCommandInfo);
        // Specific Action
        mBtnSpecificAction = (Button) mAdvanceView.findViewById(R.id.btnSpecificAction);
        mBtnCanStop = (Button) mAdvanceView.findViewById(R.id.btnCanStop);
        mEdtSpecificAction = (EditText) mAdvanceView.findViewById(R.id.edtSpecificItemNo);
        mEdtActionCycle = (EditText) mAdvanceView.findViewById(R.id.edt_ActionCycle);
        mCB_ChargingStatus = (CheckBox) mAdvanceView.findViewById(R.id.CB_ChargingStatus);
        mBtnTempo = (Button) mAdvanceView.findViewById(R.id.btnTempo);
        mEdtTempo = (EditText) mAdvanceView.findViewById(R.id.edtTempo);

        // Follow object
        mBtnInitFollowObject = (Button) mAdvanceView.findViewById(R.id.btnInitFollowObject);
        mBtnFollowObject = (Button) mAdvanceView.findViewById(R.id.btnFollowObject);
        mBtnStopFollowObject = (Button) mAdvanceView.findViewById(R.id.btnStopFollowObject);
        mCB_FO_ACFlag = (CheckBox) mAdvanceView.findViewById(R.id.CB_FO_ACFlag);
        mEdt_Vmax = (EditText) mAdvanceView.findViewById(R.id.edtVmax);
        mEdt_Amax = (EditText) mAdvanceView.findViewById(R.id.edtAmaxx);
    }

    private void setButtonOnClick() {
        // SpecificAction
        mBtnSpecificAction.setOnClickListener(mBtnSpecificActionOnClick);
        mBtnCanStop.setOnClickListener(mBtnCanStopOnClick);
        mBtnTempo.setOnClickListener(mBtnAdjustTempoOnClick);

        // Follow object
        mBtnInitFollowObject.setOnClickListener(btnInitFollowObjectOnClick);
        mBtnFollowObject.setOnClickListener(btnFollowObjectOnClick);
        mBtnStopFollowObject.setOnClickListener(btnStopFollowObjectOnClick);
    }

    private TextView mTxtStatusUpdate, mTxtCommandInfo;
    private Button mBtnSpecificAction, mBtnCanStop, mBtnTempo, mBtnInitFollowObject, mBtnFollowObject, mBtnStopFollowObject;
    private EditText mEdtSpecificAction, mEdtActionCycle, mEdtTempo, mEdt_Vmax, mEdt_Amax;
    private CheckBox mCB_ChargingStatus, mCB_FO_ACFlag;
}
