// IMotionControl.aidl
package com.asus.robotmotionservicebeta;

// Declare any non-default types here with import statements

interface IMotionControl {
    /**
     * Ask RobotMotionService to move neck at assigned angle in yaw and pitch direction
     * @param yawAngle is absolute angle in yaw direction, unit: rad
     * @param yawTime is time comsuption to reach assigned angle, unit: sec
     * @param pitchAngle is absolute angle in pitch direction, unit: rad
     * @param pitchTime is time comsuption to reach assigned angle, unit: sec
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int ctrlNeckJoint(in float yawAngle, in float yawTime, in float pitchAngle, in float pitchTime);

    /**
     * Ask RobotMotionService to move base at assigned linear and angular velocity within time
     * Without safety check
     * @param vx is linear velocity, unit: m/s
     * @param wz is angular velocity, unit: rad/s
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int setBaseVel(in float vx, in float wz, in float time, in int avoidanceMode);

    /**
     * Ask RobotMotionService to move base at assigned linear and angular velocity
     * @param vx is linear velocity, unit: m/s
     * @param wz is angular velocity, unit: rad/s
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int ctrlBaseVel(in float vx, in float wz, in int avoidanceMode);

    /**
     * Ask RobotMotionService to move base in assigned direction
     * @param dir is direction of movement
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int remoteCtrlBase(in int dir, in int avoidanceMode);

    /**
     * Ask RobotMotionService to send command to MCU
     * @param cmdID is identification of command
     * @param cmdData is content of command
     *
     * @return 1 if task is successful else fail due to communication
     */
    int sendRawData(in int cmdID, in byte[] cmdData);

    /**
     * Ask RobotMotionService to Initialize line follower
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     */
    float calibrationLineFollower(in int color, in float refIntensity, in int avoidanceMode);

    /**
     * Ask RobotMotionService to Initialize line follower
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     */
    float initLineFollower(in int color, in float refIntensity, in int avoidanceMode);

    /**
     * Ask RobotMotionService to start line follower
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     *
     * @return 1 if task is terminated by user(complete successfully)
     *  else fail due to unexpected condition
     */
    int startLineFollower(in float refDistance, in float refIntensity, in int avoidanceMode);

    /**
     * Ask RobotMotionService to stop line follower
     *
     * @return 1 if task is successful
     */
    int stopLineFollower();
}
