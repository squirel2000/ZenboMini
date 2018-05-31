package com.asus.robotmotionclient;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.RemoteException;
import android.support.annotation.NonNull;
import android.util.Log;

import com.asus.robotmotionclient.listener.ServiceConnectListener;
import com.asus.robotmotionservicebeta.IMotionControl;

/**
 * Created by Justin_Liang on 2018/5/15.
 */

public class ServiceConnector {
    /**
     * Log messages identifier
     */
    private static final String TAG = ServiceConnector.class.getSimpleName();

    private static final String SERVICE_ACTION = "com.asus.robotmotionservicebeta.RobotMotionService";
    private static final String SERVICE_PACKAGE = "com.asus.robotmotionservicebeta";

    // =======================================================
    // Builder
    // =======================================================
    private Context mContext;

    /**
     * The right way to create a {@code RobotMotionManager} is by using
     * {@link #createServiceConnector} static factory method
     */
    private ServiceConnector(final Context context) {
        mContext = context;
        // Bind and initialize service
        if (mConnection == null) {
            mConnection = new Connection();
            Intent serviceIntent = new Intent(SERVICE_ACTION);
            serviceIntent.setPackage(SERVICE_PACKAGE);
            if (!mContext.bindService(serviceIntent, mConnection, Context.BIND_AUTO_CREATE)) {
                Log.e(TAG, "Bind to RobotMotionService failed");
                mConnection = null;
                mService = null;
            }
        }
    }

    /**
     * Create RobotMotionManager instance which is a client stub of RobotMotionService
     *
     * @param context A Context of the application package implementing this class
     * @return {@link ServiceConnector}
     */
    @NonNull
    public static ServiceConnector createServiceConnector(@NonNull Context context) {
        if (context == null) {
            throw new IllegalArgumentException("Context cannot be null)");
        }
        return new ServiceConnector(context);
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
            mListener.onConnected(mService);
            Log.i(TAG, "onServiceConnected - Success");
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mService = null;
            mConnection = null;
            mListener.onDisConnected();
            Log.i(TAG, "onServiceDisconnected - Success");
        }
    }

    public void release() {
        if(mConnection != null){
            mContext.unbindService(mConnection);
            mService = null;
            mConnection = null;
        }
    }

    private ServiceConnectListener mListener;

    public void setServiceListener(ServiceConnectListener listener) {
        mListener = listener;
    }
}
