package com.asus.robot.motionservice.control;

import android.util.Log;

import com.asus.robot.motionservice.control.Class.RobotSpec;
import com.asus.robot.motionservice.control.constant.e_Sensor;
import com.asus.robot.motionservice.control.constant.e_rtn;
import com.asus.robot.motionservice.control.constant.e_Status;

import java.util.ArrayList;

/**
 * Created by Leocy_Cheng on 2018/7/9.
 */

public class LineFollower {

    private final String TAG = this.getClass().getSimpleName();

    private float[] SensorData;
    private int[] StatusData;

    public ParamLineTracking mParam = new ParamLineTracking();

    // time variables for color detection
    private long lLastColorTime = System.currentTimeMillis();

    // time variable for line tracking
    public long lLastOnLineTime = System.currentTimeMillis();

    //time variables for control
    public long lLastControlTime = System.currentTimeMillis();

    // color variables
    private ArrayList<Integer> RGB_temp = new ArrayList<Integer>();

    // MotionUtil
    MotionUtil mMotionUtil = new MotionUtil();

    // fCtrlVel
    float[] fCtrlVel = {0.0f, 0.0f, 1.0f}; //{vx, vw, onchange}
    float fBehaviorVxRatio = 1.0f; // change speed by behavior
    float fColorVxRatio = 1.0f; // speed down when mRGBCenter.color != black;

    // recovery
    boolean bRecovery = false;
    private long lRecoveryTime = System.currentTimeMillis();

    // PD control, error, error_dot, last error
    private float fError = 0;
    private float fErrorDot = 0;
    private float fLastError = 0;

    // RGBSensors
    private RGBSensor mRGBCenter = new LineFollower.RGBSensor();
    private RGBSensor mRGBLeft = new LineFollower.RGBSensor();
    private RGBSensor mRGBRight = new LineFollower.RGBSensor();
    private long lColorChangeTime = System.currentTimeMillis();
    public boolean bColorChangeFlag = false;

    public static class RGBSensor {
        // Center, Left, Right
        int label = 0;
        int color = 0;
        float gray = 0.0f;
        boolean changed = false;
        float r = 0.0f;
        float g = 0.0f;
        float b = 0.0f;
    }

    public void initLineFollower() {
        mRGBCenter.label = mParam.e_center;
        mRGBLeft.label = mParam.e_left;
        mRGBRight.label = mParam.e_right;
        bColorChangeFlag = false;
        lColorChangeTime = System.currentTimeMillis();
        lLastOnLineTime = System.currentTimeMillis();
        lLastColorTime = System.currentTimeMillis();
        lLastControlTime = System.currentTimeMillis();
        lRecoveryTime = 0;
        fCtrlVel[mParam.e_vx] = 0.0f;
        fCtrlVel[mParam.e_vz] = 0.0f;
        fBehaviorVxRatio = 1.0f;
        fColorVxRatio = 1.0f;
        fError = 0.0f;
        fErrorDot = 0.0f;
        fLastError = 0.0f;
        if (RGB_temp.size() > 0) RGB_temp.clear();
        bRecovery = false;
    }

    public void colorSensorChanged() {
        lColorChangeTime = System.currentTimeMillis();
        bColorChangeFlag = true;
    }

    public int lineFollowingStatus(int[] StatusData) {
        this.StatusData = StatusData;
        //check on line is or not
        if ((mRGBCenter.color != mParam.e_color_other) || (mRGBLeft.color != mParam.e_color_other) || (mRGBRight.color != mParam.e_color_other))
            lLastOnLineTime = System.currentTimeMillis();
        long diff_time = System.currentTimeMillis() - lLastOnLineTime;
        if (diff_time > 4000) {
            // print log
            Log.i(TAG, String.format("lineFollowingStatus: timeout, cannot find tracking line over 4 secs = (%d)", diff_time));
            // return error
            return e_rtn.FailTrackLineTimeOut;
        }
        // check device error flag(rgb sensors error flag)
        if(( StatusData[e_Status.PeripheralErrorFlag] & (e_Status.Color_Sensor_FC | e_Status.Color_Sensor_FL |e_Status.Color_Sensor_FR)) != 0 ){
            Log.i(TAG, String.format("lineFollowingStatus: PeripheralErrorFlag = %d", StatusData[e_Status.PeripheralErrorFlag]));
            return e_rtn.FailSensorNonUpdate;
        }
        //check color sensor changed
        long color_diff_time = System.currentTimeMillis() - lColorChangeTime;
        if(color_diff_time > 1000){
            // print log
            Log.i(TAG, String.format("lineFollowingStatus: Sensor is not update 1 secs = (%d)", color_diff_time));
            // return error
            return e_rtn.FailSensorNonUpdate;
        }
        return e_rtn.Pass;
    }

