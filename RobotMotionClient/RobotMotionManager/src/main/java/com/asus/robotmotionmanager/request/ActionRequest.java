package com.asus.robotmotionmanager.request;

import android.os.Bundle;

/**
 * Created by Justin_Liang on 2018/5/10.
 */

public class ActionRequest {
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

    private final int mRequest;
    private Bundle mBundle = new Bundle();

    /**
     * Bundle key word
     */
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


    /**
     * Constructor
     */
    protected ActionRequest(int request) {
        this.mRequest = request;
    }

    /**
     * Retrieve the general action to be performed, such as
     * {@link #REQUEST_NECK_POS_CTRL}. The action describes the general way the rest of
     * the information in the request should be interpreted
     *
     * @return The request
     */
    public int getRequest() {
        return mRequest;
    }

    /**
     * Retrieve extended data from the request.
     *
     * @return the value of an item that created by Builder
     */
    public Bundle getExtraBundle() {
        return mBundle;
    }

    /**
     * A builder for a motion request to do neck position control
     */
    public static class NeckPositionRequest {
        // default time is 1 sec
        private float yawAngle, yawTime = 1, pitchAngle, pitchTime = 1;

        public NeckPositionRequest setYawAngle(float yawAngle) {
            this.yawAngle = yawAngle;

            return this;
        }

        public NeckPositionRequest setYawTime(float yawTime) {
            this.yawTime = yawTime;

            return this;
        }

        public NeckPositionRequest setPitchAngle(float pitchAngle) {
            this.pitchAngle = pitchAngle;

            return this;
        }

        public NeckPositionRequest setPitchTime(float pitchTime) {
            this.pitchTime = pitchTime;

            return this;
        }

        public ActionRequest build() {
            ActionRequest actionRequest = new ActionRequest(REQUEST_NECK_POS_CTRL);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_YAWANGLE, yawAngle);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_YAWTIME, yawTime);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_PITCHANGLE, pitchAngle);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_PITCHTIME, pitchTime);

            return actionRequest;
        }
    }

    /**
     * A builder for a motion request to do base velocity control without safety check
     */
    public static class BaseSetVelocityRequest {
        private float vx, wz, time = 1;
        private int avoidanceMode;

        public BaseSetVelocityRequest setLinearVel(float vx) {
            this.vx = vx;

            return this;
        }

        public BaseSetVelocityRequest setAngularVel(float wz) {
            this.wz = wz;

            return this;
        }

        public BaseSetVelocityRequest setTime(float time) {
            this.time = time;

            return this;
        }

        public BaseSetVelocityRequest setAvoidanceMode(int avoidanceMode) {
            this.avoidanceMode = avoidanceMode;

            return this;
        }

        public ActionRequest build() {
            ActionRequest actionRequest = new ActionRequest(REQUEST_BASE_SET_VEL);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_VX, vx);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_WZ, wz);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_TIME, time);
            actionRequest.mBundle.putInt(BUNDLE_KEY_AVOIDANCEMODE, avoidanceMode);

            return actionRequest;
        }
    }

    /**
     * A builder for a motion request to do base velocity control
     */
    public static class BaseVelocityRequest {
        private float vx, wz;
        private int avoidanceMode;

        public BaseVelocityRequest setLinearVel(float vx) {
            this.vx = vx;

            return this;
        }

        public BaseVelocityRequest setAngularVel(float wz) {
            this.wz = wz;

            return this;
        }

        public BaseVelocityRequest setAvoidanceMode(int avoidanceMode) {
            this.avoidanceMode = avoidanceMode;

            return this;
        }

        public ActionRequest build() {
            ActionRequest actionRequest = new ActionRequest(REQUEST_BASE_CTRL_VEL);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_VX, vx);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_WZ, wz);
            actionRequest.mBundle.putInt(BUNDLE_KEY_AVOIDANCEMODE, avoidanceMode);

            return actionRequest;
        }
    }

    /**
     * A builder for a motion request to do base velocity control according to assigned direction
     */
    public static class BaseRemoteRequest {
        private int dir, avoidanceMode;

        public BaseRemoteRequest setDirection(int dir) {
            this.dir = dir;

            return this;
        }

        public BaseRemoteRequest setAvoidanceMode(int avoidanceMode) {
            this.avoidanceMode = avoidanceMode;

            return this;
        }

        public ActionRequest build() {
            ActionRequest actionRequest = new ActionRequest(REQUEST_BASE_REMOTE);
            actionRequest.mBundle.putInt(BUNDLE_KEY_DIR, dir);
            actionRequest.mBundle.putInt(BUNDLE_KEY_AVOIDANCEMODE, avoidanceMode);

            return actionRequest;
        }
    }

    /**
     * A builder for a motion request to do line follower
     */
    public static class StartLineFollower {
        private float refDistance, refIntensity;
        private int avoidanceMode;

        public StartLineFollower setRefDistance(float refDistance) {
            this.refDistance = refDistance;

            return this;
        }

        public StartLineFollower setRefIntensity(float refIntensity) {
            this.refIntensity = refIntensity;

            return this;
        }

        public StartLineFollower setAvoidanceMode(int avoidanceMode) {
            this.avoidanceMode = avoidanceMode;

            return this;
        }

        public ActionRequest build() {
            ActionRequest actionRequest = new ActionRequest(REQUEST_START_LINE_FOLLOWER);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_REFDIST, refDistance);
            actionRequest.mBundle.putFloat(BUNDLE_KEY_REFINTENSITY, refIntensity);
            actionRequest.mBundle.putInt(BUNDLE_KEY_REFDIST, avoidanceMode);

            return actionRequest;
        }
    }

    /**
     * A builder for a motion request to terminate line follower
     */
    public static class StopLineFollower {
        public ActionRequest build() {
            ActionRequest actionRequest = new ActionRequest(REQUEST_STOP_LINE_FOLLOWER);
            float[] targetPose = new float[]{0};
            actionRequest.mBundle.putFloatArray(BUNDLE_KEY_TARGETPOSE, targetPose);

            return actionRequest;
        }
    }

    public static class McuRawData {
        private int cmdID;
        private byte[] cmdData;

        public McuRawData setCmdID(int cmdID) {
            this.cmdID = cmdID;

            return this;
        }

        public McuRawData setCmdData(byte[] cmdData) {
            this.cmdData = cmdData;

            return this;
        }

        public ActionRequest build(){
            ActionRequest actionRequest = new ActionRequest(REQUEST_SEND_RAW_DATA);
            actionRequest.mBundle.putInt(BUNDLE_KEY_CMDID, cmdID);
            actionRequest.mBundle.putByteArray(BUNDLE_KEY_TARGETPOSE, cmdData);

            return actionRequest;
        }
    }
}
