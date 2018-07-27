package com.asus.robot.motionservice.control.constant;

/**
 * Created by Justin_Liang on 2018/5/8.
 */

public class e_Sensor {
    public final static int TimeStamp = 0;
    public final static int LeftWheelEnc = 1;
    public final static int RightWheelEnc = 2;
    public final static int NeckYawEnc = 3;
    public final static int NeckPitchEnc = 4;
    public final static int Odometry_X = 5;
    public final static int Odometry_Y = 6;
    public final static int Odometry_Theta = 7;
    // DropIR distance (uint16) : B60, R70, R45, L70, L45
    public final static int DropIR_Dist_R60 = 8;
    public final static int DropIR_Dist_L60 = 9;
    public final static int DropIR_Dist_C60 = 10;
    // DropIR rate
    public final static int DropIR_Rate_R60 = 11;
    public final static int DropIR_Rate_L60 = 12;
    public final static int DropIR_Rate_C60 = 13;

    // Sonar
    public final static int Sonar_FL = 14;
    public final static int Sonar_FC = 15;
    public final static int Sonar_FR = 16;

    // Accelerometer, Gyro in body
    public final static int AccelBody_X = 17;
    public final static int AccelBody_Y = 18;
    public final static int AccelBody_Z = 19;
    public final static int GyroBody_X = 20;
    public final static int GyroBody_Y = 21;
    public final static int GyroBody_Z = 22;

    // Motors' current and PWM at yaw, pitch, LeftWheel and RightWheel
    public final static int MotorCurrent_Pitch = 23;
    public final static int MotorCurrent_LeftWheel = 24;
    public final static int MotorCurrent_RightWheel = 25;
    public final static int MotorPWM_Pitch = 26;
    public final static int MotorPWM_LeftWheel = 27;
    public final static int MotorPWM_RightWheel = 28;

    // The reference trajectories for neck joints at pitch
    public final static int RefTraj_Pitch = 29;
    // The reference speeds for the left and right wheels
    public final static int RefSpeed_LeftWheel = 30;
    public final static int RefSpeed_RightWheel = 31;
    // Color(RGB) sensor
    public final static int Color_CR = 32;
    public final static int Color_CG = 33;
    public final static int Color_CB = 34;
    public final static int Color_LR = 35;
    public final static int Color_LG = 36;
    public final static int Color_LB = 37;
    public final static int Color_RR = 38;
    public final static int Color_RG = 39;
    public final static int Color_RB = 40;
}