    public int lineFollowingBehavior() {
        if (mRGBCenter.changed == true) {
            return decideBehavior(mRGBCenter.color);
        }
        return mParam.e_behavior_unchanged;
    }

    private float[] recoverySafty(){
        float [] result = {mParam.vx_xb,mParam.vz_xb,mParam.vx_threshold,mParam.vz_threshold};
        long recovery_time_interval = System.currentTimeMillis() - lRecoveryTime;
        if ( recovery_time_interval < 1000){
            result [mParam.e_recovery_vx_xb] = mParam.vx_xb_recovery;
            result [mParam.e_recovery_vz_xb] = mParam.vz_xb_recovery;
            result [mParam.e_recovery_vx_threshold] = mParam.vx_threshold_recovery;
            result [mParam.e_recovery_vz_threshold] = mParam.vz_threshold_recovery;
        } else if ( ( recovery_time_interval >= 1000 ) && (recovery_time_interval < mParam.recovery_saftytime)){
            result [mParam.e_recovery_vx_xb] = mParam.vx_xb_recovery + (mParam.vx_xb - mParam.vx_xb_recovery) * recovery_time_interval / mParam.recovery_saftytime;
            result [mParam.e_recovery_vz_xb] = mParam.vz_xb_recovery + (mParam.vz_xb - mParam.vz_xb_recovery) * recovery_time_interval / mParam.recovery_saftytime;
            result [mParam.e_recovery_vx_threshold] = mParam.vx_threshold_recovery + (mParam.vx_threshold - mParam.vx_threshold_recovery) * recovery_time_interval / mParam.recovery_saftytime;
            result [mParam.e_recovery_vz_threshold] = mParam.vz_threshold_recovery + (mParam.vz_threshold - mParam.vz_threshold_recovery) * recovery_time_interval / mParam.recovery_saftytime;
        }
        Log.i(TAG, String.format("recoverySafty result = %f, %f",result [0], result [1]));
        return result;
    }

