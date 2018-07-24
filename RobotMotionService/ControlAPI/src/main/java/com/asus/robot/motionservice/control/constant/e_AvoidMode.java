package com.asus.robot.motionservice.control.constant;

/**
 * Created by Justin_Liang on 2018/5/28.
 */

public class e_AvoidMode {
    public final static short ByPass = 0x00;
    public final static short Normal = 0x01;
    public final static short Simple = 0x02;    // Stop, if obstacle is detected
    public final static short Door = 0x03;
    public final static short Corridor = 0x04;
}
