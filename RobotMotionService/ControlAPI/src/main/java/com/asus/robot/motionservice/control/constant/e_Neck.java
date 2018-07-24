package com.asus.robot.motionservice.control.constant;

/**
 * Created by Justin_Liang on 2018/5/10.
 */

public class e_Neck {
    public final static int YawBusy = 0x01;
    public final static int PitchBusy = 0x02;
    public final static int YawError = 0x04;        // Not defined in MCU yet on 2017/6/28
    public final static int PitchError = 0x08;      // Not defined in MCU yet on 2017/6/28
    public final static int YawFWError = 0x10;
    public final static int PitchFWError = 0x20;
    public final static int YawHWError = 0x40;
    public final static int PitchHWError = 0x80;
}