    public float[] lineTrackingVelocity() {
        float[] vel = new float[2]; //{vx, vw}
        // flag bRecovery
        if (mRGBCenter.changed == true || mRGBLeft.changed == true || mRGBRight.changed == true) {
            if (bRecovery == true) {
                if (mRGBCenter.color != mParam.e_color_other || mRGBLeft.color != mParam.e_color_other || mRGBRight.color != mParam.e_color_other) {
                    bRecovery = false;
                    lRecoveryTime = System.currentTimeMillis();
                }
            } else if ((mRGBCenter.color == mParam.e_color_other) && (mRGBLeft.color == mParam.e_color_other) && (mRGBRight.color == mParam.e_color_other)) {
                bRecovery = true;
            }
        }
        //check bRecovery
        if (bRecovery == true) {
            fCtrlVel[mParam.e_vx] = mParam.vx_recovery;
            fCtrlVel[mParam.e_vz] = 0.0f;
            // print log (nor_gray_r, nor_gray_l, avg_pr_pl, sampling_time = 0.0f)
            Log.i(TAG, String.format("lineTrackingVelocity: " +
                    "%.3f, %.3f, %.3f, %b, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %d, %d, %d, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f",
                    SensorData[e_Sensor.Odometry_X], SensorData[e_Sensor.Odometry_Y], SensorData[e_Sensor.Odometry_Theta],
                    bRecovery, fCtrlVel[mParam.e_vx], fCtrlVel[mParam.e_vz], 0.0f, 0.0f, fError, 0.0f, 0.0f,
                    fBehaviorVxRatio, fColorVxRatio, mRGBCenter.color, mRGBLeft.color, mRGBRight.color,
                    SensorData[e_Sensor.DropIR_Rate_C60], SensorData[e_Sensor.DropIR_Dist_C60], SensorData[e_Sensor.DropIR_Rate_L60], SensorData[e_Sensor.DropIR_Dist_L60], SensorData[e_Sensor.DropIR_Rate_R60], SensorData[e_Sensor.DropIR_Dist_R60],
                    SensorData[e_Sensor.RefSpeed_LeftWheel], SensorData[e_Sensor.RefSpeed_RightWheel]));
        } else {
            if (mRGBLeft.changed == true || mRGBRight.changed == true) {

                float nor_gray_l = mRGBLeft.gray / 255.0f;
                float nor_gray_r = mRGBRight.gray / 255.0f;
                float avg_pr_pl = 0.5f * (nor_gray_r + nor_gray_l);
                long current_time = System.currentTimeMillis();
                float sampling_time = (current_time - lLastControlTime)/1000.0f;
                float[] ctrl_parameter ;
                // When recovery than set control parameter to conservative
                ctrl_parameter = recoverySafty();

                fError = nor_gray_r - nor_gray_l; //P
                fErrorDot = fError - fLastError; //D
                fLastError = fError;
                fError = mParam.kp * fError + (mParam.kd * fErrorDot / sampling_time); //PD
                lLastControlTime = System.currentTimeMillis();

                float vx = mParam.vel_vx[mParam.e_max] * generateVx(fError, ctrl_parameter[mParam.e_recovery_vx_threshold], ctrl_parameter[mParam.e_recovery_vx_xb], mParam.vx_yb)
                        * generateVxRatio(avg_pr_pl, mParam.vx_ratio_xa, mParam.vx_ratio_xb, mParam.vx_ratio_xc, mParam.vx_ratio_xd, mParam.vx_ratio_ya, mParam.vx_ratio_yb, mParam.vx_ratio_yc)
                        * fBehaviorVxRatio;
                float vz = mParam.vel_vz[mParam.e_max] * generateVz(fError, ctrl_parameter[mParam.e_recovery_vz_threshold], ctrl_parameter[mParam.e_recovery_vz_xb], mParam.vz_ya)
                        * generateVxRatio(avg_pr_pl, mParam.vz_ratio_xa, mParam.vz_ratio_xb, mParam.vz_ratio_xc, mParam.vz_ratio_xd, mParam.vz_ratio_ya, mParam.vz_ratio_yb, mParam.vz_ratio_yc);
                fCtrlVel[mParam.e_vx] = mMotionUtil.Bound(vx, fCtrlVel[mParam.e_vx] - (RobotSpec.Amax*0.025f), fCtrlVel[mParam.e_vx] + mParam.vx_accl_upper);
                fCtrlVel[mParam.e_vz] = mMotionUtil.Bound(vz, fCtrlVel[mParam.e_vz] - Float.MAX_VALUE, fCtrlVel[mParam.e_vz] + Float.MAX_VALUE);
                // print log
                Log.i(TAG, String.format("lineTrackingVelocity: " +
                        "%.3f, %.3f, %.3f, %b, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %d, %d, %d, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.3f",
                        SensorData[e_Sensor.Odometry_X], SensorData[e_Sensor.Odometry_Y], SensorData[e_Sensor.Odometry_Theta],
                        bRecovery, fCtrlVel[mParam.e_vx], fCtrlVel[mParam.e_vz], nor_gray_r, nor_gray_l, fError, avg_pr_pl, sampling_time,
                        fBehaviorVxRatio, fColorVxRatio, mRGBCenter.color, mRGBLeft.color, mRGBRight.color,
                        SensorData[e_Sensor.DropIR_Rate_C60], SensorData[e_Sensor.DropIR_Dist_C60], SensorData[e_Sensor.DropIR_Rate_L60], SensorData[e_Sensor.DropIR_Dist_L60], SensorData[e_Sensor.DropIR_Rate_R60], SensorData[e_Sensor.DropIR_Dist_R60],
                        SensorData[e_Sensor.RefSpeed_LeftWheel], SensorData[e_Sensor.RefSpeed_RightWheel]));
            }
        }
        vel[mParam.e_vx] = fCtrlVel[mParam.e_vx];
        vel[mParam.e_vz] = fCtrlVel[mParam.e_vz];
        return vel;
    }

