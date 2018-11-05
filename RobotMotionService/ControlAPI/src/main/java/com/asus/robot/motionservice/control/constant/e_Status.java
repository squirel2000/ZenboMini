package com.asus.robot.motionservice.control.constant;

/**
 * Created by Justin_Liang on 2018/5/8.
 */

public class e_Status {
    public final static int TimeStamp = 0;       // 32-bit time stamp
    public final static int DropIRFlagSensorLevel = 1; // the raw data of drop IR flag
    public final static int SonarFlag = 2;
    public final static int CurrentFlag = 3;
    public final static int TempFlag = 4;
    public final static int NeckStatus = 5;
    public final static int BaseStatus = 6;
    public final static int DropIRFlag = 7;
    public final static int DockingStatus = 8;
    public final static int PathPlanningStatus = 9;     // Smooth path buffer flag
    public final static int ExceedVelBound = 10;        // Base position control flag
    public final static int PeripheralErrorFlag = 11;   // devices error flag

    // dropIR flag
//    public final static int DropIR_Flag_L45 = 0x01;
//    public final static int DropIR_Flag_L70 = 0x02;
//    public final static int DropIR_Flag_R45 = 0x04;
//    public final static int DropIR_Flag_R70 = 0x08;
//    public final static int DropIR_Flag_B60 = 0x10;
//    public final static int DropIR_Flag_All = 0x20;
//    public final static int DropIR_Flag_RegionB = 0x40;
//    public final static int DropIR_Flag_RegionD = 0x80;
    public final static int DropIR_Flag_FC = 0x01;
    public final static int DropIR_Flag_FL = 0x02;
    public final static int DropIR_Flag_FR = 0x04;

    // Over Current
    public final static int OC_Neck_Yaw = 0x01;
    public final static int OC_Neck_Pitch = 0x02;
    public final static int OC_Wheel_L = 0x04;
    public final static int OC_Wheel_R = 0x08;

    // Over Load
    public final static int OL_Neck_Yaw = 0x10;
    public final static int OL_Neck_Pitch = 0x20;
    public final static int OL_Wheel_L = 0x40;
    public final static int OL_Wheel_R = 0x80;

    // Over Temperature
    public final static int OT_Neck_Yaw = 0x01;
    public final static int OT_Neck_Pitch = 0x02;
    public final static int OT_Wheel_L = 0x04;
    public final static int OT_Wheel_R = 0x08;

    //ColorSensors Error (Peripheral Error)
    public final static int Color_Sensor_FC= 0x80;
    public final static int Color_Sensor_FL = 0x40;
    public final static int Color_Sensor_FR = 0x20;

    // PathPlanning Status
    public final static int TimeOut = 0x07; // bit0~bit2 00000111
}
