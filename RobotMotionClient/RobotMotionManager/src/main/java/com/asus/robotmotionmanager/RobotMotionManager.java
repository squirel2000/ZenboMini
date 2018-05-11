package com.asus.robotmotionmanager;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Message;
import android.os.RemoteException;
import android.support.annotation.NonNull;
import android.util.Log;

import com.asus.robotmotionmanager.request.ActionRequest;
import com.asus.robotmotionservicebeta.IMotionControl;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Created by Justin_Liang on 2018/5/10.
 */

public class RobotMotionManager {
    /**
     * Log messages identifier
     */
    private static final String TAG = RobotMotionManager.class.getSimpleName();

    private static final String SERVICE_ACTION = "com.asus.robotmotionservicebeta.RobotMotionService";
    private static final String SERVICE_PACKAGE = "com.asus.robotmotionservicebeta";

    /**
     * Bundle key word
     */
    private Bundle rtnBundle = new Bundle();

    private static final String BUNDLE_KEY_YAWANGLE = "yawAngle";
    private static final String BUNDLE_KEY_YAWTIME = "yawTime";
    private static final String BUNDLE_KEY_PITCHANGLE = "pitchAngle";
    private static final String BUNDLE_KEY_PITCHTIME = "pitchTime";
    private static final String BUNDLE_KEY_AVOIDANCEMODE = "avoidanceMode";
    private static final String BUNDLE_KEY_VX = "vx";
    private static final String BUNDLE_KEY_WZ = "wz";
    private static final String BUNDLE_KEY_TIME = "time";
    private static final String BUNDLE_KEY_DIR = "dir";
    private static final String BUNDLE_KEY_REFDIST = "refDistance";
    private static final String BUNDLE_KEY_REFINTENSITY = "refIntensity";
    private static final String BUNDLE_KEY_TARGETPOSE = "targetPose";
    private static final String BUNDLE_KEY_CMDID = "cmdID";

    public static final String BUNDLE_KEY_NECK_POS_CTRL = "ctrlNeckJoint";
    public static final String BUNDLE_KEY_BASE_SET_VEL = "setBaseVel";
    public static final String BUNDLE_KEY_SEND_RAW_DATA = "sendRawData";
    public static final String BUNDLE_KEY_START_LINE_FOLLOWER = "startLineFollower";
    public static final String BUNDLE_KEY_STOP_LINE_FOLLOWER = "stoptLineFollower";

    /**
     * Status of connecting to service
     */
    private static int STATE_PASS = 1;
    private static int STATE_FAIL = -1;


    /**
     * Temporary queue, saving the messages until the connection will be established, afterwards,
     * only mHandler will receive the messages
     */
    private final Queue<Message> mPendingTasks = new ConcurrentLinkedQueue<>();

    /**
     * Ask RobotMotionService to move neck to assigned absolute angle
     */
    private static final int REQUEST_NECK_POS_CTRL = 1;

    /**
     * Ask RobotMotionService to move base at assigned linear and angular velocity without safety check
     */
    private static final int REQUEST_BASE_SET_VEL = 5;

    /**
     * Ask RobotMotionService to move base in assigned direction
     */
    private static final int REQUEST_BASE_CTRL_VEL = 6;

    /**
     * Ask RobotMotionService to move base at assigned linear and angular velocity
     */
    private static final int REQUEST_BASE_REMOTE = 7;

    /**
     * Ask RobotMotionService to follow the line on the ground
     */
    private static final int REQUEST_START_LINE_FOLLOWER = 8;

    /**
     * Ask RobotMotionService to terminate to follow the line on the ground
     */
    private static final int REQUEST_STOP_LINE_FOLLOWER = 9;

    /**
     * Ask RobotMotionService to send raw data to mcu
     * Back door method which is not supposed to release
     */
    private static final int REQUEST_SEND_RAW_DATA = 10;

    /**
     * msg what
     */
    private static final int MSG_EXECUTE = 1;
    private static final int MSG_STOP = 2;
    private static final int MSG_RELEASE = 3;