    public void updateAllSensors(float[] mSensorData) {
        this.SensorData = mSensorData;
        getUpdatedRGBValue(mRGBCenter);
        getUpdatedRGBValue(mRGBLeft);
        getUpdatedRGBValue(mRGBRight);
        if (mRGBCenter.changed == true) {
            mRGBCenter.gray = getGray(mRGBCenter);
            float[] hsl_c = getHSL(mRGBCenter);
            mRGBCenter.color = recognizeColor(hsl_c);
            Log.i(TAG, String.format("computeAllSensors: center = r, g, b, h, s, l, color = %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %d", mRGBCenter.r, mRGBCenter.g, mRGBCenter.b, hsl_c[mParam.e_h], hsl_c[mParam.e_s], hsl_c[mParam.e_l], mRGBCenter.color));
        }
        if (mRGBLeft.changed == true) {
            mRGBLeft.gray = getGray(mRGBLeft);
            float[] hsl_l = getHSL(mRGBLeft);
            mRGBLeft.color = recognizeColor(hsl_l);
            // Log.i(TAG, String.format("computeAllSensors: Left change,   (R, G, B, gray, color, change) = (%.2f, %.2f, %.2f, %.2f, %d)", mRGBLeft.r, mRGBLeft.g, mRGBLeft.b, mRGBLeft.gray/255f, mRGBLeft.color));
        }
        if (mRGBRight.changed == true) {
            mRGBRight.gray = getGray(mRGBRight);
            float[] hsl_r = getHSL(mRGBRight);
            mRGBRight.color = recognizeColor(hsl_r);
            // Log.i(TAG, String.format("computeAllSensors: Right change,  (R, G, B, gray, color, change) = (%.2f, %.2f, %.2f, %.2f, %d)", mRGBRight.r, mRGBRight.g, mRGBRight.b, mRGBRight.gray/255f, mRGBRight.color));
        }
    }

    //   getUpdateRGB by SensorManager
    public RGBSensor getUpdatedRGBValue(RGBSensor rgb) {
//         Log.i(TAG, "getUpdatedRGBValue, " + String.format("input %s = %b, %.5f, %.5f, %.5f", rgb.label, rgb.changed, rgb.r, rgb.g, rgb.b));
        if (rgb.label == mParam.e_center) {
            if ((rgb.r != SensorData[e_Sensor.Color_CR]) || (rgb.g != SensorData[e_Sensor.Color_CG]) || (rgb.b !=  SensorData[e_Sensor.Color_CB])) {
                rgb.changed = true;
                rgb.r = SensorData[e_Sensor.Color_CR];
                rgb.g = SensorData[e_Sensor.Color_CG];
                rgb.b = SensorData[e_Sensor.Color_CB];
            } else rgb.changed = false;
        } else if (rgb.label == mParam.e_left) {
            if ((rgb.r != SensorData[e_Sensor.Color_LR]) || (rgb.g != SensorData[e_Sensor.Color_LG]) || (rgb.b !=  SensorData[e_Sensor.Color_LB])) {
                rgb.changed = true;
                rgb.r = SensorData[e_Sensor.Color_LR];
                rgb.g = SensorData[e_Sensor.Color_LG];
                rgb.b = SensorData[e_Sensor.Color_LB];
            } else rgb.changed = false;
        } else if (rgb.label == mParam.e_right) {
            if ((rgb.r != SensorData[e_Sensor.Color_RR]) || (rgb.g != SensorData[e_Sensor.Color_RG]) || (rgb.b !=  SensorData[e_Sensor.Color_RB])) {
                rgb.changed = true;
                rgb.r = SensorData[e_Sensor.Color_RR];
                rgb.g = SensorData[e_Sensor.Color_RG];
                rgb.b = SensorData[e_Sensor.Color_RB];
            } else rgb.changed = false;
        } else Log.i(TAG, String.format("rgb_name = %d, ", rgb.label) + "Please define it");
        // Log.i(TAG,String.format("getUpdatedRGBValue, output %d = %b, %.5f, %.5f, %.5f", rgb.label, rgb.changed, rgb.r, rgb.g, rgb.b));
        return rgb;
    }

