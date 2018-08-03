// IMotionControl.aidl
package com.asus.robot.motionservice.aidl;

// Declare any non-default types here with import statements

interface IMotionControl {

    /**
     * Ask RobotMotionService to stop assigned motor during given time if possible
     * @param motorNo is serial number of motor
     * @param stopTime is time interval to make motor stop
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int Stop(in int motorNo, in float stopTime);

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
     * @param time is time comsuption to reach assigned velocity, unit: sec
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int setTaskSpaceVel(in float vx, in float wz, in float time);

    /**
     * Ask RobotMotionService to move base at assigned linear and angular velocity
     * @param vx is linear velocity, unit: m/s
     * @param wz is angular velocity, unit: rad/s
     * @param time is time comsuption to reach assigned velocity, unit: sec
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int ctrlBaseVel(in float vx, in float wz, in float time, in int avoidanceMode);

    /**
     * Ask RobotMotionService to move base in assigned direction
     * @param dir is direction of movement
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int remoteCtrlBase(in int dir, in int avoidanceMode);

    /**
     * Ask RobotMotionService to move neck at assigned angular velocity
     * @param yawVel is linear velocity, unit: rad/s
     * @param pitchVel is angular velocity, unit: rad/s
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int ctrlNeckVel(in float yawVel, in float pitchVel);

    /**
     * Ask RobotMotionService to move neck in assigned direction
     * @param dir is direction of movement
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int remoteCtrlNeck(in int dir);

    /**
     * Ask RobotMotionService to move base in assigned relative distance
     * @param relX is distance of movement in current robot facing direction, unit: m
     * @param relY is distance of movement in current robot side direction, unit: m
     * @param relTheta is angular distance of movement, unit: rad
     * @param time if > 0 switch to base postion control, unit: sec
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int relMoveTo(in float relX, in float relY, in float relTheta, in float time, in int AvoidMode);

    /**
     * Ask RobotMotionService to change tempo of specific action
     * @param tempo if < 1 means that action will be fast else will be slow
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int adjustTempo(in float tempo);

    /**
     * Ask RobotMotionService to do some actions which are defined in script
     * @param ItemNo is action number
     * @param chargingStatus if true only neck action will be executed
     * else both neck and base will be executed
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int controlSpecificAction(in int ItemNo, in boolean chargingStatus);

    /**
     * Ask RobotMotionService to stop controlSpecificAtion
     * @param CanStop if true stop the currect specific ation
     * Note: Due to even stop the specific ation, robot will return the pose before controlSpecificAtion
     * Therefore, the return value should be the result of controlSepcificAction, not controlSpecificActionStop
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int controlSpecificActionStop(in boolean CanStop);

    /**
     * Ask RobotMotionService to Calibration line follower
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     */
    float calibrationLineFollower(in int color, in float refIntensity, in int avoidanceMode);

    /**
     * Ask RobotMotionService to Initialize line follower
     * @param avoidanceMode is enalbe/disable obstacle-avoidance
     */
    float initLineFollower(in int color, in float refIntensity, in int avoidanceMode);
    /**
     * Ask RobotMotionService to track user(only facing to user)
     * @param cvYawAngle the angle between user and center of screen in yaw direction
     * @param cvPitchAngle the angle between user and center of screen in pitch direction(but not supported in Junior)
     * @param ACFlag if true the wheel won't drive
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int trackUser(in float cvYawAngle, in float cvPitchAngle, in boolean ACFlag);

    /**
     * Ask RobotMotionService to initialize followUser API
     * @param N/A
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int initFollowUser();

    /**
     * Ask RobotMotionService to follow user
     * @param cvYawAngle the angle between user and center of screen in yaw direction
     * @param cvPitchAngle the angle between user and center of screen in pitch direction(but not supported in Junior)
     * @param cvRadius the distance between user and robot in facing direction
     * @param PersonDetectFlag if true means that robot find the user
     * @param ACFlag if true the wheel won't drive
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int followUser(float cvYawAngle, float cvPitchAngle, float cvRadius, boolean PersonDetectFlag, boolean ACFlag);

    /**
     * Ask RobotMotionService to initialize / execute / stop the object-following plugin
     * @param Vmax the max. velocity of the wheels\
     * @param Amax the max. acceleration of the wheels
     * @param ACFlag if true the wheel won't drive
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int initFollowObject(in float Vmax, in float Amax);

    int followObject(boolean ACFlag);

    int stopFollowObject();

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

    /**
    * Ask RobotMotionService to enable/disable cliff sensor
    *
    * @return 1 if task is successful
    */
    int enableAntiDropping(in byte DropIRNo, in boolean mode);

    /* The following functions only for internal test, the quality is not guaranteed */

    /**
     * Ask RobotMotionService to send command to MCU
     * @param cmdID is identification of command
     * @param cmdData is content of command
     *
     * @return 1 if task is successful else fail due to communication
     */
    int sendRawData(in int cmdID, in byte[] cmdData);

    int setParameters(in int CmdID, in float[] CmdData);

    /**
     * Ask RobotMotionService to modify the max. of robot linear velocity
     * @param velocityMax is new velocity bound
     *
     * @return 1 if task is successful else fail due to communication
     */
    int setBaseMaxVelocity (in float velocityMax);

    /**
     * Ask RobotMotionService to revise the odometry of robot
     * @param odomX is new odometry in robot facing direction
     * @param odomY is new odometry in robot side direction
     *
     * @return 1 if task is successful else fail due to communication
     */
    int resetOdometry(in float odomX, in float odomY, in float odomTheta);
    int setMotorParameter(in int CmdID, in int MotorNo, in int Type, in float[] CmdData);
    int setMotorVelocity(in int MotorNo, in float[] CmdData);
    int setMotorAcceleration(in int MotorNo, in float[] CmdData);

    /**
     * Ask RobotMotionService to move base in assigned absolute distance based on current odometry
     * @param absX is distance of movement in current robot facing direction, unit: m
     * @param absY is distance of movement in current robot side direction, unit: m
     * @param absTheta is angular distance of movement, unit: rad
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int absMoveTo(in float absX, in float absY, in float absTheta);

    /**
     * Ask RobotMotionService to record current odometry as a reference coordinate in order to use absMoveTo
     * @param DummyCoordinate if true record current odometry in MotionAPI
     *
     * @return 1 if task is successful else fail due to unexpected condition
     */
    int createDummyCoordinate(in boolean DummyCoordinate);

    /**
     * Ask RobotMotionService to show the version
     *
     * @return version
     */
    String getVersionNO();
}
