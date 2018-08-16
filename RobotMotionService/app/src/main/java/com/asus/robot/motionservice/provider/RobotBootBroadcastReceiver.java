package com.asus.robot.motionservice.provider;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.ContentValues;
import android.net.Uri;
import android.util.Log;
import android.database.Cursor;

public class RobotBootBroadcastReceiver extends BroadcastReceiver {

    private final static String TAG = RobotBootBroadcastReceiver.class.getSimpleName();
    private String MOTION_CONTENT_URI = "content://com.asus.robot.motionservice.provider/motionStatus";
    private Uri motionUri;  
	
	
    @Override
    public void onReceive(Context context, Intent intent) {
		
        if(intent.getAction().equals(Intent.ACTION_BOOT_COMPLETED)){
    
            motionUri = Uri.parse(MOTION_CONTENT_URI);
			
			ContentValues values = new ContentValues();					
			values.put("baseWheelLock", 0);
			values.put("avoidanceEnablement", 1);
            values.put("antiDroppingEnablement", 1);			
			
			String where = "id=?";
			String[] where_args = {"1"};
			context.getContentResolver().update(motionUri, values, where, where_args);
			
			Cursor cursor = context.getContentResolver().query(motionUri, new String[]{"id", "baseWheelLock", "avoidanceEnablement", "antiDroppingEnablement"}, null, null, null);
			cursor.moveToPosition(0);

			int baseWheelLock = cursor.getInt(1);
			int avoidanceEnablement = cursor.getInt(2);
			int antiDroppingEnablement = cursor.getInt(3);
			
			Log.i(TAG, String.format("Check -- onReceive(Context context, Intent intent) baseWheelLock: %d avoidanceEnablement: %d antiDroppingEnablement: %d", baseWheelLock, avoidanceEnablement, antiDroppingEnablement));

			cursor.close();			
					
		  
        }
		
    }
}