    public float generateVx(float x, float xa, float xb, float yb) {
        float vx;
        float abs_x = Math.abs(x);
        if (xa > xb) vx = yb;
        else if (abs_x <= xa) vx = 1.0f;
        else if (abs_x >= xb) vx = yb;
        else vx = yb + (1.0f - yb) * (abs_x - xb) / (xa - xb);
        return vx;
    }

    public float generateVz(float x, float xa, float xb, float ya) {
        float vz;
        float abs_x = Math.abs(x);
        if (xa > xb) vz = 1.0f;
        else if (abs_x <= xa) vz = 0.0f;
        else if (abs_x >= xb) vz = 1.0f;
        else vz = ya + (1.0f - ya) * (abs_x - xa) / (xb - xa);
        if (x < 0.0f) vz = -1.0f * vz;
        return vz;
    }

    public float generateVxRatio(float x, float xa, float xb, float xc, float xd, float ya, float yb, float yc) {
        float vx_ratio;
        float abs_x = Math.abs(x);
        if (abs_x < xa) vx_ratio = ya;
        else if (abs_x >= xa && abs_x < xb) vx_ratio = (abs_x - xa) * (yb - ya) / (xb - xa) + ya;
        else if (abs_x >= xb && abs_x < xc) vx_ratio = yb;
        else if (abs_x >= xc && abs_x < xd) vx_ratio = (abs_x - xc) * (yc - yb) / (xd - xc) + yb;
        else vx_ratio = yc;
        return vx_ratio;
    }

    public void behaviorChangeSpeed(int input) {
        if (input == mParam.e_behavior_speed_down) fBehaviorVxRatio = 0.5f;
        else if (input == mParam.e_behavior_speed_up) fBehaviorVxRatio = 1.5f;
        else if (input == mParam.e_behavior_speed_normal) fBehaviorVxRatio = 1.0f;
    }

    public void colorChangeSpeed() {
        if (mRGBCenter.color == mParam.e_color_k) fColorVxRatio = 1.0f;
        else fColorVxRatio = 0.75f;
    }
    
    public float[] getHSL(RGBSensor rgb) {
        // Log.i(TAG, "getHSL, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb.r, rgb.g, rgb.b));
        float[] hsl = {0.0f, 0.0f, 0.0f};
        float rgb_r = rgb.r / 255.0f;
        float rgb_g = rgb.g / 255.0f;
        float rgb_b = rgb.b / 255.0f;
        float max_rgb = Math.max(Math.max(rgb_r, rgb_g), rgb_b);
        float min_rgb = Math.min(Math.min(rgb_r, rgb_g), rgb_b);
        // get h
        if (max_rgb == min_rgb)
            hsl[mParam.e_h] = 0.0f;
        else if ((max_rgb == rgb_r) && (rgb_g >= rgb_b))
            hsl[mParam.e_h] = 60.0f * (rgb_g - rgb_b) / (max_rgb - min_rgb);
        else if ((max_rgb == rgb_r) && (rgb_g < rgb_b))
            hsl[mParam.e_h] = 60.0f * (rgb_g - rgb_b) / (max_rgb - min_rgb) + 360.0f;
        else if (max_rgb == rgb_g)
            hsl[mParam.e_h] = 60.0f * (rgb_b - rgb_r) / (max_rgb - min_rgb) + 120.0f;
        else if (max_rgb == rgb_b)
            hsl[mParam.e_h] = 60.0f * (rgb_r - rgb_g) / (max_rgb - min_rgb) + 240.0f;
        // get l
        hsl[mParam.e_l] = 0.5f * (max_rgb + min_rgb);
        // get s
        if ((hsl[mParam.e_l] == 0.0f) || (max_rgb == min_rgb))
            hsl[mParam.e_s] = 0.0f;
        else if ((hsl[mParam.e_l] > 0.0f) && (hsl[mParam.e_l] <= 0.5f))
            hsl[mParam.e_s] = (max_rgb - min_rgb) / (max_rgb + min_rgb);
        else if (hsl[mParam.e_l] > 0.5f)
            hsl[mParam.e_s] = (max_rgb - min_rgb) / (2.0f - max_rgb - min_rgb);
        // Log.i(TAG, "getHSL, output hsl = " + Arrays.toString(hsl));
        return hsl;
    }