    /**
     * Handler that will execute the main tasks
     */
    //TODO WeakReference handler
    private Handler mHandler = new Handler() {

        @Override
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case MSG_EXECUTE:
                    handleExecuteMessage((ActionRequest) msg.obj);
                    break;
                case MSG_STOP:
//                    handleStopMessage((Bundle) msg.obj);
                    break;
                case MSG_RELEASE:
                    handleRelease();
                    break;
                default:
                    Log.e(TAG, "No defined Msg");
                    break;
            }
        }
    };

    // =======================================================
    // Builder
    // =======================================================
    private Context mContext;

    /**
     * The right way to create a {@code RobotMotionManager} is by using
     * {@link #createRobotMotionManager} static factory method
     */
    private RobotMotionManager(final Context context) {
        mContext = context;
    }

    /**
     * Create RobotMotionManager instance which is a client stub of RobotMotionService
     *
     * @param context A Context of the application package implementing this class
     * @return {@link RobotMotionManager}
     */
    @NonNull
    public static RobotMotionManager createRobotMotionManager(@NonNull Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context cannot be null)");
        }
        return new RobotMotionManager(context);
    }

    /**
     * Service die listener
     */
    private BinderDieListener mBinderDieListener = new BinderDieListener();

    /**
     * The connection to the actual service
     */
    private Connection mConnection;

    private IMotionControl mService;

    private class BinderDieListener implements IBinder.DeathRecipient {

        @Override
        public void binderDied() {
            Log.d(TAG, "RobotMotionService is dead");
        }
    }

    /**
     * Service manager binds service
     */
    private class Connection implements ServiceConnection {

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            try {
                service.linkToDeath(mBinderDieListener, 0);
            } catch (RemoteException e) {
                e.printStackTrace();
            }

            mService = IMotionControl.Stub.asInterface(service);
            mHandler.post(new Runnable() {
                @Override
                public void run() {
                    while (!mPendingTasks.isEmpty()) {
                        mHandler.sendMessage(mPendingTasks.poll());
                    }
                }
            });
            Log.i(TAG, "onServiceConnected - Success");
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mHandler.post(new Runnable() {
                @Override
                public void run() {
                    mService = null;
                    mConnection = null;
                    mPendingTasks.clear();
                }
            });
            Log.i(TAG, "onServiceDisconnected - Success");
        }
    }

    /**
     * Bind and initialize service
     */
    private boolean init() {
        if (mConnection == null) {
            mConnection = new Connection();
            Intent serviceIntent = new Intent(SERVICE_ACTION);
            serviceIntent.setPackage(SERVICE_PACKAGE);
            if (!mContext.bindService(serviceIntent, mConnection, Context.BIND_AUTO_CREATE)) {
                Log.e(TAG, "Bind to RobotMotionService failed");
                mConnection = null;
                mService = null;

                return false;
            }
        }

        return true;
    }

    /**
     * According to actionRequest to ask RobotMotionService to execute responding task
     *
     * @param actionRequest {@link ActionRequest}
     */
    public void execute(ActionRequest actionRequest) {
        if (init()) {
            if (actionRequest == null) {
                Log.e(TAG, "ActionRequest is null");
                return;
            }

            putMessage(Message.obtain(mHandler, MSG_EXECUTE, actionRequest));
        }
    }

    public void release() {
        putMessage(Message.obtain(mHandler, MSG_RELEASE));
    }

    public Bundle getRtnBundle(){
        return rtnBundle;
    }

    private void executeTask(ActionRequest actionRequest) {
        if (actionRequest.getExtraBundle().isEmpty()) {
            Log.i(TAG, "ActionRequest bundle is empty");
            return;
        }

        Bundle bundle = actionRequest.getExtraBundle();
        int result;
        try {
            switch (actionRequest.getRequest()) {
                case REQUEST_NECK_POS_CTRL:
                    result = mService.ctrlNeckJoint(bundle.getFloat(BUNDLE_KEY_YAWANGLE), bundle.getFloat(BUNDLE_KEY_YAWTIME), bundle.getFloat(BUNDLE_KEY_PITCHANGLE), bundle.getFloat(BUNDLE_KEY_PITCHTIME));
                    rtnBundle.putInt(BUNDLE_KEY_NECK_POS_CTRL, result);
                    break;
                case REQUEST_BASE_SET_VEL:
                    result = mService.setBaseVel(bundle.getFloat(BUNDLE_KEY_VX), bundle.getFloat(BUNDLE_KEY_WZ), bundle.getFloat(BUNDLE_KEY_TIME), bundle.getInt(BUNDLE_KEY_AVOIDANCEMODE));
                    rtnBundle.putInt(BUNDLE_KEY_BASE_SET_VEL, result);
                    break;
                case REQUEST_SEND_RAW_DATA:
                    result = mService.sendRawData(bundle.getInt(BUNDLE_KEY_CMDID), bundle.getByteArray(BUNDLE_KEY_TARGETPOSE));
                    rtnBundle.putInt(BUNDLE_KEY_SEND_RAW_DATA, result);
                    break;
                case REQUEST_START_LINE_FOLLOWER:
                    result = mService.startLineFollower(bundle.getFloat(BUNDLE_KEY_REFDIST), bundle.getFloat(BUNDLE_KEY_REFINTENSITY), bundle.getInt(BUNDLE_KEY_AVOIDANCEMODE));
                    rtnBundle.putInt(BUNDLE_KEY_START_LINE_FOLLOWER, result);
                    break;

                default:
                    Log.e(TAG, "No such actionRequest");
                    break;
            }
        } catch (RemoteException | NullPointerException e) {
            e.printStackTrace();
        }
    }

    private void putMessage(Message msg) {
        if (mService == null) {
            mPendingTasks.offer(msg);
        } else {
            mHandler.sendMessage(msg);
        }
    }

    private void handleExecuteMessage(ActionRequest actionRequest) {
        executeTask(actionRequest);
    }

    private void handleRelease() {
        if (mService != null) {
            mService.asBinder().unlinkToDeath(mBinderDieListener, 0);
            Log.i(TAG, "service release succeeded");
        }
        if (mConnection != null) {
            mContext.unbindService(mConnection);
        }
        mService = null;
        mConnection = null;
        mPendingTasks.clear();
    }
}
