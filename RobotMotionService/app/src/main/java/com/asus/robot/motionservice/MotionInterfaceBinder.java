package com.asus.robot.motionservice;


import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import android.os.RemoteException;
import android.util.Log;

import com.asus.robot.motionservice.control.MotionAPI;
import com.asus.robot.motionservice.control.StatusParser;
import com.asus.robot.motionservice.control.constant.e_BumpingStatus;
import com.asus.robot.motionservice.control.constant.e_MotorNo;
import com.asus.robot.motionservice.control.constant.e_Sensor;
import com.asus.robot.motionservice.control.constant.e_rtn;
import com.asus.robot.motionservice.control.constant.e_AvoidMode;

import com.asus.robot.motionservice.RobotMotionService;
import com.asus.robot.motionservice.aidl.MotionInterface;
import com.asus.robot.motionservice.aidl.ICallBack;

import android.provider.Settings;
import android.database.ContentObserver;
import android.os.Handler;
import android.net.Uri;
import android.database.Cursor;
import android.content.ContentValues;
import com.asus.robot.motionservice.control.constant.e_Status;

public class MotionInterfaceBinder extends MotionInterface.Stub {
	
	private RobotMotionService robotMotionService;
	private final static String TAG = MotionInterfaceBinder.class.getSimpleName();
	public Uri motionUri;
	public String MOTION_CONTENT_URI = "content://com.asus.robot.motionservice.provider/motionStatus";
	public ContentObserver motionContentObserver = new ContentObserver(new Handler()) {
        @Override
        public void onChange(boolean selfChange, Uri uri) {

            Log.d(TAG, "Check -- onChange(boolean selfChange, Uri uri)");
            motionStatusChange();
        }
    };
    
	// AC Flag
    public boolean ACFlag = false;
	
	// Kidnapping Flag
    public boolean KidnappingFlag = false;
	
	// PerformPredefinedAction Flag 
    public boolean PerformPredefinedActionFlag = false;
	
	// FollowObject Flag 
    public boolean FollowObjectFlag = false;
	
	// StartLineFollower Flag 
    public boolean StartLineFollowerFlag = false;
	
	public final static int UP = 1, DOWN = 2, LEFT = 3, RIGHT = 4;
	
	// Robot speed level control
    public static float CONST_DEGREE_TO_RADIAN = (float) (Math.PI / 180);
    public float neckCtrlYawSpeedMax = CONST_DEGREE_TO_RADIAN*150, neckCtrlYawSpeedMin = CONST_DEGREE_TO_RADIAN*18, // No Yaw axis 
            neckCtrlPitchSpeedMax = CONST_DEGREE_TO_RADIAN*140, neckCtrlPitchSpeedMin = CONST_DEGREE_TO_RADIAN*14,
            baseMoveSpeedMax = 0.3f, baseMoveSpeedMin = 0.1f,
			baseMoveSpeedMaxWithoutIR = 0.6f, baseMoveSpeedMinWithoutIR = 0.1f,
            baseRotateSpeedMax = CONST_DEGREE_TO_RADIAN*200, baseRotateSpeedMin = CONST_DEGREE_TO_RADIAN*30,
			baseRotateSpeedMaxWithoutIR = CONST_DEGREE_TO_RADIAN*270, baseRotateSpeedMinWithoutIR = CONST_DEGREE_TO_RADIAN*30,
            neckCtrlYawLeftMax = CONST_DEGREE_TO_RADIAN*45, neckCtrlYawRightMax = -CONST_DEGREE_TO_RADIAN*45, // No Yaw axis
            neckCtrlPitchUpMax = CONST_DEGREE_TO_RADIAN*50, neckCtrlPitchDownMax = -CONST_DEGREE_TO_RADIAN*10;
    public int neckCtrlSpeedLevelNum = 9, baseSpeedLevelNum = 2, baseSpeedLevelNumWithoutIR = 5;

    public float neckCtrlYawSpeedLevelUnit = (neckCtrlYawSpeedMax - neckCtrlYawSpeedMin) / neckCtrlSpeedLevelNum,
            neckCtrlPitchSpeedLevelUnit = (neckCtrlPitchSpeedMax - neckCtrlPitchSpeedMin) / neckCtrlSpeedLevelNum,
            baseMoveSpeedLevelUnit = (baseMoveSpeedMax - baseMoveSpeedMin) / baseSpeedLevelNum,
			baseMoveSpeedLevelUnitWithoutIR = (baseMoveSpeedMaxWithoutIR - baseMoveSpeedMinWithoutIR) / baseSpeedLevelNumWithoutIR,
            baseRotateSpeedLevelUnit = (baseRotateSpeedMax - baseRotateSpeedMin) / baseSpeedLevelNum,
			baseRotateSpeedLevelUnitWithoutIR = (baseRotateSpeedMaxWithoutIR - baseRotateSpeedMinWithoutIR) / baseSpeedLevelNumWithoutIR;

    public float[][] neckSpeedLevelArray = { {neckCtrlYawSpeedMin, neckCtrlPitchSpeedMin},
            {neckCtrlYawSpeedMin + neckCtrlYawSpeedLevelUnit*1, neckCtrlPitchSpeedMin + neckCtrlPitchSpeedLevelUnit*2},
            {neckCtrlYawSpeedMax , neckCtrlPitchSpeedMax}};
			

    public float[][] baseSpeedLevelArray =  { {baseMoveSpeedMin, baseRotateSpeedMin},
            {baseMoveSpeedMin + baseMoveSpeedLevelUnitWithoutIR*1, baseRotateSpeedMin + baseRotateSpeedLevelUnitWithoutIR*1},
            {baseMoveSpeedMin + baseMoveSpeedLevelUnitWithoutIR*2, baseRotateSpeedMin + baseRotateSpeedLevelUnitWithoutIR*2}};
			
    public float[][] baseSpeedLevelArrayWithoutIR =  { {baseMoveSpeedMinWithoutIR, baseRotateSpeedMinWithoutIR},
            {baseMoveSpeedMinWithoutIR + baseMoveSpeedLevelUnitWithoutIR*1, baseRotateSpeedMinWithoutIR + baseRotateSpeedLevelUnitWithoutIR*1},
            {baseMoveSpeedMinWithoutIR + baseMoveSpeedLevelUnitWithoutIR*2, baseRotateSpeedMinWithoutIR + baseRotateSpeedLevelUnitWithoutIR*2},
            {baseMoveSpeedMinWithoutIR + baseMoveSpeedLevelUnitWithoutIR*3, baseRotateSpeedMinWithoutIR + baseRotateSpeedLevelUnitWithoutIR*3},
            {baseMoveSpeedMinWithoutIR + baseMoveSpeedLevelUnitWithoutIR*4, baseRotateSpeedMinWithoutIR + baseRotateSpeedLevelUnitWithoutIR*4},
            {baseMoveSpeedMaxWithoutIR, baseRotateSpeedMaxWithoutIR}};		
	
	public MotionInterfaceBinder(RobotMotionService robotMotionService) {
            this.robotMotionService = robotMotionService;
    }
	
	private void motionStatusChange() {

        Cursor cursor = robotMotionService.getApplicationContext().getContentResolver().query(motionUri, new String[]{"id", "baseWheelLock", "avoidanceEnablement", "antiDroppingEnablement"}, null, null, null);
        cursor.moveToPosition(0);

        int baseWheelLock = cursor.getInt(1);
		int avoidanceEnablement = cursor.getInt(2);
		int antiDroppingEnablement = cursor.getInt(3);
		
        Log.i(TAG, String.format("Check -- motionStatus baseWheelLock: %d avoidanceEnablement: %d antiDroppingEnablement: %d", baseWheelLock, avoidanceEnablement, antiDroppingEnablement));

        cursor.close();
    }
	
	
	public void updateBaseWheelStatusInDB(boolean enabled){

        ContentValues values = new ContentValues();
		
		if (enabled == true) 		
        	values.put("baseWheelLock", 1);
        else 
			values.put("baseWheelLock", 0); 
		
        String where = "id=?";
        String[] where_args = {"1"};
        robotMotionService.getApplicationContext().getContentResolver().update(motionUri, values, where, where_args);
        Log.i(TAG, String.format("Check -- updateBaseWheelStatusInDB(boolean enabled) enabled: %b", enabled));

    }

	private void updateAvoidanceStatusInDB(boolean enabled){

        ContentValues values = new ContentValues();
		
        if (enabled == true) 		
        	values.put("avoidanceEnablement", 1);
        else 
			values.put("avoidanceEnablement", 0); 
		
        String where = "id=?";
        String[] where_args = {"1"};
        robotMotionService.getApplicationContext().getContentResolver().update(motionUri, values, where, where_args);
		Log.i(TAG, String.format("Check -- updateAvoidanceStatusInDB(boolean enabled) enabled: %b", enabled));

    }

    private boolean getAvoidanceStatusInDB(){

		Cursor cursor = this.robotMotionService.getApplicationContext().getContentResolver().query(motionUri, new String[]{"id", "baseWheelLock", "avoidanceEnablement", "antiDroppingEnablement"}, null, null, null);
		cursor.moveToPosition(0);
		
		boolean returnValue = false;

		int avoidanceEnablement = cursor.getInt(2);
		Log.i(TAG, String.format("Check -- getAvoidanceStatusInDB() avoidanceEnablement: %d", avoidanceEnablement));
		if (avoidanceEnablement == 1) {
			returnValue = true;
			Log.d(TAG, "Check -- getAvoidanceStatusInDB() avoidanceEnablement == 1");
		} else if (avoidanceEnablement == 0) {
			returnValue = false;
			Log.d(TAG, "Check -- getAvoidanceStatusInDB() avoidanceEnablement == 0");
		} else {
			Log.d(TAG, "Check -- getAvoidanceStatusInDB() avoidanceEnablement is not 1 or 0");
		}

		cursor.close();
		
	    return returnValue;

    }
	
	private void updateAntiDroppingStatusInDB(boolean enabled){

        ContentValues values = new ContentValues();
		
        if (enabled == true) 		
        	values.put("antiDroppingEnablement", 1);
        else 
			values.put("antiDroppingEnablement", 0); 
		
        String where = "id=?";
        String[] where_args = {"1"};
        robotMotionService.getApplicationContext().getContentResolver().update(motionUri, values, where, where_args);
		Log.i(TAG, String.format("Check -- updateAntiDroppingStatusInDB(boolean enabled) enabled: %b", enabled));

    }

    private boolean getAntiDroppingStatusInDB(){

		Cursor cursor = this.robotMotionService.getApplicationContext().getContentResolver().query(motionUri, new String[]{"id", "baseWheelLock", "avoidanceEnablement", "antiDroppingEnablement"}, null, null, null);
		cursor.moveToPosition(0);
		
		boolean returnValue = false;

		int antiDroppingEnablement = cursor.getInt(3);
		Log.i(TAG, String.format("Check -- getAntiDroppingStatusInDB() antiDroppingEnablement: %d", antiDroppingEnablement));
		if (antiDroppingEnablement == 1) {
			returnValue = true;
			Log.d(TAG, "Check -- getAntiDroppingStatusInDB() antiDroppingEnablement == 1");
		} else if (antiDroppingEnablement == 0) {
			returnValue = false;
			Log.d(TAG, "Check -- getAntiDroppingStatusInDB() antiDroppingEnablement == 0");
		} else {
			Log.d(TAG, "Check -- getAntiDroppingStatusInDB() antiDroppingEnablement is not 1 or 0");
		}

		cursor.close();
		
	    return returnValue;

    }
		
	/**
	 * Add a CallBack
	 */
	@Override
    public void registerCallback(ICallBack cb) {

        Log.i(TAG, "Check -- registerCallback(ICallBack cb)");
               
    }

	/**
	 * Remove a CallBack
	 */		
    @Override
    public void unregisterCallback(ICallBack cb) {

        Log.i(TAG, "Check -- unregisterCallback(ICallBack cb)");
               
    }
		