    public float getGray(RGBSensor rgb) {
        // Log.i(TAG, "getGray, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb.r, rgb.g, rgb.b));
        float gray = (rgb.r + rgb.g + rgb.b) / 3.0f;
        // Log.i(TAG, "getGray, output gray = " + String.format("%.3f", gray));
        return gray;
    }

    public int recognizeColor(float[] hsl) {
        // r, g, b, k, other = 1, 2, 3, 4, 0
        // Log.i(TAG, "recognizeColor, input hsl = " + String.format("%.3f, %.3f, %.3f", hsl[mParam.e_h], hsl[mParam.e_s], hsl[mParam.e_l]));
        int color = mParam.e_color_other;
        if (hsl[mParam.e_h] > 0.0f && hsl[mParam.e_h] < 20.0f && hsl[mParam.e_s] > 0.20f && hsl[mParam.e_l] > 0.30f && hsl[mParam.e_l] < 0.80f)
            color = mParam.e_color_r;
        else if (hsl[mParam.e_h] > 300.0f && hsl[mParam.e_s] > 0.20f && hsl[mParam.e_l] > 0.30f && hsl[mParam.e_l] < 0.80f)
            color = mParam.e_color_r;
        else if (hsl[mParam.e_h] > 90.0f && hsl[mParam.e_h] < 190.0f && hsl[mParam.e_s] > 0.1f && hsl[mParam.e_l] > 0.20f && hsl[mParam.e_l] < 0.80f)
            color = mParam.e_color_g;
        else if (hsl[mParam.e_h] > 200.0f && hsl[mParam.e_h] < 255.0f && hsl[mParam.e_s] > 0.20f && hsl[mParam.e_l] > 0.20f && hsl[mParam.e_l] < 0.80f)
            color = mParam.e_color_b;
        else if (hsl[mParam.e_l] < 0.5f && hsl[mParam.e_s] < 0.50f)
            color = mParam.e_color_k;
        // Log.i(TAG, "recognizeColor, output color = " + String.format("%d", color));
        return color;
    }

    public int decideBehavior(int color) {
        // update RGB_temp
        if (color != mParam.e_color_k  && color != mParam.e_color_other) {
            long update_color_interval = System.currentTimeMillis() - lLastColorTime;
            // clear RGB_temp when the interval of detecting color is longer than 1000
            if (System.currentTimeMillis() - lLastColorTime > mParam.MinLastColorTime && RGB_temp.size() > 0) {
                RGB_temp.clear();
                Log.i(TAG, String.format("decideBehavior: RGB_temp clear, color = %d, last_color_time_interval = %d", color, update_color_interval));
            }
            int size_rgb_temp = RGB_temp.size();
            if (size_rgb_temp > 0) {
                if (color == RGB_temp.get(size_rgb_temp - 1))
                    Log.i(TAG, String.format("decideBehavior: RGB_temp skip, color = %d, last_color_time_interval = %d", color, update_color_interval));
                else {
                    RGB_temp.add(color);
                    Log.i(TAG, String.format("decideBehavior: RGB_temp add, color = %d, last_color_time_interval = %d", color, update_color_interval));
                }
            } else {
                RGB_temp.add(color);
                Log.i(TAG, String.format("decideBehavior: RGB_temp add, color = %d, last_color_time_interval = %d", color, update_color_interval));
            }
            // update lLastColorTime
            lLastColorTime = System.currentTimeMillis();
        }
        // detect behavior
        int behavior = mParam.e_behavior_line_tracking;
        if (RGB_temp.size() >= 3) {
            String color_tmp = "";
            for (int i = 0; i < RGB_temp.size(); i++)
                color_tmp = color_tmp + RGB_temp.get(i);
            if (color_tmp.equals("323")) behavior = mParam.e_behavior_right_turn;
            else if (color_tmp.equals("313")) behavior = mParam.e_behavior_left_turn;
            else if (color_tmp.equals("232")) behavior = mParam.e_behavior_u_turn;
            else if (color_tmp.equals("212")) behavior = mParam.e_behavior_stop;
            else if (color_tmp.equals("121")) behavior = mParam.e_behavior_go_straight;
            else if (color_tmp.equals("131")) behavior = mParam.e_behavior_speed_up;
            else if (color_tmp.equals("213")) behavior = mParam.e_behavior_speed_down;
            else if (color_tmp.equals("312")) behavior = mParam.e_behavior_speed_normal;
            else if (color_tmp.equals("123")) behavior = mParam.e_behavior_stop;
            Log.i(TAG, String.format("decideBehavior: RGB_temp size = %d, color_tmp = %s, behavior = %d", RGB_temp.size(), color_tmp, behavior));
            RGB_temp.clear();
        }
        return behavior;
    }

