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
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import com.asus.robotmotionclient.constant.e_MotorNo;
import com.asus.robotmotionclient.listener.ServiceConnectListener;
import com.asus.robot.motionservice.aidl.IMotionControl;

/**
 * Created by Justin_Liang on 2018/5/29.
 */

public class Setting_Frag extends Fragment {
    /**
     * Log messages identifier
     */
    private static final String TAG = Setting_Frag.class.getSimpleName();
    private static String msgs = "";
    private static String commands = "";

    private View mSettingView;

    public Setting_Frag() {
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
        mSettingView = inflater.inflate(R.layout.setting_frag, container, false);
        findView();
        setButtonOnClick();
        mServiceConnector = ServiceConnector.createServiceConnector(getActivity().getApplicationContext());
        mServiceConnector.setServiceListener(internalServiceListener);
        Log.i(TAG, "onCreateView()");

        return mSettingView;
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

    private View.OnClickListener mBtnCommandSendOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {
            final short iCmdID = (short) Integer.parseInt(mEdt_CmdID.getText().toString());
            final byte iCmdData0 = (byte) Integer.parseInt(mEdt_CmdData0.getText().toString());
            final byte iCmdData1 = (byte) Integer.parseInt(mEdt_CmdData1.getText().toString());
            final byte iCmdData2 = (byte) Integer.parseInt(mEdt_CmdData2.getText().toString());
            final byte iCmdData3 = (byte) Integer.parseInt(mEdt_CmdData3.getText().toString());
            final byte iCmdData4 = (byte) Integer.parseInt(mEdt_CmdData4.getText().toString());
            final byte iCmdData5 = (byte) Integer.parseInt(mEdt_CmdData5.getText().toString());
            final byte iCmdData6 = (byte) Integer.parseInt(mEdt_CmdData6.getText().toString());
            final byte iCmdData7 = (byte) Integer.parseInt(mEdt_CmdData7.getText().toString());
            final byte iCmdData8 = (byte) Integer.parseInt(mEdt_CmdData8.getText().toString());
            final byte iCmdData9 = (byte) Integer.parseInt(mEdt_CmdData9.getText().toString());

            final byte[] iCmdData = {iCmdData0, iCmdData1, iCmdData2, iCmdData3, iCmdData4, iCmdData5, iCmdData6, iCmdData7, iCmdData8, iCmdData9};
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        commands = "SEND RAW DATA TO MCU";
                        getActivity().runOnUiThread(updateCommand);
                        msgs = String.format("SendCommand(%d) (%d, %d, %d, %d, %d, %d, %d, %d, %d, %d)", iCmdID, iCmdData[0], iCmdData[1], iCmdData[2], iCmdData[3], iCmdData[4], iCmdData[5], iCmdData[6], iCmdData[7], iCmdData[8], iCmdData[9]);
                        getActivity().runOnUiThread(updateMSG);
                        mService.sendRawData(iCmdID, iCmdData);
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener mBtnDropEnableOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            try {
                byte SelDropIR = (byte) Integer.parseInt(mEdt_SelDropIR.getText().toString());
                commands = "ENABLE DROPIR";
                getActivity().runOnUiThread(updateCommand);
                switch(SelDropIR){
                    case 0:
                        msgs = "Enable DropIR L45";
                        break;
                    case 1:
                        msgs = "Enable DropIR L70";
                        break;
                    case 2:
                        msgs = "Enable DropIR R45";
                        break;
                    case 3:
                        msgs = "Enable DropIR R70";
                        break;
                    case 4:
                        msgs = "Enable DropIR B60";
                        break;
                    case 5:
                        msgs = "Enable All DropIR";
                        break;
                    default:
                        msgs = "No such DropIR";
                        break;
                }
                mService.enableAntiDropping(SelDropIR, true);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private View.OnClickListener mBtnDropDisableOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {
            try {
                byte SelDropIR = (byte) Integer.parseInt(mEdt_SelDropIR.getText().toString());
                commands = "DISABLE DROPIR";
                getActivity().runOnUiThread(updateCommand);
                switch(SelDropIR){
                    case 0:
                        msgs = "Disable DropIR L45";
                        break;
                    case 1:
                        msgs = "Disable DropIR L70";
                        break;
                    case 2:
                        msgs = "Disable DropIR R45";
                        break;
                    case 3:
                        msgs = "Disable DropIR R70";
                        break;
                    case 4:
                        msgs = "Disable DropIR B60";
                        break;
                    case 5:
                        msgs = "Disable All DropIR";
                        break;
                    default:
                        msgs = "No such DropIR";
                        break;
                }
                mService.enableAntiDropping(SelDropIR, false);
                getActivity().runOnUiThread(updateMSG);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private View.OnClickListener mBtnAvoidModeOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {
            int Mode = Integer.parseInt(mEdt_AvoidMode.getText().toString());
            commands = "TODO...";
            getActivity().runOnUiThread(updateCommand);
            msgs = String.format("Avoid Mode (%d)", Mode);
            getActivity().runOnUiThread(updateMSG);
        }
    };

    private View.OnClickListener mBtnSetBaseVelocityOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {

            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        float MaxBaseVel = Float.parseFloat(mEdt_MaxBaseVel.getText().toString());
                        commands = "SET MAX VELOCITY";
                        getActivity().runOnUiThread(updateCommand);
                        msgs = String.format("Set Base Velocity (%.3f)", MaxBaseVel);
                        getActivity().runOnUiThread(updateMSG);
                        mService.setBaseMaxVelocity(MaxBaseVel);
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener mBtnSetBaseAccOnClick = new View.OnClickListener() {
        @Override
        public void onClick(View v) {

            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        float MaxBaseAcc = Float.parseFloat(mEdt_MaxBaseAcc.getText().toString());
                        commands = "SET MAX ACC LIMITATION";
                        getActivity().runOnUiThread(updateCommand);
                        msgs = String.format("Limitation is: (%.3f)", MaxBaseAcc);
                        getActivity().runOnUiThread(updateMSG);
                        mService.setMotorAcceleration(e_MotorNo.Wheel_L, new float[]{MaxBaseAcc, -MaxBaseAcc});
                        mService.setMotorAcceleration(e_MotorNo.Wheel_R, new float[]{MaxBaseAcc, -MaxBaseAcc});
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener mBtnSetOdometryOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {

            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        float OdometryX = Float.parseFloat(mEdt_Odometry_X.getText().toString());
                        float OdometryY = Float.parseFloat(mEdt_Odometry_Y.getText().toString());
                        float OdometryTheta = Float.parseFloat(mEdt_Odometry_Theta.getText().toString());
                        commands = "RESET ODOMETRY";
                        getActivity().runOnUiThread(updateCommand);
                        msgs = String.format("SetOdometry(%.3f, %.3f, %.3f) in (m, m, deg)", OdometryX, OdometryY, OdometryTheta);
                        getActivity().runOnUiThread(updateMSG);
                        mService.resetOdometry(OdometryX, OdometryY, (float) Math.toRadians(OdometryTheta));
                    } catch (RemoteException e) {
                        e.printStackTrace();
                    }
                }
            }).start();
        }
    };

    private View.OnClickListener mBtnSetParaOnClick = new View.OnClickListener() {

        @Override
        public void onClick(View v) {

            final int CmdID = Integer.parseInt(mEdtSetParaID.getText().toString());
            final float[] CmdData = {Float.parseFloat(mEdtSetParaData0.getText().toString()),
                    Float.parseFloat(mEdtSetParaData1.getText().toString()),
                    Float.parseFloat(mEdtSetParaData2.getText().toString()),
                    Float.parseFloat(mEdtSetParaData3.getText().toString()),
                    Float.parseFloat(mEdtSetParaData4.getText().toString()),
                    Float.parseFloat(mEdtSetParaData5.getText().toString()),
                    Float.parseFloat(mEdtSetParaData6.getText().toString()),
                    Float.parseFloat(mEdtSetParaData7.getText().toString())};
            try {
                Log.i(TAG, String.format("setParameter %d, %3.2f, %3.2f, %3.2f, %3.2f, %3.2f", CmdID, CmdData[0], CmdData[1], CmdData[2], CmdData[3], CmdData[4]));
                if (CmdID == 17) {
                    float[] temp;
                    if (CmdData[0] < 2) {
                        temp = new float[]{(float) Math.toRadians(CmdData[2]), (float) Math.toRadians(CmdData[3])};
                    } else {
                        temp = new float[]{CmdData[2], CmdData[3]};
                    }
                    commands = "SET PARAM";
                    msgs = String.format("SetMotorPara(%.1f, %.1f, %.1f) in (MotorNo, Type, deg)", CmdData[0], CmdData[1], CmdData[2]);
                    getActivity().runOnUiThread(updateMSG);
                    mService.setMotorParameter(CmdID, (int) CmdData[0], (int) CmdData[1], temp);
                } else {
                    mService.setParameters(CmdID, CmdData);
                }
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    };

    private void findView() {
        //callback result and command information
        mTxtStatusUpdate = (TextView) mSettingView.findViewById(R.id.StatusUpdate);
        mTxtCommandInfo = (TextView) mSettingView.findViewById(R.id.txtCommandInfo);

        // Send Command
        mEdt_CmdID = (EditText) mSettingView.findViewById(R.id.edt_CmdID);
        mEdt_CmdData0 = (EditText) mSettingView.findViewById(R.id.edt_CmdData0);
        mEdt_CmdData1 = (EditText) mSettingView.findViewById(R.id.edt_CmdData1);
        mEdt_CmdData2 = (EditText) mSettingView.findViewById(R.id.edt_CmdData2);
        mEdt_CmdData3 = (EditText) mSettingView.findViewById(R.id.edt_CmdData3);
        mEdt_CmdData4 = (EditText) mSettingView.findViewById(R.id.edt_CmdData4);
        mEdt_CmdData5 = (EditText) mSettingView.findViewById(R.id.edt_CmdData5);
        mEdt_CmdData6 = (EditText) mSettingView.findViewById(R.id.edt_CmdData6);
        mEdt_CmdData7 = (EditText) mSettingView.findViewById(R.id.edt_CmdData7);
        mEdt_CmdData8 = (EditText) mSettingView.findViewById(R.id.edt_CmdData8);
        mEdt_CmdData9 = (EditText) mSettingView.findViewById(R.id.edt_CmdData9);
        mBtnCommandSend = (Button) mSettingView.findViewById(R.id.btnCmdSend);

        // Set Drop Mode, Avoidance Mode and set max. velocity
        mEdt_SelDropIR = (EditText) mSettingView.findViewById(R.id.edt_SelDropIR);
        mBtnDropEnable = (Button) mSettingView.findViewById(R.id.btnDropEnable);
        mBtnDropDisable = (Button) mSettingView.findViewById(R.id.btnDropDisable);

        mEdt_AvoidMode = (EditText) mSettingView.findViewById(R.id.edt_AvoidMode);
        mEdt_MaxBaseVel = (EditText) mSettingView.findViewById(R.id.edt_MaxBaseVel);
        mBtnAvoidMode = (Button) mSettingView.findViewById(R.id.btnAvoidMode);
        mBtnSetBaseVelocity = (Button) mSettingView.findViewById(R.id.btnSetBaseVel);

        // Reset Odometry
        mEdt_Odometry_X = (EditText) mSettingView.findViewById(R.id.edt_Odometry_X);
        mEdt_Odometry_Y = (EditText) mSettingView.findViewById(R.id.edt_Odometry_Y);
        mEdt_Odometry_Theta = (EditText) mSettingView.findViewById(R.id.edt_Odometry_Theta);
        mBtnSetOdometry = (Button) mSettingView.findViewById(R.id.btnSetOdometry);

        // Set Parameters
        mEdtSetParaID = (EditText) mSettingView.findViewById(R.id.edt_setParaID);
        mEdtSetParaData0 = (EditText) mSettingView.findViewById(R.id.edt_setParaData0);
        mEdtSetParaData1 = (EditText) mSettingView.findViewById(R.id.edt_setParaData1);
        mEdtSetParaData2 = (EditText) mSettingView.findViewById(R.id.edt_setParaData2);
        mEdtSetParaData3 = (EditText) mSettingView.findViewById(R.id.edt_setParaData3);
        mEdtSetParaData4 = (EditText) mSettingView.findViewById(R.id.edt_setParaData4);
        mEdtSetParaData5 = (EditText) mSettingView.findViewById(R.id.edt_setParaData5);
        mEdtSetParaData6 = (EditText) mSettingView.findViewById(R.id.edt_setParaData6);
        mEdtSetParaData7 = (EditText) mSettingView.findViewById(R.id.edt_setParaData7);
        mBtnSetPara = (Button) mSettingView.findViewById(R.id.btnSetPara);

        // Choose firmware information(spinner)
        mSpnFirmware = (Spinner) mSettingView.findViewById(R.id.spnFirmware);
        mBtnFirmware = (Button) mSettingView.findViewById(R.id.btnFirmware);

        // set base acc limitation
        mEdt_MaxBaseAcc = (EditText) mSettingView.findViewById(R.id.edt_MaxBaseAcc);
        mBtnSetBaseAcc = (Button) mSettingView.findViewById(R.id.btnSetBaseAcc);
    }

    private void setButtonOnClick() {
        // Send Command
        mBtnCommandSend.setOnClickListener(mBtnCommandSendOnClick);

        // Set Avoidance Mode and set max. velocity
        mBtnDropEnable.setOnClickListener(mBtnDropEnableOnClick);
        mBtnDropDisable.setOnClickListener(mBtnDropDisableOnClick);
        mBtnAvoidMode.setOnClickListener(mBtnAvoidModeOnClick);
        mBtnSetBaseVelocity.setOnClickListener(mBtnSetBaseVelocityOnClick);

        // Reset Odometry
        mBtnSetOdometry.setOnClickListener(mBtnSetOdometryOnClick);

        // Set Parameters
        mBtnSetPara.setOnClickListener(mBtnSetParaOnClick);

        //TODO Choose firmware information(spinner)
//        mBtnFirmware.setOnClickListener(mBtnFirmwareOnClick);
//        mSpnFirmware.setOnItemSelectedListener(mBtnFirmwareOnItemSelected);

        // set base acc limitation
        mBtnSetBaseAcc.setOnClickListener(mBtnSetBaseAccOnClick);
    }

    private TextView mTxtStatusUpdate, mTxtCommandInfo;
    EditText mEdt_CmdID, mEdt_CmdData0, mEdt_CmdData1, mEdt_CmdData2, mEdt_CmdData3, mEdt_CmdData4, mEdt_CmdData5, mEdt_CmdData6, mEdt_CmdData7, mEdt_CmdData8, mEdt_CmdData9, mEdtStopTime;
    Button mBtnCommandSend;
    // Set
    EditText mEdt_SelDropIR, mEdt_AvoidMode, mEdt_MaxBaseVel, mEdt_MaxBaseAcc;
    Button mBtnDropEnable, mBtnDropDisable, mBtnAvoidMode, mBtnSetBaseVelocity, mBtnSetBaseAcc;
    // Set odometry
    EditText mEdt_Odometry_X, mEdt_Odometry_Y, mEdt_Odometry_Theta;
    Button mBtnSetOdometry;
    //
    private EditText mEdtSetParaID, mEdtSetParaData0, mEdtSetParaData1, mEdtSetParaData2, mEdtSetParaData3, mEdtSetParaData4, mEdtSetParaData5, mEdtSetParaData6, mEdtSetParaData7;
    private Button mBtnSetPara;

    // Choose firmware information(spinner)
    private Spinner mSpnFirmware;
    private String msFirmware;
    Button mBtnFirmware;
}