	/**
	 * Stop the motor absolutely according to the MotorNo
	 *
	 * @param motorNo defined in "e_MotorNo"
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int Stop(int motorNo, float stopTime) throws RemoteException {

		Log.i(TAG, String.format("Start -- Stop(int motorNo, float stopTime) motorNo: %d stopTime: %3.5f ACFlag: %b", motorNo, stopTime, ACFlag));

		int returnValue = this.robotMotionService.getMotionAPI().StopBridge(motorNo, stopTime);
		if (motorNo == 4) updateBaseWheelStatusInDB(true);
		if (motorNo == -4) updateBaseWheelStatusInDB(false);
		
		Log.i(TAG, String.format("End -- Stop(int motorNo, float stopTime) motorNo: %d stopTime: %3.5f returnValue: %d ACFlag: %b", motorNo, stopTime, returnValue, ACFlag));
		return returnValue;

	}

	/**
	 * Control neck joints in yaw and pitch directions
	 *
	 * @param yawAngle   Head rotation in yaw (radian)
	 * @param yawTime    Time interval in yaw (sec)
	 * @param pitchAngle Head rotation in pitch (radian)
	 * @param pitchTime  Time interval in pitch (sec)
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) {

		Log.i(TAG, String.format("Start -- ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) yawAngle: %3.5f yawTime: %3.5f pitchAngle: %3.5f pitchTime: %3.5f ACFlag: %b", yawAngle, yawTime, pitchAngle, pitchTime, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if ((pitchAngle > neckCtrlPitchUpMax) || (pitchAngle < neckCtrlPitchDownMax)) {
			Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) pitchAngle: %3.5f", pitchAngle));
			return e_rtn.FailOutOfBounds;
		}

		float[] SensorData = this.robotMotionService.getSensorData();
		float[] jointAngle = new float[]{(float) SensorData[e_Sensor.NeckYawEnc], (float) SensorData[e_Sensor.NeckPitchEnc]};

		float pitchAngleRadiansDiff = pitchAngle - jointAngle[1];
		pitchAngleRadiansDiff =  Math.abs(pitchAngleRadiansDiff);
		
		float neckCtrlPitchSpeedUser = pitchAngleRadiansDiff / pitchTime;
							
		if ((neckCtrlPitchSpeedUser > neckCtrlPitchSpeedMax) || (neckCtrlPitchSpeedUser < neckCtrlPitchSpeedMin)) {
			Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) neckCtrlPitchSpeedUser: %3.5f", neckCtrlPitchSpeedUser));
			return e_rtn.FailOutOfBounds;
		}
		
		Log.i(TAG, String.format("Check -- mMotionAPI.ctrlNeckJointBridge(yawAngle, yawTime, pitchAngle, pitchTime) yawAngle: %3.5f yawTime: %3.5f pitchAngle: %3.5f pitchTime: %3.5f ACFlag: %b", yawAngle, yawTime, pitchAngle, pitchTime, ACFlag));
		int returnValue = this.robotMotionService.getMotionAPI().ctrlNeckJointBridge(0, 0, pitchAngle, pitchTime);
		
		Log.i(TAG, String.format("End -- ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) yawAngle: %3.5f yawTime: %3.5f pitchAngle: %3.5f pitchTime: %3.5f returnValue: %d ACFlag: %b", yawAngle, yawTime, pitchAngle, pitchTime, returnValue, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		

		return returnValue;

	}

	/**
	 * Control the neck rotation in yaw and pitch directions
	 *
	 * @param yawVel
	 * @param pitchVel
	 * @return
	 * @throws RemoteException
	 */
	@Override
	public int ctrlNeckVel(float yawVel, float pitchVel) throws RemoteException {

		Log.i(TAG, String.format("Start -- ctrlNeckVel(float yawVel, float pitchVel) yawVel:  %3.5f pitchVel: %3.5f ACFlag: %b", yawVel, pitchVel, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- ctrlNeckVel(float yawVel, float pitchVel) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		

		int returnValue =  this.robotMotionService.getMotionAPI().ctrlNeckVelBridge(0, pitchVel);
		
		Log.i(TAG, String.format("End -- ctrlNeckVel(float yawVel, float pitchVel) yawVel:  %3.5f pitchVel: %3.5f returnValue: %d ACFlag: %b", yawVel, pitchVel, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- ctrlNeckVel(float yawVel, float pitchVel) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	/**
	 * Drive the base toward a direction in speed control. (Each time the velocity of the base will increase/decrease (vx, wz) = (0.025 m/sec, 0.314 rad/sec))
	 * The vx is linear_velocity in (m/s), wz is angular_velocity (rad/s).  The max. velocity is limited by 0.4 m/sec, and the max. rotational speed is limited by 3.14 rad/sec
	 *
	 * @param dir 0: Stop, 1: Forward, 2: Backward, 3: TurnLeft, 4: TurnRight;
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int remoteCtrlBase(int dir) throws RemoteException {

		Log.i(TAG, String.format("Start -- remoteCtrlBase(int dir) dir: %d ACFlag: %b", dir, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- remoteCtrlBase(int dir) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- remoteCtrlBase(int dir) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1); 
		Log.i(TAG, String.format("Check -- remoteCtrlBase(int dir) zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		int returnValue;  
		if (zmc_obstacle_avoidance == 1) {

				 if (getAvoidanceStatusInDB()) {					 
						returnValue = this.robotMotionService.getMotionAPI().remoteCtrlBaseBridge(dir, e_AvoidMode.Normal);
						Log.i(TAG, String.format("Check -- remoteCtrlBase(int dir) e_AvoidMode.Normal"));    
					 
				 } else {					 
						returnValue = this.robotMotionService.getMotionAPI().remoteCtrlBaseBridge(dir, e_AvoidMode.ByPass);
						Log.i(TAG, String.format("Check -- remoteCtrlBase(int dir) e_AvoidMode.ByPass"));    
				 }		
 
		} 
		else { 

				 if (getAvoidanceStatusInDB()) {					 
						returnValue = this.robotMotionService.getMotionAPI().remoteCtrlBaseBridge(dir, e_AvoidMode.Normal);
						Log.i(TAG, String.format("Check -- remoteCtrlBase(int dir) e_AvoidMode.Normal"));    
					 
				 } else {					 
						returnValue = this.robotMotionService.getMotionAPI().remoteCtrlBaseBridge(dir, e_AvoidMode.ByPass);
						Log.i(TAG, String.format("Check -- remoteCtrlBase(int dir) e_AvoidMode.ByPass"));    
				 }		
		
		}
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- remoteCtrlBase(int dir) dir: %d returnValue: %d ACFlag: %b", dir, returnValue, ACFlag));
	
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- remoteCtrlBase(int dir) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}	
		
		return returnValue;

	}

	/**
	 * Drive the base with a relative distance/angle (x, y, theta) in cartesian coordinate
	 *
	 * @param relX     relative distance (m) in x-axis direction
	 * @param relY     relative distance (m) in y-axis direction
	 * @param relTheta relative rotational angle (radian) in z-axis direction
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int relMoveTo(float relX, float relY, float relTheta) throws RemoteException {

		Log.i(TAG, String.format("Start -- relMoveTo(float relX, float relY, float relTheta) relX: %3.5f relY: %3.5f relTheta: %3.5f ACFlag: %b ", relX, relY, relTheta, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- relMoveTo(float relX, float relY, float relTheta) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- relMoveTo(float relX, float relY, float relTheta) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1);
		Log.i(TAG, String.format("Check -- relMoveTo(float relX, float relY, float relTheta) zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		// block the command that under the tolerance of MCU
		int returnValue = this.robotMotionService.getMotionAPI().blockNonsenseCommand(relX, relY, relTheta, 0);
		if(returnValue == e_rtn.Pass){
		   if (zmc_obstacle_avoidance == 1) {
			   
				 if (getAvoidanceStatusInDB()) {					 
					   returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.Normal);
					   Log.i(TAG, String.format("Check -- relMoveTo(float relX, float relY, float relTheta) e_AvoidMode.Normal"));
					 
				 } else {					 
					   returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.ByPass);
					   Log.i(TAG, String.format("Check -- relMoveTo(float relX, float relY, float relTheta) e_AvoidMode.ByPass"));
				 }					   
			   
		   }
		   else {
				 if (getAvoidanceStatusInDB()) {					 
					   returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.Normal);
					   Log.i(TAG, String.format("Check -- relMoveTo(float relX, float relY, float relTheta) e_AvoidMode.Normal"));
					 
				 } else {					 
					   returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.ByPass);
					   Log.i(TAG, String.format("Check -- relMoveTo(float relX, float relY, float relTheta) e_AvoidMode.ByPass"));
				 }	
		   }
		}else if(returnValue == e_rtn.BlockCommand){
			returnValue = e_rtn.Pass;
		}
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- relMoveTo(float relX, float relY, float relTheta) relX: %3.5f relY: %3.5f relTheta: %3.5f returnValue: %d ACFlag: %b", relX, relY, relTheta, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- relMoveTo(float relX, float relY, float relTheta) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	/**
	 * Move a relative distance in polar coordinate (requested by Darren)
	 *
	 * @param relRho   relative distance (m)
	 * @param relAlpha relative rotational angle (radian) in z-axis direction
	 * @param relBeta  relative heading direction (radian) in z-axis direction
	 * @return true/false
	 */
	@Override
	public int relMoveToPolar(float relRho, float relAlpha, float relBeta) {

		Log.i(TAG, String.format("Start -- relMoveToPolar(float relRho, float relAlpha, float relBeta) relRho: %3.5f relAlpha: %3.5f relBeta: %3.5f ACFlag: %b", relRho, relAlpha, relBeta, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- relMoveToPolar(float relRho, float relAlpha, float relBeta) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- relMoveToPolar(float relRho, float relAlpha, float relBeta) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int returnValue = 0;
		// updateBaseWheelStatusInDB(true);
		
		Log.i(TAG, String.format("End -- relMoveToPolar(float relRho, float relAlpha, float relBeta) relRho: %3.5f relAlpha: %3.5f relBeta: %3.5f returnValue: %d ACFlag: %b", relRho, relAlpha, relBeta, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- relMoveToPolar(float relRho, float relAlpha, float relBeta) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}
		
		return returnValue;

	}

	/**
	 * Move from current position (xA, yA, thetaA) to a target (xB, yB, thetaB) based on the path-finding algorithm.
	 *
	 * @param ixA     current location of the robot in x-axis direction (m)
	 * @param iyA     current location of the robot in y-axis direction (m)
	 * @param ithetaA current heading direction of the robot (radian)
	 * @param ixB     target position of the robot in x-axis direction (m)
	 * @param iyB     target position of the robot in y-axis direction (m)
	 * @param ithetaB target heading direction of the robot (radian)
	 * @return >0 Pass; <0 FailsendCommand
	 */
	@Override
	public int goFromAToB(float ixA,float iyA, float ithetaA, float ixB, float iyB, float ithetaB) throws RemoteException {

		// firstLaunch();
		Log.i(TAG, String.format("Start -- goFromAToB(float ixA, float iyA, float ithetaA, float ixB, float iyB, float ithetaB)"));
		Log.i(TAG, String.format("ixA: %3.5f iyA: %3.5f ithetaA: %3.5f ixB: %3.5f iyB: %3.5f ithetaB: %3.5f ACFlag: %b", ixA , iyA, ithetaA, ixB, iyB, ithetaB, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- goFromAToB(float ixA,float iyA, float ithetaA, float ixB, float iyB, float ithetaB) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- goFromAToB(float ixA,float iyA, float ithetaA, float ixB, float iyB, float ithetaB) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int returnValue = 0;
		// updateBaseWheelStatusInDB(true);

		Log.i(TAG, String.format("End -- goFromAToB(float ixA, float iyA, float ithetaA, float ixB, float iyB, float ithetaB)"));
		Log.i(TAG, String.format("ixA: %3.5f iyA: %3.5f ithetaA: %3.5f ixB: %3.5f iyB: %3.5f ithetaB: %3.5f returnValue: %d ACFlag: %b", ixA , iyA, ithetaA, ixB, iyB, ithetaB, returnValue, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- goFromAToB(float ixA,float iyA, float ithetaA, float ixB, float iyB, float ithetaB) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	/**
	 * Send a byte-array command given by user to MCU. This command is not used or defined in MotionService.
	 *
	 * @param CmdID   Command ID defined by MCU
	 * @param CmdSize Command size of the transmitted data
	 * @param CmdData Command data in byte array (less than 10 bytes) defined in MCU
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int directSend(int CmdID, int CmdSize, byte[] CmdData) throws RemoteException {

		Log.i(TAG, String.format("Start --directSend(int CmdID, int CmdSize, byte[] CmdData) CmdID: %d CmdSize: %d ACFlag: %b", CmdID, CmdSize, ACFlag));

		int returnValue = 0;
		
		Log.i(TAG, String.format("End -- directSend(int CmdID, int CmdSize, byte[] CmdData) CmdID: %d CmdSize: %d returnValue: %d ACFlag: %b", CmdID, CmdSize, returnValue, ACFlag));
		return returnValue;

	}

	/**
	 * Track the user by rotating head/base without locomotion. The location of the user is calculated by vision system
	 *
	 * @param cvYawAngle   the angle of the user in yaw direction in the image (radian)
	 * @param cvPitchAngle the angle of the user in pitch direction in the image (radian)
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int trackUser(float cvYawAngle, float cvPitchAngle) throws RemoteException {

		Log.i(TAG, String.format("Start -- trackUser(float cvYawAngle, float cvPitchAngle) cvYawAngle: %3.5f cvPitchAngle: %3.5f ACFlag: %b ", cvYawAngle, cvPitchAngle, ACFlag));
		
	    if (KidnappingFlag == true) {
		    Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- trackUser(float cvYawAngle, float cvPitchAngle) KidnappingFlag: %b", KidnappingFlag));
		    return e_rtn.FailDropIR_Lifted;

	    }
	
		int returnValue = this.robotMotionService.getMotionAPI().trackUserBridge(cvYawAngle, cvPitchAngle, ACFlag);
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- trackUser(float cvYawAngle, float cvPitchAngle) cvYawAngle: %3.5f cvPitchAngle: %3.5f returnValue: %d ACFlag: %b", cvYawAngle, cvPitchAngle, returnValue, ACFlag));
		
	    if (KidnappingFlag == true) {
            Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- trackUser(float cvYawAngle, float cvPitchAngle) KidnappingFlag: %b", KidnappingFlag));
            returnValue = e_rtn.FailDropIR_Lifted;

        }
		
		return returnValue;

	}

	/**
	 * Follow the user by moving the base instead of rotating its head
	 *
	 * @param cvRadius     the location of the user in Radius direction in image coordinate (m)
	 * @param cvYawAngle   the location of the user in Yaw direction in image coordinate (radian)
	 * @param cvPitchAngle the location of the user in Pitch direction in image coordinate (radian)
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int followUser(float cvYawAngle, float cvPitchAngle, float cvRadius, boolean PersonDetectFlag) throws RemoteException {

		Log.i(TAG, String.format("Start -- followUser(float cvYawAngle, float cvPitchAngle, float cvRadius, boolean PersonDetectFlag)"));
		Log.i(TAG, String.format("cvYawAngle: %3.5f cvPitchAngle: %3.5f cvRadius: %3.5f PersonDetectFlag: %b ACFlag: %b", cvYawAngle, cvPitchAngle, cvRadius, PersonDetectFlag, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- followUser(float cvYawAngle, float cvPitchAngle, float cvRadius, boolean PersonDetectFlag) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- followUser(float cvYawAngle, float cvPitchAngle, float cvRadius, boolean PersonDetectFlag) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int returnValue = this.robotMotionService.getMotionAPI().followUserBridge(cvYawAngle, cvPitchAngle, cvRadius, PersonDetectFlag, ACFlag);
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- followUser(float cvYawAngle, float cvPitchAngle, float cvRadius, boolean PersonDetectFlag)"));
		Log.i(TAG, String.format("cvYawAngle: %3.5f cvPitchAngle: %3.5f cvRadius: %3.5f PersonDetectFlag: %b returnValue: %d ACFlag: %b", cvYawAngle, cvPitchAngle, cvRadius, PersonDetectFlag, returnValue, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- followUser(float cvYawAngle, float cvPitchAngle, float cvRadius, boolean PersonDetectFlag) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	/**
	 * Perform the specific action for head rotation in yaw and pitch directions
	 *
	 * @param ItemNo
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int controlNeckSpecificAction(int ItemNo) throws RemoteException {

		Log.i(TAG, String.format("Start -- controlNeckSpecificAction(int ItemNo) ItemNo: %d ACFlag: %b", ItemNo, ACFlag));
		
		int returnValue = 0;
		
		Log.i(TAG, String.format("End -- controlNeckSpecificAction(int ItemNo) ItemNo: %d returnValue: %d ACFlag: %b", ItemNo, returnValue, ACFlag));
		return returnValue;

	}

	/**
	 * @param ItemNo
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int controlBaseSpecificAction(int ItemNo) throws RemoteException {

		Log.i(TAG, String.format("Start -- controlBaseSpecificAction(int ItemNo) ItemNo: %d ACFlag: %b", ItemNo, ACFlag));
		
		int returnValue = 0;
		
		Log.i(TAG, String.format("End -- controlBaseSpecificAction(int ItemNo) ItemNo: %d returnValue: %d ACFlag: %b", ItemNo, returnValue, ACFlag));
		return returnValue;

	}

	@Override
	public int controlSpecificActionStop(boolean CanStop) throws RemoteException {

		Log.i(TAG, String.format("Start -- controlSpecificActionStop(boolean CanStop)  CanStop: %b ACFlag: %b", CanStop, ACFlag));
		
		int returnValue = this.robotMotionService.getMotionAPI().controlSpecificActionStopBridge(CanStop);
		
		Log.i(TAG, String.format("End -- controlSpecificActionStop(boolean CanStop) CanStop: %b returnValue: %d ACFlag: %b", CanStop, returnValue, ACFlag));
		return returnValue;

	}

	/**
	 * Trajectory planning by 3 order polynomial
	 *
	 * @param Num
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int TrajectoryPlanning(int Num) throws RemoteException {

		Log.i(TAG, String.format("Start -- TrajectoryPlanning(int Num) Num: %d ACFlag: %b", Num, ACFlag));
		
		int returnValue = 0;
		Log.i(TAG, String.format("End -- TrajectoryPlanning(int Num) Num: %d returnValue: %d ACFlag: %b", Num, returnValue, ACFlag));
		
		return returnValue;

	}

	/**
	 * Update the specific parameter from MCU
	 *
	 * @param CmdID
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int getParameters(int CmdID, int Type) throws RemoteException {

		Log.i(TAG, String.format("Start -- getParameters(int CmdID, int Type) CmdID: %d Type: %d ACFlag: %b", CmdID, Type, ACFlag));

		int returnValue = 0;
		Log.i(TAG, String.format("End -- getParameters(int CmdID, int Type) CmdID: %d  Type: %d returnValue: %d ACFlag: %b", CmdID, Type, returnValue, ACFlag));

		return returnValue;

	}

	/**
	 * Adjust the gain parameter of the followUser
	 *
	 * @param CmdID
	 * @param CmdData
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int setParameters(int CmdID, float[] CmdData) throws RemoteException {

		Log.i(TAG, String.format("Start -- setParameters(int CmdID, float[] CmdData) CmdID: %d ACFlag: %b", CmdID, ACFlag));

		int returnValue = 0;
		Log.i(TAG, String.format("End -- setParameters(int CmdID, float[] CmdData) CmdID: %d returnValue: %d ACFlag: %b", CmdID, returnValue, ACFlag));

		return  returnValue;

	}

	/**
	 * @param PosY
	 * @param PosZ
	 * @param time
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int smoothInTask(float PosY, float PosZ, float time) throws RemoteException {

		Log.i(TAG, String.format("Start -- smoothInTask(float PosY, float PosZ, float time) PosY: %3.5f PosZ: %3.5f time: %3.5f ACFlag: %b", PosY, PosZ, time, ACFlag));

		int returnValue =  0;
		Log.i(TAG, String.format("End -- smoothInTask(float PosY, float PosZ, float time) PosY: %3.5f PosZ: %3.5f time: %3.5f returnValue: %d ACFlag: %b", PosY, PosZ, time, returnValue, ACFlag));

		return returnValue;

	}

	/**
	 * @param DockingFlag
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int dockingStart(boolean DockingFlag) throws RemoteException {

		Log.i(TAG, String.format("Start -- dockingStart(boolean DockingFlag) DockingFlag: %b ACFlag: %b", DockingFlag, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- dockingStart(boolean DockingFlag) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		

		int returnValue = 0;
		Log.i(TAG, String.format("End -- dockingStart(boolean DockingFlag) DockingFlag: %b returnValue: %d ACFlag: %b", DockingFlag, returnValue, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- dockingStart(boolean DockingFlag) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	@Override
	public int BasePosCtrl(float X, float Y, float Theta, float Time) throws RemoteException {

		Log.i(TAG, String.format("Start -- BasePosCtrl(float X, float Y, float Theta, float Time) X: %3.5f Y: %3.5f Theta: %3.5f Time: %3.5f ACFlag: %b", X, Y, Theta, Time, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- BasePosCtrl(float X, float Y, float Theta, float Time) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- BasePosCtrl(float X, float Y, float Theta, float Time) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		float thetaABS =  Math.abs(Theta);
		double xDouble = (double) X;
		xDouble  = Math.abs(xDouble);
		double yDouble = (double) Y;
		yDouble  = Math.abs(yDouble);

		float distance = (float)  Math.sqrt (((xDouble*xDouble) + (yDouble*yDouble)));

		float baseMoveSpeedUser = distance / Time,
				baseRotateSpeedUser = thetaABS / Time;

		if ( getAntiDroppingStatusInDB() ) {
			
			if (distance != 0.0f) {
				
				if ((baseMoveSpeedUser > baseMoveSpeedMax) || (baseMoveSpeedUser < baseMoveSpeedMin)) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrl(float X, float Y, float Theta, float Time) ACFlag: %b baseMoveSpeedUser: %3.5f", ACFlag, baseMoveSpeedUser));
					return e_rtn.FailOutOfBounds;
				}
				
			} else {
				
				if ((baseRotateSpeedUser > baseRotateSpeedMax) || (baseRotateSpeedUser < baseRotateSpeedMin)) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrl(float X, float Y, float Theta, float Time) ACFlag: %b baseRotateSpeedUser: %3.5f", ACFlag, baseRotateSpeedUser));
					return e_rtn.FailOutOfBounds;
				}				

			}
				
		} else {

			if (distance != 0.0f) {
				
				if ((baseMoveSpeedUser > baseMoveSpeedMaxWithoutIR) || (baseMoveSpeedUser < baseMoveSpeedMinWithoutIR)) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrl(float X, float Y, float Theta, float Time) ACFlag: %b baseMoveSpeedUser: %3.5f", ACFlag, baseMoveSpeedUser));
					return e_rtn.FailOutOfBounds;
				}
				
			} else {
				
				if ((baseRotateSpeedUser > baseRotateSpeedMaxWithoutIR) || (baseRotateSpeedUser < baseRotateSpeedMinWithoutIR)) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrl(float X, float Y, float Theta, float Time) ACFlag: %b baseRotateSpeedUser: %3.5f", ACFlag, baseRotateSpeedUser));
					return e_rtn.FailOutOfBounds;
				}				

			}
		
		} 				
				
		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1);
		Log.i(TAG, String.format("Check -- BasePosCtrl(float X, float Y, float Theta, float Time) zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		Log.i(TAG, String.format("Check -- mMotionAPI.basePosCtrlBridge(X, Y, Theta, Time) X: %3.5f Y: %3.5f Theta: %3.5f Time: %3.5f ACFlag: %b", X, Y, Theta, Time, ACFlag));

		int returnValue;
		if (zmc_obstacle_avoidance == 1) {

				 if (getAvoidanceStatusInDB()) {					 
						returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.Normal);
						Log.i(TAG, String.format("Check -- BasePosCtrl(float X, float Y, float Theta, float Time) e_AvoidMode.Normal"));
					 
				 } else {					 
						returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.ByPass);
						Log.i(TAG, String.format("Check -- BasePosCtrl(float X, float Y, float Theta, float Time) e_AvoidMode.ByPass")); 
				 }	
		

		}
		else {
				 if (getAvoidanceStatusInDB()) {					 
						returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.Normal);
						Log.i(TAG, String.format("Check -- BasePosCtrl(float X, float Y, float Theta, float Time) e_AvoidMode.Normal"));
					 
				 } else {					 
						returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.ByPass);
						Log.i(TAG, String.format("Check -- BasePosCtrl(float X, float Y, float Theta, float Time) e_AvoidMode.ByPass")); 
				 }	
		}

		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- BasePosCtrl(float X, float Y, float Theta, float Time) X: %3.5f Y: %3.5f Theta: %3.5f Time: %3.5f returnValue: %d ACFlag: %b", X, Y, Theta, Time, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
            Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- BasePosCtrl(float X, float Y, float Theta, float Time) KidnappingFlag: %b", KidnappingFlag));
            returnValue = e_rtn.FailDropIR_Lifted;

        }
		
		return returnValue;

	}

	/**
	 * Turn on/off the obstacle-avoidance algorithm
	 *
	 * @param AvoidanceMode 0x00 : Bypass the obstacle-avoidance algorithm ;
	 *                      0x01 : Turn on the obstacle-avoidance algorithm ;
	 *                      0x02 : Stop if detect obstacle ;
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int setAvoidanceMode(int AvoidanceMode) throws RemoteException {

		Log.i(TAG, String.format("Start -- setAvoidanceMode(int AvoidanceMode) AvoidanceMode: %d ACFlag: %b", AvoidanceMode, ACFlag));

		// int returnValue =  this.robotMotionService.getMotionAPI().setAvoidanceModeBridge(AvoidanceMode);
		int returnValue = 0;
		
		Log.i(TAG, String.format("End -- setAvoidanceMode(int AvoidanceMode) AvoidanceMode: %d returnValue: %d ACFlag: %b", AvoidanceMode, returnValue, ACFlag));
		return returnValue;

	}


	@Override
	public String getVersionNO() throws RemoteException {

	    Log.i(TAG, String.format("Start -- getVersionNO() ACFlag: %b", ACFlag));  
		String serviceVerName = "DEFAULT";
		try {
			PackageInfo mPackageInfo = this.robotMotionService.getPackageManager().getPackageInfo(this.robotMotionService.getPackageName(), 0);
			serviceVerName = mPackageInfo.versionName;
			Log.i(TAG, String.format("Check -- MotionServiceBeta version Name: %s", serviceVerName));
		} catch (PackageManager.NameNotFoundException e) {
			e.printStackTrace();
		}
	
		String returnValue = serviceVerName;
		
		Log.i(TAG, String.format("End -- getVersionNO() returnValue: %s ACFlag: %b", returnValue, ACFlag));
		return returnValue;

	}

	@Override
	public int resetOdometry(float X, float Y, float Theta) throws RemoteException {

		Log.i(TAG, String.format("Start -- resetOdometry(float X, float Y, float Theta) X: %3.5f Y: %3.5f Theta: %3.5f ACFlag: %b", X, Y, Theta, ACFlag));

		float [] CmdData = {X, Y, Theta};   // (m, m, rad)
		int returnValue = this.robotMotionService.getMotionAPI().setOdometryBridge(CmdData);
		
		Log.i(TAG, String.format("End -- resetOdometry(float X, float Y, float Theta) X: %3.5f Y: %3.5f Theta: %3.5f returnValue: %d ACFlag: %b", X, Y, Theta, returnValue, ACFlag));
		return returnValue;

	}

	@Override
	public int remoteCtrlNeck(int dir) throws RemoteException {

		Log.i(TAG, String.format("Start -- remoteCtrlNeck(int dir) dir: %d ACFlag: %b", dir, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- remoteCtrlNeck(int dir) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}

		float stepYawVel = 0.1745f * 2, stepPitchVel = 0.1745f * 2;
		this.robotMotionService.yawVel = 0;
		this.robotMotionService.pitchVel = 0;
		switch (dir) {
			case UP:
				this.robotMotionService.pitchVel = stepPitchVel;
				break;
			case DOWN:
				this.robotMotionService.pitchVel = -stepPitchVel;
				break;
			case LEFT:
				this.robotMotionService.yawVel = 0;
				break;
			case RIGHT:
				this.robotMotionService.yawVel = 0;
				break;
			default:
				break;
		}
		
		Log.i(TAG, String.format("Check -- mMotionAPI.ctrlNeckVelBridge(yawVel, pitchVel) yawVel: %3.5f pitchVel: %3.5f ACFlag: %b", this.robotMotionService.yawVel, this.robotMotionService.pitchVel, ACFlag));
		int returnValue = this.robotMotionService.getMotionAPI().ctrlNeckVelBridge(0, this.robotMotionService.pitchVel);
		
		Log.i(TAG, String.format("End -- remoteCtrlNeck(int dir) dir: %d returnValue: %d ACFlag: %b", dir, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
            Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- remoteCtrlNeck(int dir) KidnappingFlag: %b", KidnappingFlag));
            returnValue = e_rtn.FailDropIR_Lifted;

        }
		
		return  returnValue;

	}

	@Override
	public int  setBaseVelocity(float velocityMax) throws RemoteException {

		Log.i(TAG, String.format("Start -- setBaseVelocity(float velocityMax) velocityMax: %3.5f ACFlag: %b", velocityMax, ACFlag));
		
		if ( getAntiDroppingStatusInDB() ) {
			
				if ((velocityMax > baseMoveSpeedMax) || (velocityMax < baseMoveSpeedMin)) {
                    Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- setBaseVelocity(float velocityMax) ACFlag: %b velocityMax: %3.5f", ACFlag, velocityMax));					
					return e_rtn.FailOutOfBounds;
				}
			
		} else {
			
				if ((velocityMax > baseMoveSpeedMaxWithoutIR) || (velocityMax < baseMoveSpeedMinWithoutIR)) {
                    Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- setBaseVelocity(float velocityMax) ACFlag: %b velocityMax: %3.5f", ACFlag, velocityMax));					
					return e_rtn.FailOutOfBounds;
				}
			
		} 			
		
		float [] CmdData = new float [2];
		CmdData[0] = velocityMax;
		CmdData[1] = -velocityMax;
		this.robotMotionService.getMotionAPI().setMotorVelocityBridge((short) 2, CmdData);
		int returnValue = this.robotMotionService.getMotionAPI().setMotorVelocityBridge((short) 3, CmdData);
		
		Log.i(TAG, String.format("End -- setBaseVelocity(float velocityMax) velocityMax: %3.5f returnValue: %d ACFlag: %b", velocityMax, returnValue, ACFlag));
		return returnValue;

	}

	/**
	 * @param CmdID
	 * @param MotorNo
	 * @param Type
	 * @param CmdData
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */

	@Override
	public int setMotorParameter(int CmdID, int MotorNo, int Type, float[] CmdData) throws RemoteException{

		Log.i(TAG, String.format("Start -- setMotorParameter(int CmdID, int MotorNo, int Type, float[] CmdData) CmdID: %d MotorNo: %d  Type: %d ACFlag: %b", CmdID, MotorNo, Type, ACFlag));

		int returnValue = this.robotMotionService.getMotionAPI().setMotorParameterBridge(CmdID, (short)MotorNo, (short)Type, CmdData);
		
		Log.i(TAG, String.format("End -- setMotorParameter(int CmdID, int MotorNo, int Type, float[] CmdData) CmdID: %d MotorNo: %d Type: %d returnValue: %d ACFlag: %b", CmdID, MotorNo, Type, returnValue, ACFlag));
		return returnValue;

	}

	@Override
	public int MultiSegments(float[] TargetPose1DArray) throws RemoteException {

		Log.i(TAG, String.format("Start -- MultiSegments(float[] TargetPose1DArray) ACFlag: %b", ACFlag));

		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- MultiSegments(float[] TargetPose1DArray) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int returnValue = 0;
		
		Log.i(TAG, String.format("End -- MultiSegments(float[] TargetPose1DArray) returnValue: %d ACFlag: %b", returnValue, ACFlag));
		return returnValue;

	}

	@Override
	public int setMotorVelocityBridge(int MotorNo, float[] CmdData) throws RemoteException{

		Log.i(TAG, String.format("Start -- setMotorVelocityBridge(int MotorNo, float[] CmdData) MotorNo: %d ACFlag: %b", MotorNo, ACFlag));

		int returnValue =  this.robotMotionService.getMotionAPI().setMotorVelocityBridge((short) MotorNo, CmdData);
		
		Log.i(TAG, String.format("End -- setMotorVelocityBridge(int MotorNo, float[] CmdData) MotorNo: %d returnValue: %d ACFlag: %b", MotorNo, returnValue, ACFlag));
		return returnValue;

	}

	@Override
	public int setMotorAccelerationBridge(int MotorNo, float[] CmdData) throws RemoteException{

		Log.i(TAG, String.format("Start -- setMotorAccelerationBridge(int MotorNo, float[] CmdData) MotorNo: %d ACFlag: %b", MotorNo, ACFlag));

		int returnValue =  this.robotMotionService.getMotionAPI().setMotorAccelerationBridge((short) MotorNo, CmdData);
		
		Log.i(TAG, String.format("End -- setMotorAccelerationBridge(int MotorNo, float[] CmdData) MotorNo: %d returnValue: %d ACFlag: %b", MotorNo, returnValue, ACFlag));
		return  returnValue;
	}

	@Override
	public int ctrlNeckJointSpeedLevel(float yawAngleRadians, float pitchAngleRadians, int speedLevel) throws RemoteException  {

		Log.i(TAG, String.format("Start -- ctrlNeckJointSpeedLevel(float yawAngleRadians, float pitchAngleRadians, int speedLevel) yawAngleRadians: %3.5f pitchAngleRadians: %3.5f speedLevel: %d ACFlag: %b", yawAngleRadians, pitchAngleRadians, speedLevel, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- ctrlNeckJointSpeedLevel(float yawAngleRadians, float pitchAngleRadians, int speedLevel) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}        
		
		if ((pitchAngleRadians > neckCtrlPitchUpMax) || (pitchAngleRadians < neckCtrlPitchDownMax)) {
			Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- ctrlNeckJointSpeedLevel(float yawAngleRadians, float pitchAngleRadians, int speedLevel) pitchAngleRadians: %3.5f", pitchAngleRadians));
			return e_rtn.FailOutOfBounds;
		}

		float[] SensorData = this.robotMotionService.getSensorData();
		float[] jointAngle = new float[]{(float) SensorData[e_Sensor.NeckYawEnc], (float) SensorData[e_Sensor.NeckPitchEnc]};
		
		float pitchAngleRadiansDiff = pitchAngleRadians - jointAngle[1];
		pitchAngleRadiansDiff =  Math.abs(pitchAngleRadiansDiff);


		float yawTime = 0, pitchTime = 0;
		switch (speedLevel) {
			case 1:
				pitchTime = pitchAngleRadiansDiff / neckSpeedLevelArray[0][1];
				break;
			case 2:
				pitchTime = pitchAngleRadiansDiff / neckSpeedLevelArray[1][1];
				break;
			case 3:
				pitchTime = pitchAngleRadiansDiff / neckSpeedLevelArray[2][1];
				break;
			default:
				return e_rtn.FailOutOfBounds;
		}
			
	    Log.i(TAG, String.format("Check -- mMotionAPI.ctrlNeckJointBridge(yawAngleRadians, yawTime, pitchAngleRadians, pitchTime) yawAngleRadians: %3.5f yawTime: %3.5f pitchAngleRadians: %3.5f pitchTime: %3.5f ACFlag: %b", yawAngleRadians, yawTime, pitchAngleRadians, pitchTime, ACFlag));
		int returnValue = this.robotMotionService.getMotionAPI().ctrlNeckJointBridge(0, 0, pitchAngleRadians, pitchTime);
		
		Log.i(TAG, String.format("End -- ctrlNeckJointSpeedLevel(float yawAngleRadians, float pitchAngleRadians, int speedLevel) yawAngleRadians: %3.5f pitchAngleRadians: %3.5f speedLevel: %d returnValue: %d  ACFlag: %b", yawAngleRadians, pitchAngleRadians, speedLevel, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
            Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- ctrlNeckJointSpeedLevel(float yawAngleRadians, float pitchAngleRadians, int speedLevel) KidnappingFlag: %b", KidnappingFlag));
            returnValue = e_rtn.FailDropIR_Lifted;

        }
		
		return returnValue;

	}

	@Override
	public int BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel) throws RemoteException {

		Log.i(TAG, String.format("Start -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel)"));
		Log.i(TAG, String.format("x: %3.5f y: %3.5f thetaRadians: %3.5f speedLevel: %d ACFlag: %b", x, y, thetaRadians, speedLevel, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}
	
		float thetaRadiansABS =  Math.abs(thetaRadians);
		float basePosCtrlTime = 0;
		double xDouble = (double) x;
		xDouble  = Math.abs(xDouble);
		double yDouble = (double) y;
		yDouble  = Math.abs(yDouble);

		float distance = (float)  Math.sqrt (((xDouble*xDouble) + (yDouble*yDouble)));

		switch (speedLevel) {
			case 1:
			
			    if ( getAntiDroppingStatusInDB() ) {
					
					if (distance != 0.0f)
					    basePosCtrlTime = distance / baseSpeedLevelArray[0][0];
				    else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArray[0][1];
					
					
				} else {
					
					if (distance != 0.0f)
					    basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[0][0];
				    else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[0][1];
					
				} 
				
				break;
				
			case 2:
			
				if ( getAntiDroppingStatusInDB() ) {
				
					if (distance != 0.0f)
						basePosCtrlTime = distance / baseSpeedLevelArray[1][0];
					else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArray[1][1];
				
				} else {
					
					if (distance != 0.0f)
						basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[1][0];
					else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[1][1];					
					
				}
				
				break;
				
			case 3:
				
				if ( getAntiDroppingStatusInDB() ) {				
				
					if (distance != 0.0f)
						basePosCtrlTime = distance / baseSpeedLevelArray[2][0];
					else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArray[2][1];
				
				} else {

					if (distance != 0.0f)
						basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[2][0];
					else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[2][1];				
				
				}	
				
				break;
				
			case 4:
			
			    if ( getAntiDroppingStatusInDB() ) 
				return e_rtn.FailOutOfBounds;

				if (distance != 0.0f)
					basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[3][0];
				else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[3][1];
				
				break;
				
			case 5:
			
			    if ( getAntiDroppingStatusInDB() ) 
				return e_rtn.FailOutOfBounds;
			
				if (distance != 0.0f)
					basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[4][0];
				else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[4][1];
				
				break;
				
			case 6:
			
			    if ( getAntiDroppingStatusInDB() ) 
				return e_rtn.FailOutOfBounds;
			
				if (distance != 0.0f)
					basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[5][0];
				else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[5][1];
				
				break;

			default:
				return e_rtn.FailOutOfBounds;
		}
		
		Log.i(TAG, String.format("Check -- mMotionAPI.basePosCtrlBridge(x, y, thetaRadians, basePosCtrlTime)"));
		Log.i(TAG, String.format("x: %3.5f y: %3.5f thetaRadians: %3.5f basePosCtrlTime: %3.5f ACFlag: %b", x, y, thetaRadians, basePosCtrlTime, ACFlag));

		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1);
		Log.i(TAG, String.format("Check -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel) zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		int returnValue;
		if (zmc_obstacle_avoidance == 1) {
							 
			 if (getAvoidanceStatusInDB()) {
				 
				 returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(x, y, thetaRadians, basePosCtrlTime, e_AvoidMode.Normal);
			     Log.i(TAG, String.format("Check -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel) e_AvoidMode.Normal"));
				 
			 } else {
				 
				 returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(x, y, thetaRadians, basePosCtrlTime, e_AvoidMode.ByPass);
  			     Log.i(TAG, String.format("Check -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel) e_AvoidMode.ByPass"));
				 
			 }
				
		} else {
			
			 if (getAvoidanceStatusInDB()) {
				 
				 returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(x, y, thetaRadians, basePosCtrlTime, e_AvoidMode.Normal);
			     Log.i(TAG, String.format("Check -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel) e_AvoidMode.Normal"));
				 
			 } else {
				 
				 returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(x, y, thetaRadians, basePosCtrlTime, e_AvoidMode.ByPass);
  			     Log.i(TAG, String.format("Check -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel) e_AvoidMode.ByPass"));
				 
			 }
			
		}

		if (returnValue == e_rtn.ExceedVelBound) {
			returnValue = e_rtn.Pass;
			Log.i(TAG, String.format("Replace returnValue with e_rtn.Pass -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel)"));
		}
				
		updateBaseWheelStatusInDB(true);		
		Log.i(TAG, String.format("End -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel)"));
		Log.i(TAG, String.format("x: %3.5f y: %3.5f thetaRadians: %3.5f speedLevel: %d basePosCtrlTime: %3.5f returnValue: %d ACFlag: %b", x, y, thetaRadians, speedLevel, basePosCtrlTime, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- BasePosCtrlSpeedLevel(float x, float y, float thetaRadians, int speedLevel) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	@Override
	public int performPredefinedAction(int ItemNo) throws RemoteException {

		Log.i(TAG, String.format("Start -- performPredefinedAction(int ItemNo) ItemNo: %d ACFlag: %b", ItemNo, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- performPredefinedAction(int ItemNo) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		PerformPredefinedActionFlag = true;
		
		int returnValue = this.robotMotionService.getMotionAPI().controlSpecificActionBridge(ItemNo, ACFlag);
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- performPredefinedAction(int ItemNo) ItemNo: %d  returnValue: %d ACFlag: %b", ItemNo, returnValue, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- performPredefinedAction(int ItemNo) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}
		
		PerformPredefinedActionFlag = false;
		
		return returnValue;

	}

	@Override
	public int adjustLoopPredefinedActionTempo(float tempo) throws RemoteException {

		Log.i(TAG, String.format("Start -- adjustLoopPredefinedActionTempo(float tempo) tempo: %3.5f ACFlag: %b", tempo, ACFlag));

		int returnValue = this.robotMotionService.getMotionAPI().adjustTempoBridge(tempo);
		
		Log.i(TAG, String.format("End -- adjustLoopPredefinedActionTempo(float tempo) tempo: %3.5f returnValue: %d ACFlag: %b", tempo, returnValue, ACFlag));
		return returnValue;

	}

	@Override
	public int performChargingDockOperation(int Mode) throws RemoteException {

		Log.i(TAG, String.format("Start -- performChargingDockOperation(int Mode) Mode: %d ACFlag: %b", Mode, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- performChargingDockOperation(int Mode) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		int returnValue = 0;
		
		Log.i(TAG, String.format("End -- performChargingDockOperation(int Mode) Mode: %d returnValue: %d ACFlag: %b", Mode, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- performChargingDockOperation(int Mode) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
				
		return returnValue;

	}

	@Override
	public int absMoveTo(float absX, float absY, float absTheta, float Time) throws RemoteException {

		Log.i(TAG, String.format("Start -- absMoveTo(float absX, float absY, float absTheta, float Time) absX: %3.5f absY: %3.5f absTheta: %3.5f Time: %3.5f ACFlag: %b", absX, absY, absTheta, Time, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- absMoveTo(float absX, float absY, float absTheta, float Time) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- absMoveTo(float absX, float absY, float absTheta, float Time) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1);
		Log.i(TAG, String.format("Check -- absMoveTo(float absX, float absY, float absTheta, float Time) zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		int returnValue;
		if (zmc_obstacle_avoidance == 1) {
			 returnValue = this.robotMotionService.getMotionAPI().absMoveToBridge(absX, absY, absTheta);
			 Log.i(TAG, String.format("Check -- absMoveTo(float absX, float absY, float absTheta) "));
		} 
		else {
			 returnValue = this.robotMotionService.getMotionAPI().absMoveToBridge(absX, absY, absTheta);
			 Log.i(TAG, String.format("Check -- absMoveTo(float absX, float absY, float absTheta) "));
		}
		updateBaseWheelStatusInDB(true);

		Log.i(TAG, String.format("End -- absMoveTo(float absX, float absY, float absTheta, float Time) absX: %3.5f absY: %3.5f absTheta: %3.5f Time: %3.5f returnValue: %d ACFlag: %b", absX, absY, absTheta, Time, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- absMoveTo(float absX, float absY, float absTheta, float Time) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}
		
		return returnValue;

	}

	@Override
	public void enableAntiDropping(byte DropIRNo, boolean mode) throws RemoteException {

		Log.i(TAG, String.format("Start -- enableAntiDropping(byte DropIRNo, boolean mode) DropIRNo: %d mode: %b ACFlag: %b", DropIRNo, mode, ACFlag));
		
		// this.robotMotionService.getMotionAPI().enableAntiDroppingBridge(DropIRNo, mode);
		
		Log.i(TAG, String.format("End -- enableAntiDropping(byte DropIRNo, boolean mode) DropIRNo: %d mode: %b ACFlag: %b", DropIRNo, mode, ACFlag));

	}

	/**
	 * Drive the base with a relative distance/angle (x, y, theta) in cartesian coordinate
	 *
	 * @param relX     relative distance (m) in x-axis direction
	 * @param relY     relative distance (m) in y-axis direction
	 * @param relTheta relative rotational angle (radian) in z-axis direction
	 * @param doneOdometryData reported done odometry data and if return e_rtn.Pass, odometry data is assigned as 0
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) throws RemoteException {

		Log.i(TAG, String.format("Start -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) relX: %3.5f relY: %3.5f relTheta: %3.5f ACFlag: %b ", relX, relY, relTheta, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		float[] SensorData = this.robotMotionService.getSensorData();
		float [] startOdometryData = new float [3];
        float [] presentOdometryData = new float [3];
		
		startOdometryData[0] = SensorData[e_Sensor.Odometry_X];
		startOdometryData[1] = SensorData[e_Sensor.Odometry_Y];
		startOdometryData[2] = SensorData[e_Sensor.Odometry_Theta];

		// Log.i(TAG, String.format("Check odometry sensor data (first) -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) Odometry_X: %3.5f Odometry_Y: %3.5f Odometry_Theta: %3.5f ", SensorData[e_Sensor.Odometry_X], SensorData[e_Sensor.Odometry_Y], Math.toDegrees(SensorData[e_Sensor.Odometry_Theta])));

		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1);
		Log.i(TAG, String.format("Check -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		// block the command that under the tolerance of MCU
		int returnValue = this.robotMotionService.getMotionAPI().blockNonsenseCommand(relX, relY, relTheta, 0);
		
		if(returnValue == e_rtn.Pass){   
			if (zmc_obstacle_avoidance == 1) {
				

				 if (getAvoidanceStatusInDB()) {
					 
					 returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.Normal);
					 Log.i(TAG, String.format("Check -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) e_AvoidMode.Normal"));
					 
				 } else {
					 
					 returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.ByPass);
					 Log.i(TAG, String.format("Check -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) e_AvoidMode.ByPass"));
					 
				 }
				
			}
			else {
				
				 if (getAvoidanceStatusInDB()) {
					 
					 returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.Normal);
					 Log.i(TAG, String.format("Check -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) e_AvoidMode.Normal"));
					 
				 } else {
					 
					 returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.ByPass);
					 Log.i(TAG, String.format("Check -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) e_AvoidMode.ByPass"));
					 
				 }
			}
		}else if(returnValue == e_rtn.BlockCommand){
			returnValue = e_rtn.Pass;
		}

		if (returnValue != e_rtn.Pass) {

			presentOdometryData[0] = SensorData[e_Sensor.Odometry_X];
			presentOdometryData[1] = SensorData[e_Sensor.Odometry_Y];
			presentOdometryData[2] = SensorData[e_Sensor.Odometry_Theta];

			doneOdometryData[0] = presentOdometryData[0] - startOdometryData[0];
			doneOdometryData[1] = presentOdometryData[1] - startOdometryData[1];
			doneOdometryData[2] = presentOdometryData[2] - startOdometryData[2];


		} else {

			presentOdometryData[0] = 0;
			presentOdometryData[1] = 0;
			presentOdometryData[2] = 0;

			doneOdometryData[0] = 0;
			doneOdometryData[1] = 0;
			doneOdometryData[2] = 0;

		}

		updateBaseWheelStatusInDB(true);        
		Log.i(TAG, String.format("End -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData) relX: %3.5f relY: %3.5f relTheta: %3.5f returnValue: %d  ACFlag: %b", relX, relY, relTheta, returnValue, ACFlag));
	            
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- relMoveToObstacleReturn(float relX, float relY, float relTheta, float[] doneOdometryData KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}	
		
		return returnValue;

	}

	/**
	 * where the starting pose (ixA, iyA, ithetaA) is located in SubmapA in SessionA, and the target pose (ixB, iyB, ithetaB) is located in SubmapB in SessionB.
	 *
	 * @param SessionA starting pose is located in SessionA
	 * @param SubmapA starting pose map is located in SubmapA
	 * @param ixA starting pose x
	 * @param iyA starting pose y
	 * @param ithetaA starting pose theta
	 * @param SessionB target pose is located in SessionB
	 * @param SubmapB target pose is located in SubmapB
	 * @param ixB target pose x
	 * @param iyB target pose y
	 * @param ithetaB target pose theta
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int goFromAToBSubmap(int SessionA, int SubmapA, float ixA, float iyA, float ithetaA, int SessionB, int SubmapB, float ixB, float iyB, float ithetaB) throws RemoteException {

		Log.i(TAG, String.format("Start -- goFromAToBSubmap(int SessionA, int SubmapA, float ixA, float iyA, float ithetaA, int SessionB, int SubmapB, float ixB, float iyB, float ithetaB)"));
		Log.i(TAG, String.format("SessionA: %d SubmapA: %d ixA: %3.5f iyA: %3.5f ithetaA: %3.5f SessionB: %d SubmapB: %d ixB: %3.5f iyB: %3.5f ithetaB: %3.5f ACFlag: %b", SessionA, SubmapA, ixA, iyA, ithetaA, SessionB, SubmapB, ixB, iyB, ithetaB, ACFlag));

		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- goFromAToBSubmap(int SessionA, int SubmapA, float ixA, float iyA, float ithetaA, int SessionB, int SubmapB, float ixB, float iyB, float ithetaB) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}
		
		int returnValue = 0;

		Log.i(TAG, String.format("End -- goFromAToBSubmap(int SessionA, int SubmapA, float ixA, float iyA, float ithetaA, int SessionB, int SubmapB, float ixB, float iyB, float ithetaB)"));
		Log.i(TAG, String.format("SessionA: %d SubmapA: %d ixA: %3.5f iyA: %3.5f ithetaA: %3.5f SessionB: %d SubmapB: %d ixB: %3.5f iyB: %3.5f ithetaB: %3.5f ACFlag: %b", SessionA, SubmapA, ixA, iyA, ithetaA, SessionB, SubmapB, ixB, iyB, ithetaB, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- goFromAToBSubmap(int SessionA, int SubmapA, float ixA, float iyA, float ithetaA, int SessionB, int SubmapB, float ixB, float iyB, float ithetaB) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}
		
		return returnValue;

	}

	/**
	 * Drive the robot at a given translational velocity (vx) and rotational velocity (wz)
	 *
	 * @param vx translational velocity (0.01 m/sec)
	 * @param wz (0.01 rad/sec)
	 * @param time interval for speeding up to the target velocities
	 * @return
	 */
	@Override
	public int ctrlBaseVel(float vx, float wz, float time) throws RemoteException {

		Log.i(TAG, String.format("Start -- ctrlBaseVel(float vx, float wz, float time) vx: %3.5f wz: %3.5f time: %3.5f ACFlag: %b", vx, wz, time, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- ctrlBaseVel(float vx, float wz, float time) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
	
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- ctrlBaseVel(float vx, float wz, float time) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1);
		Log.i(TAG, String.format("Check -- ctrlBaseVel(float vx, float wz, float time) zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		int returnValue;
		if (zmc_obstacle_avoidance == 1) {
			
				 if (getAvoidanceStatusInDB()) {					 
						returnValue = this.robotMotionService.getMotionAPI().ctrlBaseVelBridge(vx, wz, time, e_AvoidMode.Normal);
						Log.i(TAG, String.format("Check -- ctrlBaseVel(float vx, float wz, float time) e_AvoidMode.Normal"));
					 
				 } else {					 
						returnValue = this.robotMotionService.getMotionAPI().ctrlBaseVelBridge(vx, wz, time, e_AvoidMode.ByPass);
						Log.i(TAG, String.format("Check -- ctrlBaseVel(float vx, float wz, float time) e_AvoidMode.ByPass"));		 
				 }			
			
			}
		else {
			
				 if (getAvoidanceStatusInDB()) {					 
						returnValue = this.robotMotionService.getMotionAPI().ctrlBaseVelBridge(vx, wz, time, e_AvoidMode.Normal);
						Log.i(TAG, String.format("Check -- ctrlBaseVel(float vx, float wz, float time) e_AvoidMode.Normal"));
					 
				 } else {					 
						returnValue = this.robotMotionService.getMotionAPI().ctrlBaseVelBridge(vx, wz, time, e_AvoidMode.ByPass);
						Log.i(TAG, String.format("Check -- ctrlBaseVel(float vx, float wz, float time) e_AvoidMode.ByPass"));		 
				 }				

		}

		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- ctrlBaseVel(float vx, float wz, float time) vx: %3.5f wz: %3.5f time: %3.5f returnValue: %d ACFlag: %b", vx, wz, time, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- ctrlBaseVel(float vx, float wz, float time) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	/**
	 * Without avoidance, drive the base toward a direction in speed control. (Each time the velocity of the base will increase/decrease (vx, wz) = (0.025 m/sec, 0.314 rad/sec))
	 * The vx is linear_velocity in (m/s), wz is angular_velocity (rad/s).  The max. velocity is limited by 0.4 m/sec, and the max. rotational speed is limited by 3.14 rad/sec
	 *
	 * @param dir 0: Stop, 1: Forward, 2: Backward, 3: TurnLeft, 4: TurnRight;
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int remoteCtrlBaseWithoutAvoidance(int dir) throws RemoteException {

		Log.i(TAG, String.format("Start -- remoteCtrlBaseWithoutAvoidance(int dir) dir: %d ACFlag: %b", dir, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- remoteCtrlBaseWithoutAvoidance(int dir) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- remoteCtrlBaseWithoutAvoidance(int dir) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int returnValue = this.robotMotionService.getMotionAPI().remoteCtrlBaseBridge(dir, e_AvoidMode.ByPass);
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- remoteCtrlBaseWithoutAvoidance(int dir) dir: %d returnValue: %d ACFlag: %b", dir, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- remoteCtrlBaseWithoutAvoidance(int dir) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	/**
	 * Without avoidance, drive the base with a relative distance/angle (relX, relY, relTheta) in Cartesian coordinate
	 *
	 * @param relX     relative distance (m) in x-axis direction
	 * @param relY     relative distance (m) in y-axis direction
	 * @param relTheta relative rotational angle (radian) in z-axis direction
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int relMoveToWithoutAvoidance(float relX, float relY, float relTheta) throws RemoteException {

		Log.i(TAG, String.format("Start -- relMoveToWithoutAvoidance(float relX, float relY, float relTheta) relX: %3.5f relY: %3.5f relTheta: %3.5f ACFlag: %b ", relX, relY, relTheta, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- relMoveToWithoutAvoidance(float relX, float relY, float relTheta) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
	
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- relMoveToWithoutAvoidance(float relX, float relY, float relTheta) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		// block the command that under the tolerance of MCU
		int returnValue = this.robotMotionService.getMotionAPI().blockNonsenseCommand(relX, relY, relTheta, 0);
		if(returnValue == e_rtn.Pass){
			returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.ByPass);
		}else if(returnValue == e_rtn.BlockCommand){
			returnValue = e_rtn.Pass;
		}

		updateBaseWheelStatusInDB(true);	
		Log.i(TAG, String.format("End -- relMoveToWithoutAvoidance(float relX, float relY, float relTheta) relX: %3.5f relY: %3.5f relTheta: %3.5f returnValue: %d ACFlag: %b", relX, relY, relTheta, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- relMoveToWithoutAvoidance(float relX, float relY, float relTheta) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	/**
	 * Without avoidance, drive the base with a distance/angle/interval (x, y, theta, time) in Cartesian coordinate
	 *
	 * @param X     distance (m) in x-axis direction
	 * @param Y     distance (m) in y-axis direction
	 * @param Theta rotational angle (radian) in z-axis direction
	 * @param Time  time interval
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int BasePosCtrlWithoutAvoidance(float X, float Y, float Theta, float Time) throws RemoteException  {

		Log.i(TAG, String.format("Start -- BasePosCtrlWithoutAvoidance(float X, float Y, float Theta, float Time) X: %3.5f Y: %3.5f Theta: %3.5f Time: %3.5f ACFlag: %b", X, Y, Theta, Time, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- BasePosCtrlWithoutAvoidance(float X, float Y, float Theta, float Time) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		

		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- BasePosCtrlWithoutAvoidance(float X, float Y, float Theta, float Time) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		
		float thetaABS =  Math.abs(Theta);
		double xDouble = (double) X;
		xDouble  = Math.abs(xDouble);
		double yDouble = (double) Y;
		yDouble  = Math.abs(yDouble);

		float distance = (float)  Math.sqrt (((xDouble*xDouble) + (yDouble*yDouble)));

		float baseMoveSpeedUser = distance / Time,
				baseRotateSpeedUser = thetaABS / Time;

		if ( getAntiDroppingStatusInDB() ) {
			
			if (distance != 0.0f) {
				
				if ((baseMoveSpeedUser > baseMoveSpeedMax) || (baseMoveSpeedUser < baseMoveSpeedMin)) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrl(float X, float Y, float Theta, float Time) ACFlag: %b baseMoveSpeedUser: %3.5f", ACFlag, baseMoveSpeedUser));
					return e_rtn.FailOutOfBounds;
				}
				
			} else {
				
				if ((baseRotateSpeedUser > baseRotateSpeedMax) || (baseRotateSpeedUser < baseRotateSpeedMin)) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrl(float X, float Y, float Theta, float Time) ACFlag: %b baseRotateSpeedUser: %3.5f", ACFlag, baseRotateSpeedUser));
					return e_rtn.FailOutOfBounds;
				}				

			}
				
		} else {

			if (distance != 0.0f) {
				
				if ((baseMoveSpeedUser > baseMoveSpeedMaxWithoutIR) || (baseMoveSpeedUser < baseMoveSpeedMinWithoutIR)) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrl(float X, float Y, float Theta, float Time) ACFlag: %b baseMoveSpeedUser: %3.5f", ACFlag, baseMoveSpeedUser));
					return e_rtn.FailOutOfBounds;
				}
				
			} else {
				
				if ((baseRotateSpeedUser > baseRotateSpeedMaxWithoutIR) || (baseRotateSpeedUser < baseRotateSpeedMinWithoutIR)) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrl(float X, float Y, float Theta, float Time) ACFlag: %b baseRotateSpeedUser: %3.5f", ACFlag, baseRotateSpeedUser));
					return e_rtn.FailOutOfBounds;
				}				

			}
		
		} 		
        
		
		Log.i(TAG, String.format("Check -- mMotionAPI.basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.ByPass) X: %3.5f Y: %3.5f Theta: %3.5f Time: %3.5f ACFlag: %b", X, Y, Theta, Time, ACFlag));
		int returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.ByPass);
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- BasePosCtrlWithoutAvoidance(float X, float Y, float Theta, float Time) X: %3.5f Y: %3.5f Theta: %3.5f Time: %3.5f returnValue: %d ACFlag: %b", X, Y, Theta, Time, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- BasePosCtrlWithoutAvoidance(float X, float Y, float Theta, float Time) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}
		
		return returnValue;

	}

	/**
	 * Without avoidance, drive the base with a distance/angle/speedLevel (x, y, thetaRadians, speedLevel) in Cartesian coordinate
	 *
	 * @param x     distance (m) in x-axis direction
	 * @param y     distance (m) in y-axis direction
	 * @param thetaRadians rotational angle (radian) in z-axis direction
	 * @param speedLevel speed level
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int BasePosCtrlSpeedLevelWithoutAvoidance(float x, float y, float thetaRadians, int speedLevel) throws RemoteException {

		Log.i(TAG, String.format("Start -- BasePosCtrlSpeedLevelWithoutAvoidance(float x, float y, float thetaRadians, int speedLevel)"));
		Log.i(TAG, String.format("x: %3.5f y: %3.5f thetaRadians: %3.5f speedLevel: %d ACFlag: %b", x, y, thetaRadians, speedLevel, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- BasePosCtrlSpeedLevelWithoutAvoidance(float x, float y, float thetaRadians, int speedLevel) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
	
		if (ACFlag == true){
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- BasePosCtrlSpeedLevelWithoutAvoidance(float x, float y, float thetaRadians, int speedLevel) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		float thetaRadiansABS =  Math.abs(thetaRadians);
		float basePosCtrlTime = 0;
		double xDouble = (double) x;
		xDouble  = Math.abs(xDouble);
		double yDouble = (double) y;
		yDouble  = Math.abs(yDouble);

		float distance = (float)  Math.sqrt (((xDouble*xDouble) + (yDouble*yDouble)));

		switch (speedLevel) {
			case 1:
			
			    if ( getAntiDroppingStatusInDB() ) {
					
					if (distance != 0.0f)
					    basePosCtrlTime = distance / baseSpeedLevelArray[0][0];
				    else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArray[0][1];
					
					
				} else {
					
					if (distance != 0.0f)
					    basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[0][0];
				    else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[0][1];
					
				} 
				
				break;
				
			case 2:
			
				if ( getAntiDroppingStatusInDB() ) {
				
					if (distance != 0.0f)
						basePosCtrlTime = distance / baseSpeedLevelArray[1][0];
					else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArray[1][1];
				
				} else {
					
					if (distance != 0.0f)
						basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[1][0];
					else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[1][1];					
					
				}
				
				break;
				
			case 3:
				
				if ( getAntiDroppingStatusInDB() ) {				
				
					if (distance != 0.0f)
						basePosCtrlTime = distance / baseSpeedLevelArray[2][0];
					else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArray[2][1];
				
				} else {

					if (distance != 0.0f)
						basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[2][0];
					else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[2][1];				
				
				}	
				
				break;
				
			case 4:
			
			    if ( getAntiDroppingStatusInDB() ) 
				return e_rtn.FailOutOfBounds;

				if (distance != 0.0f)
					basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[3][0];
				else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[3][1];
				
				break;
				
			case 5:
			
			    if ( getAntiDroppingStatusInDB() ) 
				return e_rtn.FailOutOfBounds;
			
				if (distance != 0.0f)
					basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[4][0];
				else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[4][1];
				
				break;
				
			case 6:
			
			    if ( getAntiDroppingStatusInDB() ) 
				return e_rtn.FailOutOfBounds;
			
				if (distance != 0.0f)
					basePosCtrlTime = distance / baseSpeedLevelArrayWithoutIR[5][0];
				else   basePosCtrlTime = thetaRadiansABS / baseSpeedLevelArrayWithoutIR[5][1];
				
				break;

			default:
				return e_rtn.FailOutOfBounds;
		}

		
		Log.i(TAG, String.format("Check -- mMotionAPI.basePosCtrlBridge(x, y, thetaRadians, basePosCtrlTime, e_AvoidMode.ByPass)"));
		Log.i(TAG, String.format("x: %3.5f y: %3.5f thetaRadians: %3.5f basePosCtrlTime: %3.5f ACFlag: %b", x, y, thetaRadians, basePosCtrlTime, ACFlag));

		int returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(x, y, thetaRadians, basePosCtrlTime, e_AvoidMode.ByPass);
		if (returnValue == e_rtn.ExceedVelBound) {
			returnValue = e_rtn.Pass;
			Log.i(TAG, String.format("Replace returnValue with e_rtn.Pass -- BasePosCtrlSpeedLevelWithoutAvoidance(float x, float y, float thetaRadians, int speedLevel)"));
		}
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- BasePosCtrlSpeedLevelWithoutAvoidance(float x, float y, float thetaRadians, int speedLevel)"));
		Log.i(TAG, String.format("x: %3.5f y: %3.5f thetaRadians: %3.5f speedLevel: %d returnValue: %d ACFlag: %b", x, y, thetaRadians, speedLevel, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- BasePosCtrlSpeedLevelWithoutAvoidance(float x, float y, float thetaRadians, int speedLevel) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	/**
	 * Without avoidance, drive the base with a relative distance/angle/doneOdometryData (relX, relY, relTheta, doneOdometryData) in Cartesian coordinate
	 *
	 * @param relX     relative distance (m) in x-axis direction
	 * @param relY     relative distance (m) in y-axis direction
	 * @param relTheta relative rotational angle (radian) in z-axis direction
	 * @param doneOdometryData reported done odometry data and if return e_rtn.Pass, odometry data is assigned as 0
	 * @return >0 Pass; <0 Fail
	 */
	@Override
	public int relMoveToObstacleReturnWithoutAvoidance(float relX, float relY, float relTheta, float[] doneOdometryData) throws RemoteException {

	    Log.i(TAG, String.format("Start -- relMoveToObstacleReturnWithoutAvoidance(float relX, float relY, float relTheta, float[] doneOdometryData)"));
		
	    int returnValue = 0;
		
		Log.i(TAG, String.format("End -- relMoveToObstacleReturnWithoutAvoidance(float relX, float relY, float relTheta, float[] doneOdometryData)"));
		return returnValue;

	}

	/**
	 * Without avoidance, drive the robot to a given translational velocity (vx) and rotational speed (wz) within an interval (time).
	 *
	 * @param vx translational velocity (0.01 m/sec)
	 * @param wz (0.01 rad/sec)
	 * @param time interval for speeding up to the target velocities
	 * @return
	 */
	@Override
	public int ctrlBaseVelWithoutAvoidance(float vx, float wz, float time) throws RemoteException {

		Log.i(TAG, String.format("Start -- ctrlBaseVelWithoutAvoidance(float vx, float wz, float time) vx: %3.5f wz: %3.5f time: %3.5f ACFlag: %b", vx, wz, time, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- ctrlBaseVelWithoutAvoidance(float vx, float wz, float time) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- ctrlBaseVelWithoutAvoidance(float vx, float wz, float time) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int returnValue = this.robotMotionService.getMotionAPI().ctrlBaseVelBridge(vx, wz, time, e_AvoidMode.ByPass);
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- ctrlBaseVelWithoutAvoidance(float vx, float wz, float time) vx: %3.5f wz: %3.5f time: %3.5f returnValue: %d ACFlag: %b", vx, wz, time, returnValue, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- ctrlBaseVelWithoutAvoidance(float vx, float wz, float time) KidnappingFlag: %b", KidnappingFlag));
			returnValue = e_rtn.FailDropIR_Lifted;

		}		
		
		return returnValue;

	}

	/**
	 * Return base wheel lock status.
	 *
	 * @return If return true, Base Wheel is locked and vice versa.
	 */
	@Override
	public boolean getBaseWheelLockStatus() throws RemoteException {

		Log.i(TAG, String.format("Start -- getBaseWheelLockStatus() ACFlag: %b", ACFlag));
	
     	int[] statusData = this.robotMotionService.getStatusData();

		if ((statusData[e_Status.CurrentFlag] & e_Status.OC_Wheel_R) > 0) {
			updateBaseWheelStatusInDB(false);
		}

		if ((statusData[e_Status.CurrentFlag] & e_Status.OL_Wheel_R) > 0 ) {
			updateBaseWheelStatusInDB(false);
		}
		
		Cursor cursor = this.robotMotionService.getApplicationContext().getContentResolver().query(motionUri, new String[]{"id", "baseWheelLock", "avoidanceEnablement", "antiDroppingEnablement"}, null, null, null);
		cursor.moveToPosition(0);
				
		boolean returnValue = false;

		int baseWheelLock = cursor.getInt(1);
		Log.i(TAG, String.format("Check -- getBaseWheelLockStatus() baseWheelLock: %d", baseWheelLock));
		if (baseWheelLock == 1) {
			returnValue = true;
			Log.d(TAG, "Check -- getBaseWheelLockStatus() baseWheelLock == 1");
		} else if (baseWheelLock == 0) {
			returnValue = false;
			Log.d(TAG, "Check -- getBaseWheelLockStatus() baseWheelLock == 0");
		} else {
			Log.d(TAG, "Check -- getBaseWheelLockStatus() baseWheelLock is not 1 or 0");
		}

		cursor.close();
		
		Log.i(TAG, String.format("End -- getBaseWheelLockStatus() returnValue: %b ACFlag: %b",  returnValue, ACFlag));
		return returnValue;
	}

	/**
	 *  Setup absMoveTo API environment.
	 *  true: Take the current coordinate as the reference coordinate for performing the motion based on this dummy coordinate
	 *  false: Set the dummy coordinate as (0, 0, 0)
	 *  Set the current pose as the base coordinate: createDummyCoordinate(true).
	 */
	@Override
	public int createDummyCoordinate(boolean DummyCoordinate) throws RemoteException {

		Log.i(TAG, String.format("Start -- createDummyCoordinate(boolean DummyCoordinate) DummyCoordinate: %b ACFlag: %b", DummyCoordinate, ACFlag));

		int returnValue = this.robotMotionService.getMotionAPI().createDummyCoordinateBridge(DummyCoordinate);
		
		Log.i(TAG, String.format("End -- createDummyCoordinate(boolean DummyCoordinate) DummyCoordinate: %b returnValue: %d ACFlag: %b", DummyCoordinate, returnValue, ACFlag));
		return returnValue;

	}

	/**
	 * Without avoidance, move to a certain position according to the coordinate where Zenbo locates for minimizing the accumulated error.
	 *
	 * @param absX the position (m) in x-axis direction of the Zenbo's coordinate
	 * @param absY the position (m) in y-axis direction of the Zenbo's coordinate
	 * @param absTheta the rotational angle (rad) in z-axis direction of the Zenbo's coordinate
	 * @param Time Move to a certain position during the time
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int absMoveToWithoutAvoidance(float absX, float absY, float absTheta, float Time) throws RemoteException {

		Log.i(TAG, String.format("Start -- absMoveToWithoutAvoidance(float absX, float absY, float absTheta, float Time) absX: %3.5f absY: %3.5f absTheta: %3.5f Time: %3.5f ACFlag: %b", absX, absY, absTheta, Time, ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- absMoveToWithoutAvoidance(float absX, float absY, float absTheta, float Time) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}		
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- absMoveToWithoutAvoidance(float absX, float absY, float absTheta, float Time) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		int returnValue = this.robotMotionService.getMotionAPI().absMoveToBridge(absX, absY, absTheta);
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- absMoveToWithoutAvoidance(float absX, float absY, float absTheta, float Time) absX: %3.5f absY: %3.5f absTheta: %3.5f Time: %3.5f ACFlag: %b", absX, absY, absTheta, Time, ACFlag));
		
		if (KidnappingFlag == true) {
            Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- absMoveToWithoutAvoidance(float absX, float absY, float absTheta, float Time) KidnappingFlag: %b", KidnappingFlag));
            returnValue = e_rtn.FailDropIR_Lifted;

        }
		
		return returnValue;

	}

	/**
	 * Initialize / reset the user-following API, in which the SafetyFlag is clear, AvoidMode is set as normal mode, and protection flags are clear.
	 *
	 * @return
	 * @throws RemoteException
	 */
	@Override
	public int initFollowUser() throws RemoteException {

		Log.i(TAG, String.format("Start -- initFollowUser() ACFlag: %b", ACFlag));

		int returnValue = this.robotMotionService.getMotionAPI().initFollowUserBridge();
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- initFollowUser() ACFlag: %b", ACFlag));
		return returnValue;

	}

	/**
	 * Move from current position (xA, yA, thetaA) to a target (xB, yB, thetaB) based on the path-finding algorithm.
	 *
	 * @param SessionA the floor where start pose is
	 * @param SubmapA the room where start pose is
	 * @param ixA     current location of the robot in x-axis direction (m)
	 * @param iyA     current location of the robot in y-axis direction (m)
	 * @param ithetaA current heading direction of the robot (radian)
	 * @param SessionB the floor where target pose is
	 * @param SubmapB the room where target pose is
	 * @param ixB     target position of the robot in x-axis direction (m)
	 * @param iyB     target position of the robot in y-axis direction (m)
	 * @param ithetaB target heading direction of the robot (radian)
	 * @return path exist return true, else return false
	 */
	@Override
	public boolean checkPathExistence(int SessionA, int SubmapA, float ixA, float iyA, float ithetaA, int SessionB, int SubmapB, float ixB, float iyB, float ithetaB) throws RemoteException {

		Log.i(TAG, String.format("Start -- checkPathExistence(int SessionA, int SubmapA, float ixA, float iyA, float ithetaA, int SessionB, int SubmapB, float ixB, float iyB, float ithetaB)"));
		Log.i(TAG, String.format("SessionA: %d SubmapA: %d ixA: %3.5f iyA: %3.5f ithetaA: %3.5f SessionB: %d SubmapB: %d ixB: %3.5f iyB: %3.5f ithetaB: %3.5f ACFlag: %b", SessionA, SubmapA, ixA, iyA, ithetaA, SessionB, SubmapB, ixB, iyB, ithetaB, ACFlag));

		boolean returnValue = false;

		Log.i(TAG, String.format("End -- checkPathExistence(int SessionA, int SubmapA, float ixA, float iyA, float ithetaA, int SessionB, int SubmapB, float ixB, float iyB, float ithetaB)"));
		Log.i(TAG, String.format("SessionA: %d SubmapA: %d ixA: %3.5f iyA: %3.5f ithetaA: %3.5f SessionB: %d SubmapB: %d ixB: %3.5f iyB: %3.5f ithetaB: %3.5f returnValue: %b ACFlag: %b", SessionA, SubmapA, ixA, iyA, ithetaA, SessionB, SubmapB, ixB, iyB, ithetaB, returnValue, ACFlag));
		return returnValue;
	}

	/**
	 * update all maps when sampling service informs
	 *
	 * @return >0 Pass; <0 Fail
	 * @throws RemoteException
	 */
	@Override
	public int reloadSubmap() throws RemoteException {
		Log.i(TAG, String.format("Start -- reloadSubmap()"));

		int returnValue = 0;
		
		Log.i(TAG, String.format("End -- reloadSubmap()"));
		return returnValue;
	}
	
	
	/**
	 *********************************** Nicola new APIs **********************************
	 */
	
	@Override
	public int setTaskSpaceVel(float vx, float wz, float time) throws RemoteException {
		
		Log.i(TAG, String.format("Start -- setTaskSpaceVel(float vx, float wz, float time) vx: %3.5f wz: %3.5f time: %3.5f ACFlag: %b", vx, wz, time, ACFlag));
		
		int returnValue = this.robotMotionService.getMotionAPI().setTaskSpaceVelBridge(vx, wz, time, 0);
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- setTaskSpaceVel(float vx, float wz, float time) vx: %3.5f wz: %3.5f time: %3.5f ACFlag: %b returnValue: %d", vx, wz, time, ACFlag, returnValue));
		return returnValue;
		
	}
	
	@Override
	public int adjustTempo(float tempo) throws RemoteException {
		
		Log.i(TAG, String.format("Start -- adjustTempo(float tempo) tempo: %3.5f ACFlag: %b", tempo, ACFlag));
		
		int returnValue = this.robotMotionService.getMotionAPI().adjustTempoBridge(tempo);
		
		Log.i(TAG, String.format("End -- adjustTempo(float tempo) tempo: %3.5f ACFlag: %b returnValue: %d", tempo, ACFlag, returnValue));
		return returnValue;
	}
	
	@Override
	public int initFollowObject(float Vmax, float Amax) throws RemoteException {
		
		Log.i(TAG, String.format("Start -- initFollowObject(float Vmax, float Amax) Vmax: %3.5f Amax: %3.5f ACFlag: %b", Vmax, Amax, ACFlag));
		
		int returnValue = this.robotMotionService.getMotionAPI().initFollowObjectBridge();
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- initFollowObject(float Vmax, float Amax) Vmax: %3.5f Amax: %3.5f ACFlag: %b returnValue: %d", Vmax, Amax, ACFlag, returnValue));
		return returnValue;
	}

	@Override
	public int followObject() throws RemoteException {
		
		Log.i(TAG, String.format("Start -- followObject() ACFlag: %b", ACFlag));
		
		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- followObject() KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}			
		
		FollowObjectFlag = true;
		
		int returnValue = this.robotMotionService.getMotionAPI().followObjectBridge(ACFlag);
	
	    updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- followObject() ACFlag: %b returnValue: %d", ACFlag, returnValue));
		
		if (KidnappingFlag == true) {
            Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- followObject() KidnappingFlag: %b", KidnappingFlag));
            returnValue = e_rtn.FailDropIR_Lifted;

        }		
		
		FollowObjectFlag = false;
		
		return returnValue;
	}

	@Override
	public int stopFollowObject() throws RemoteException {
		
		Log.i(TAG, String.format("Start -- stopFollowObject() ACFlag: %b" , ACFlag));
		
		int returnValue = this.robotMotionService.getMotionAPI().stopFollowObjectBridge();
	
	    updateBaseWheelStatusInDB(true); 
		Log.i(TAG, String.format("End -- stopFollowObject() ACFlag: %b returnValue: %d", ACFlag, returnValue));
		return returnValue;
	}
	
	@Override
	public int setBaseMaxVelocity(float velocityMax) throws RemoteException {
		
		Log.i(TAG, String.format("Start -- setBaseMaxVelocity(float velocityMax) velocityMax: %3.5f ACFlag: %b", velocityMax, ACFlag));
		
		if ( getAntiDroppingStatusInDB() ) {
			
				if ((velocityMax > baseMoveSpeedMax) || (velocityMax < baseMoveSpeedMin)) {
                    Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- setBaseMaxVelocity(float velocityMax) ACFlag: %b velocityMax: %3.5f", ACFlag, velocityMax));					
					return e_rtn.FailOutOfBounds;
				}
			
		} else {
			
				if ((velocityMax > baseMoveSpeedMaxWithoutIR) || (velocityMax < baseMoveSpeedMinWithoutIR)) {
                    Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- setBaseMaxVelocity(float velocityMax) ACFlag: %b velocityMax: %3.5f", ACFlag, velocityMax));					
					return e_rtn.FailOutOfBounds;
				}
			
		} 
			
		Log.i(TAG, String.format("Check -- setBaseMaxVelocity(%3.3f)", velocityMax));
		float[] CmdData = new float[2];
		CmdData[0] = velocityMax;   // Upper
		CmdData[1] = -velocityMax;   // Lower /* second data is the minimum velocity. it should be negative or smaller maximum velocity */
		this.robotMotionService.getMotionAPI().setMotorVelocityBridge(e_MotorNo.Wheel_L, CmdData);
		int returnValue = this.robotMotionService.getMotionAPI().setMotorVelocityBridge(e_MotorNo.Wheel_R, CmdData);

		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- setBaseMaxVelocity(float velocityMax) velocityMax: %3.5f ACFlag: %b returnValue: %d" , velocityMax, ACFlag, returnValue));
		return returnValue;
	}
	
	@Override
	public int startLineFollower() throws RemoteException {
		
		Log.i(TAG, String.format("Start -- startLineFollower() ACFlag: %b", ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- startLineFollower() KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}			
		
		StartLineFollowerFlag = true;
		
		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1);
		Log.i(TAG, String.format("Check -- startLineFollower() zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		   int returnValue; 
		   if (zmc_obstacle_avoidance == 1) {
			   
				 if (getAvoidanceStatusInDB()) {					 
					   returnValue = this.robotMotionService.getMotionAPI().startLineFollowerBridge(e_AvoidMode.Normal);
					   Log.i(TAG, String.format("Check -- startLineFollower() e_AvoidMode.Normal"));
					 
				 } else {					 
					   returnValue = this.robotMotionService.getMotionAPI().startLineFollowerBridge(e_AvoidMode.ByPass);
					   Log.i(TAG, String.format("Check -- startLineFollower() e_AvoidMode.ByPass"));		 
				 }				   
			   
		   }
		   else {
			   
				 if (getAvoidanceStatusInDB()) {					 
					   returnValue = this.robotMotionService.getMotionAPI().startLineFollowerBridge(e_AvoidMode.Normal);
					   Log.i(TAG, String.format("Check -- startLineFollower() e_AvoidMode.Normal"));
					 
				 } else {					 
					   returnValue = this.robotMotionService.getMotionAPI().startLineFollowerBridge(e_AvoidMode.ByPass);
					   Log.i(TAG, String.format("Check -- startLineFollower() e_AvoidMode.ByPass"));		 
				 }	

		   }		
		
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- startLineFollower() ACFlag: %b returnValue: %d", ACFlag, returnValue));
		
		if (KidnappingFlag == true) {
            Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- startLineFollower() KidnappingFlag: %b", KidnappingFlag));
            returnValue = e_rtn.FailDropIR_Lifted;

        }
		
		StartLineFollowerFlag = false;
		
		return returnValue;
	}

	@Override
	public int stopLineFollower() throws RemoteException {
		
		Log.i(TAG, String.format("Start -- stopLineFollower()  ACFlag: %b", ACFlag));
		
		int returnValue = this.robotMotionService.getMotionAPI().stopLineFollowerBridge();
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- stopLineFollower()  ACFlag: %b returnValue: %d", ACFlag, returnValue));
		return returnValue;
	}

	@Override
	public float calibrationLineFollower(int color) throws RemoteException {
		
		Log.i(TAG, String.format("Start -- calibrationLineFollower(int color) color: %d ACFlag: %b", color, ACFlag));
		
		float returnValue = this.robotMotionService.getMotionAPI().calLineFollowerBridge(color);
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- calibrationLineFollower(int color) color: %d ACFlag: %b returnValue: %3.5f", color, ACFlag, returnValue));
		return returnValue;
		
	}
	
	@Override
	public int relMoveToSpeedLevel(float relX, float relY, float relTheta, int speedLevel) throws RemoteException {

		Log.i(TAG, String.format("Start -- relMoveToSpeedLevel(float relX, float relY, float relTheta, int speedLevel) relX: %3.5f relY: %3.5f relTheta: %3.5f speedLevel: %d ACFlag: %b ", relX, relY, relTheta, speedLevel, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- relMoveToSpeedLevel(float relX, float relY, float relTheta, int speedLevel) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}			
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- relMoveToSpeedLevel(float relX, float relY, float relTheta, int speedLevel) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		float velocityMax = 0.1f;

		switch (speedLevel) {
			case 1:
			
			    if ( getAntiDroppingStatusInDB() ) {
					
					velocityMax = baseSpeedLevelArray[0][0];					
					
				} else {
					
                    velocityMax = baseSpeedLevelArrayWithoutIR[0][0];
					
				} 
				
				break;
				
			case 2:
			
				if ( getAntiDroppingStatusInDB() ) {
				
					velocityMax = baseSpeedLevelArray[1][0];
				
				} else {
					
					velocityMax = baseSpeedLevelArrayWithoutIR[1][0];			
					
				}
				
				break;
				
			case 3:
				
				if ( getAntiDroppingStatusInDB() ) {				
				
					velocityMax = baseSpeedLevelArray[2][0];
				
				} else {

					velocityMax = baseSpeedLevelArrayWithoutIR[2][0];			
				
				}	
				
				break;
				
			case 4:
			
			    if ( getAntiDroppingStatusInDB() ) 
				return e_rtn.FailOutOfBounds;

					velocityMax = baseSpeedLevelArrayWithoutIR[3][0];
				
				break;
				
			case 5:
			
			    if ( getAntiDroppingStatusInDB() ) 
				return e_rtn.FailOutOfBounds;
			
					velocityMax = baseSpeedLevelArrayWithoutIR[4][0];
				
				break;
				
			case 6:
			
			    if ( getAntiDroppingStatusInDB() ) 
				return e_rtn.FailOutOfBounds;
			
					velocityMax = baseSpeedLevelArrayWithoutIR[5][0];
				
				break;

			default:
				return e_rtn.FailOutOfBounds;
		}
		
		float [] CmdData = new float [2];
		CmdData[0] = velocityMax;
		CmdData[1] = -velocityMax;
		this.robotMotionService.getMotionAPI().setMotorVelocityBridge(e_MotorNo.Wheel_L, CmdData);
		this.robotMotionService.getMotionAPI().setMotorVelocityBridge(e_MotorNo.Wheel_R, CmdData);
                Log.i(TAG, String.format("Check -- setMotorVelocityBridge(short MotorNo, float[] CmdData) velocityMax: %3.5f ACFlag: %b", velocityMax, ACFlag));
	
		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1);
		Log.i(TAG, String.format("Check -- relMoveToSpeedLevel(float relX, float relY, float relTheta, int speedLevel) zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		// block the command that under the tolerance of MCU
		int returnValue = this.robotMotionService.getMotionAPI().blockNonsenseCommand(relX, relY, relTheta, 0);
		if(returnValue == e_rtn.Pass){
		   if (zmc_obstacle_avoidance == 1) {
			   
				 if (getAvoidanceStatusInDB()) {					 
					   returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.Normal);
					   Log.i(TAG, String.format("Check -- relMoveTo(float relX, float relY, float relTheta) e_AvoidMode.Normal"));
					 
				 } else {					 
					   returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.ByPass);
					   Log.i(TAG, String.format("Check -- relMoveTo(float relX, float relY, float relTheta) e_AvoidMode.ByPass"));		 
				 }				   
			   
		   }
		   else {
			   
			   	 if (getAvoidanceStatusInDB()) {					 
					   returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.Normal);
					   Log.i(TAG, String.format("Check -- relMoveTo(float relX, float relY, float relTheta) e_AvoidMode.Normal"));
					 
				 } else {					 
					   returnValue = this.robotMotionService.getMotionAPI().relMoveToBridge(relX, relY, relTheta, e_AvoidMode.ByPass);
					   Log.i(TAG, String.format("Check -- relMoveTo(float relX, float relY, float relTheta) e_AvoidMode.ByPass"));		 
				 }		

		   }
		}else if(returnValue == e_rtn.BlockCommand){
			returnValue = e_rtn.Pass;
		}
		
		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- relMoveToSpeedLevel(float relX, float relY, float relTheta, int speedLevel) relX: %3.5f relY: %3.5f relTheta: %3.5f returnValue: %d speedLevel: %d ACFlag: %b", relX, relY, relTheta, returnValue, speedLevel, ACFlag));
		
		if (KidnappingFlag == true) {
            Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- relMoveToSpeedLevel(float relX, float relY, float relTheta, int speedLevel) KidnappingFlag: %b", KidnappingFlag));
            returnValue = e_rtn.FailDropIR_Lifted;

        }
		
		return returnValue;

	}
	
	@Override
	public int setAvoidanceStatus(boolean enabled) throws RemoteException {

		Log.i(TAG, String.format("Start -- setAvoidanceStatus(boolean enabled) enabled: %b ACFlag: %b", enabled, ACFlag));

		int returnValue; 
		if (enabled == true) {
			
			returnValue =  this.robotMotionService.getMotionAPI().setAvoidanceModeBridge(e_AvoidMode.Normal);
			updateAvoidanceStatusInDB(true);
			
		} else {
			
		    returnValue =  this.robotMotionService.getMotionAPI().setAvoidanceModeBridge(e_AvoidMode.ByPass);
			updateAvoidanceStatusInDB(false);
			
		}
		
		Log.i(TAG, String.format("End -- setAvoidanceStatus(boolean enabled) enabled: %b returnValue: %d ACFlag: %b", enabled, returnValue, ACFlag));
		return returnValue;

	}
	
	@Override
	public boolean getAvoidanceStatus() throws RemoteException {

		Log.i(TAG, String.format("Start -- getAvoidanceStatus() ACFlag: %b", ACFlag));

		Cursor cursor = this.robotMotionService.getApplicationContext().getContentResolver().query(motionUri, new String[]{"id", "baseWheelLock", "avoidanceEnablement", "antiDroppingEnablement"}, null, null, null);
		cursor.moveToPosition(0);
		
		boolean returnValue = false;

		int avoidanceEnablement = cursor.getInt(2);
		Log.i(TAG, String.format("Check -- getAvoidanceStatus() avoidanceEnablement: %d", avoidanceEnablement));
		if (avoidanceEnablement == 1) {
			returnValue = true;
			Log.d(TAG, "Check -- getAvoidanceStatus() avoidanceEnablement == 1");
		} else if (avoidanceEnablement == 0) {
			returnValue = false;
			Log.d(TAG, "Check -- getAvoidanceStatus() avoidanceEnablement == 0");
		} else {
			Log.d(TAG, "Check -- getAvoidanceStatus() avoidanceEnablement is not 1 or 0");
		}

		cursor.close();
		
		Log.i(TAG, String.format("End -- getAvoidanceStatus() avoidanceEnablement: %d returnValue: %b ACFlag: %b", avoidanceEnablement, returnValue, ACFlag));	
		return returnValue;

	}

	
	@Override
	public int setAntiDroppingStatus(boolean enabled) throws RemoteException {
		
		Log.i(TAG, String.format("Start -- setAntiDroppingStatus(boolean enabled) enabled: %b ACFlag: %b", enabled, ACFlag));

		int returnValue;
                float [] CmdData = new float [2];
		
		if (enabled == true) {
			
			returnValue =  this.robotMotionService.getMotionAPI().enableAntiDroppingBridge((byte) 3, true);
			updateAntiDroppingStatusInDB(true);
			
		    CmdData[0] = 0.3f;
	    	    CmdData[1] = -0.3f;
		    this.robotMotionService.getMotionAPI().setMotorVelocityBridge(e_MotorNo.Wheel_L, CmdData);
		    this.robotMotionService.getMotionAPI().setMotorVelocityBridge(e_MotorNo.Wheel_R, CmdData);
			
		} else {
			
		    returnValue =  this.robotMotionService.getMotionAPI().enableAntiDroppingBridge((byte) 3, false);
			updateAntiDroppingStatusInDB(false);
			
		    CmdData[0] = 0.6f;
	            CmdData[1] = -0.6f;
		    this.robotMotionService.getMotionAPI().setMotorVelocityBridge(e_MotorNo.Wheel_L, CmdData);
		    this.robotMotionService.getMotionAPI().setMotorVelocityBridge(e_MotorNo.Wheel_R, CmdData);
			
		}
		
		Log.i(TAG, String.format("End -- setAntiDroppingStatus(boolean enabled) enabled: %b returnValue: %d ACFlag: %b", enabled, returnValue, ACFlag));
		return returnValue;

	}
	
	@Override
	public boolean getAntiDroppingStatus() throws RemoteException {

		Log.i(TAG, String.format("Start -- getAntiDroppingStatus()) ACFlag: %b", ACFlag));

		Cursor cursor = this.robotMotionService.getApplicationContext().getContentResolver().query(motionUri, new String[]{"id", "baseWheelLock", "avoidanceEnablement", "antiDroppingEnablement"}, null, null, null);
		cursor.moveToPosition(0);
		
		boolean returnValue = false;

		int antiDroppingEnablement = cursor.getInt(3);
		Log.i(TAG, String.format("Check -- getAntiDroppingStatus() antiDroppingEnablement: %d", antiDroppingEnablement));
		if (antiDroppingEnablement == 1) {
			returnValue = true;
			Log.d(TAG, "Check -- getAntiDroppingStatus() antiDroppingEnablement == 1");
		} else if (antiDroppingEnablement == 0) {
			returnValue = false;
			Log.d(TAG, "Check -- getAntiDroppingStatus() antiDroppingEnablement == 0");
		} else {
			Log.d(TAG, "Check -- getAntiDroppingStatus() antiDroppingEnablement is not 1 or 0");
		}

		cursor.close();
		
		Log.i(TAG, String.format("End -- getAntiDroppingStatus() antiDroppingEnablement: %d returnValue: %b ACFlag: %b", antiDroppingEnablement, returnValue, ACFlag));
		return returnValue;

	}
	
	@Override
	public int BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) throws RemoteException {

		Log.i(TAG, String.format("Start -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) X: %3.5f Y: %3.5f Theta: %3.5f Time: %3.5f ACFlag: %b", X, Y, Theta, Time, ACFlag));

		if (KidnappingFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailDropIR_Lifted -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) KidnappingFlag: %b", KidnappingFlag));
			return e_rtn.FailDropIR_Lifted;

		}	
		
		if (ACFlag == true) {
			Log.i(TAG, String.format("Return e_rtn.FailBatteryPluggedAC -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) ACFlag: %b", ACFlag));
			return e_rtn.FailBatteryPluggedAC;
		}

		float thetaABS =  Math.abs(Theta);
		double xDouble = (double) X;
		xDouble  = Math.abs(xDouble);
		double yDouble = (double) Y;
		yDouble  = Math.abs(yDouble);

		float distance = (float)  Math.sqrt (((xDouble*xDouble) + (yDouble*yDouble)));

		float baseMoveSpeedUser = distance / Time,
				baseRotateSpeedUser = thetaABS / Time;

		if ( getAntiDroppingStatusInDB() ) {
			
			if (distance != 0.0f) {
				
				if (baseMoveSpeedUser > baseMoveSpeedMax) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) ACFlag: %b baseMoveSpeedUser: %3.5f", ACFlag, baseMoveSpeedUser));
					return e_rtn.FailOutOfBounds;
				}
				
			} else {
				
				if (baseRotateSpeedUser > baseRotateSpeedMax) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) ACFlag: %b baseRotateSpeedUser: %3.5f", ACFlag, baseRotateSpeedUser));
					return e_rtn.FailOutOfBounds;
				}				

			}
				
		} else {

			if (distance != 0.0f) {
				
				if (baseMoveSpeedUser > baseMoveSpeedMaxWithoutIR) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) ACFlag: %b baseMoveSpeedUser: %3.5f", ACFlag, baseMoveSpeedUser));
					return e_rtn.FailOutOfBounds;
				}
				
			} else {
				
				if (baseRotateSpeedUser > baseRotateSpeedMaxWithoutIR) {
					Log.i(TAG, String.format("Return e_rtn.FailOutOfBounds -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) ACFlag: %b baseRotateSpeedUser: %3.5f", ACFlag, baseRotateSpeedUser));
					return e_rtn.FailOutOfBounds;
				}				

			}
		
		} 				
				
		int zmc_obstacle_avoidance = Settings.Global.getInt(this.robotMotionService.getApplicationContext().getContentResolver(), "zmc_obstacle_avoidance", 1);
		Log.i(TAG, String.format("Check -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) zmc_obstacle_avoidance: %d", zmc_obstacle_avoidance));

		Log.i(TAG, String.format("Check -- getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time) X: %3.5f Y: %3.5f Theta: %3.5f Time: %3.5f ACFlag: %b", X, Y, Theta, Time, ACFlag));

		int returnValue;
		if (zmc_obstacle_avoidance == 1) {

				 if (getAvoidanceStatusInDB()) {					 
						returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.Normal);
						Log.i(TAG, String.format("Check -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) e_AvoidMode.Normal"));
					 
				 } else {					 
						returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.ByPass);
						Log.i(TAG, String.format("Check -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) e_AvoidMode.ByPass")); 
				 }	
		

		}
		else {
				 if (getAvoidanceStatusInDB()) {					 
						returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.Normal);
						Log.i(TAG, String.format("Check -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) e_AvoidMode.Normal"));
					 
				 } else {					 
						returnValue = this.robotMotionService.getMotionAPI().basePosCtrlBridge(X, Y, Theta, Time, e_AvoidMode.ByPass);
						Log.i(TAG, String.format("Check -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) e_AvoidMode.ByPass")); 
				 }	
		}

		updateBaseWheelStatusInDB(true);
		Log.i(TAG, String.format("End -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) X: %3.5f Y: %3.5f Theta: %3.5f Time: %3.5f returnValue: %d ACFlag: %b", X, Y, Theta, Time, returnValue, ACFlag));

        if (KidnappingFlag == true) {
            Log.i(TAG, String.format("Replace returnValue with e_rtn.FailDropIR_Lifted -- BasePosCtrlWithoutLowerBound(float X, float Y, float Theta, float Time) KidnappingFlag: %b", KidnappingFlag));
            returnValue = e_rtn.FailDropIR_Lifted;

        }

		return returnValue;

	}
	
}