    public static class ParamLineTracking {
        // enum
        int e_h = 0;
        int e_s = 1;
        int e_l = 2;
        int e_vx = 0;
        int e_vz = 1;
        int e_r = 0;
        int e_g = 1;
        int e_b = 2;
        int e_color_other = 0;
        int e_color_r = 1;
        int e_color_g = 2;
        int e_color_b = 3;
        int e_color_k = 4;
        int e_min = 0;
        int e_max = 1;
        int e_center = 0;
        int e_left = 1;
        int e_right = 2;
        int e_behavior_unchanged = -1;
        int e_behavior_line_tracking = 0;
        int e_behavior_stop = 1;
        int e_behavior_left_turn = 2;
        int e_behavior_right_turn = 3;
        int e_behavior_u_turn = 4;
        int e_behavior_go_straight = 5;
        int e_behavior_speed_up = 6;
        int e_behavior_speed_down = 7;
        int e_behavior_speed_normal = 8;
        int e_recovery_vx_xb = 0;
        int e_recovery_vz_xb = 1;
        int e_recovery_vx_threshold = 2;
        int e_recovery_vz_threshold = 3;
        byte e_cal_cmdid = 0x40;
        //  LastColorTime Minimum
        int MinLastColorTime = 1000;
        // velocity boundary
        float [] vel_vz = {0.0f, 0.85f};
        float [] vel_vx = {0.0f, 0.2f};
        // control parameters: vz
        float vz_threshold = 0.15f;
        float vz_xb = 0.82f;
        float vz_ya = vel_vz[0] / vel_vz[1];
        // control parameters: vz ratio
        float vz_ratio_xa = 0.20f;
        float vz_ratio_xb = 0.25f;
        float vz_ratio_xc = 0.30f;
        float vz_ratio_xd = 0.40f;
        float vz_ratio_ya = 4.0f;
        float vz_ratio_yb = 2.0f;
        float vz_ratio_yc = 1.0f;
        // control parameters: vx
        float vx_threshold = 0.15f;
        float vx_accl_upper = 0.003f;
        float vx_xb = 0.82f;
        float vx_yb = vel_vx[0] / vel_vx[1];
        // control parameters: vx ratio
        float vx_ratio_xa = 0.20f;
        float vx_ratio_xb = 0.25f;
        float vx_ratio_xc = 0.30f;
        float vx_ratio_xd = 0.40f;
        float vx_ratio_ya = 0.05f;
        float vx_ratio_yb = 0.6f;
        float vx_ratio_yc = 1.0f;
        // recovery parameters : vx_recovery
        float vx_recovery = -0.03f;
        long recovery_saftytime = 3000;
        float vx_threshold_recovery = 0.0f;
        float vz_threshold_recovery = 0.0f;
        float vx_xb_recovery = 0.5f;
        float vz_xb_recovery = 0.5f;
        //PD-Control parameter
        float kp = 1.0f;
        float kd = 0.15f;
    }
}
