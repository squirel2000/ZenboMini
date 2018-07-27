package com.asus.robot.motionservice.control;

import android.util.Log;

import com.asus.robot.motionservice.control.constant.e_MCUIndex;
import com.asus.robot.motionservice.control.constant.e_rtn;

import java.util.ArrayList;

/**
 * Created by Leocy_Cheng on 2018/7/9.
 */

public class LineFollower {

    private final String TAG = this.getClass().getSimpleName();

    private int[] mFirmwareInfo;

    public ParamLineTracking mParam = new ParamLineTracking();

    // time variables for color detection
    private long lLastColorTime = System.currentTimeMillis();

    // time variable for line tracking
    public long lLastOnLineTime = System.currentTimeMillis();

    // color variables
    private ArrayList<Integer> RGB_temp = new ArrayList<Integer>();

    // MotionUtil
    MotionUtil mMotionUtil = new MotionUtil();

    // fCtrlVel
    float[] fCtrlVel = {0.0f, 0.0f};
    float fVxRatio = 1.0f;

    // recovery
    boolean bRecovery = false;

    // PD control, error, error_dot, last error
    private float fError = 0;
    private float fErrorDot = 0;
    private float fLastError = 0;
    private long lLastCountTime;
    private int iCount = 0;
    private int iStopCount = 0;

    // RGBSensors
    private RGBSensor mRGBCenter = new LineFollower.RGBSensor();
    private RGBSensor mRGBLeft = new LineFollower.RGBSensor();
    private RGBSensor mRGBRight = new LineFollower.RGBSensor();
    private RGBSensor mRGBRawCenter = new LineFollower.RGBSensor();
    private RGBSensor mRGBRawLeft = new LineFollower.RGBSensor();
    private RGBSensor mRGBRawRight = new LineFollower.RGBSensor();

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

    public static int[] getFirmwareInfo() {
        return StatusParser.getFirmwareInfo();
    }


    public void initLineFlower() {
        mRGBCenter.label = mParam.e_center;
        mRGBLeft.label = mParam.e_left;
        mRGBRight.label = mParam.e_right;
        mRGBRawCenter.label = mParam.e_center;
        mRGBRawLeft.label = mParam.e_left;
        mRGBRawRight.label = mParam.e_right;
        lLastOnLineTime = System.currentTimeMillis();
        lLastColorTime = System.currentTimeMillis();
        lLastCountTime = System.currentTimeMillis();
        fCtrlVel[mParam.e_vx] = 0.0f;
        fCtrlVel[mParam.e_vz] = 0.0f;
        fVxRatio = 1.0f;
        fError = 0;
        fErrorDot = 0;
        fLastError = 0;
        if (RGB_temp.size() > 0) RGB_temp.clear();
        bRecovery = false;
    }

    public int lineFollowingStatus() {
        if ((mRGBCenter.color != mParam.e_color_other) || (mRGBLeft.color != mParam.e_color_other) || (mRGBRight.color != mParam.e_color_other))
            lLastOnLineTime = System.currentTimeMillis();
        long diff_time = System.currentTimeMillis() - lLastOnLineTime;
        if (diff_time > 3000) {
            // print log
            Log.i(TAG, String.format("lineFollower: Time out and stop because can not follow line 3 secs = (%d)", diff_time));
            // return error
            return e_rtn.FailTrackLineTimeOut;
        }
        return 1;
    }

    public int lineFollowingBehavior() {
        if (mRGBCenter.changed == true) {
            return decideBehavior(mRGBCenter.color);
        }
        return mParam.e_behavior_unchanged;
    }

    public float[] lineTrackingVelocity() {
        float[] vel = new float[2];
        if (mRGBLeft.changed == true || mRGBRight.changed == true) {

            float nor_gray_l = mRGBLeft.gray / 255.0f;
            float nor_gray_r = mRGBRight.gray / 255.0f;
            fError = nor_gray_r - nor_gray_l; //P
            fErrorDot = fError - fLastError; //D
            fLastError = fError;
            fError = mParam.Kp * fError + mParam.Kd * fErrorDot; //PD

            // recovery
            if (mRGBCenter.changed == true) {
                if (bRecovery == true) {
                    if (mRGBCenter.color != mParam.e_color_other) {
                        bRecovery = false;
                    }
                } else if ((mRGBCenter.color == mParam.e_color_other) && (mRGBLeft.color == mParam.e_color_other) && (mRGBRight.color == mParam.e_color_other)) {
                    bRecovery = true;
                }
                Log.i(TAG, String.format("lineTrackingVelocity, mRGBCenter.changed, bRecovery,color = %b, %d, %d, %d", bRecovery, mRGBCenter.color, mRGBLeft.color, mRGBRight.color));
            }
            if (bRecovery == true) {
                fCtrlVel[mParam.e_vx] = mParam.vx_recovery;
                fCtrlVel[mParam.e_vz] = 0.0f;
//                Log.i(TAG, String.format("lineTrackingVelocity: bRecovery is true, vx, vz = %.3f, %.3f ", fCtrlVel[mParam.e_vx], fCtrlVel[mParam.e_vz]));
            } else {
                float avg_pr_pl = 0.5f * (nor_gray_r + nor_gray_l);
                float vx = mParam.vel_vx[mParam.e_max] * generateVx(fError, mParam.vx_threshold, mParam.vx_xb, mParam.vx_yb)
                        * generateVxRatio(avg_pr_pl, mParam.vx_ratio_xa, mParam.vx_ratio_xb, mParam.vx_ratio_xc, mParam.vx_ratio_xd, mParam.vx_ratio_ya, mParam.vx_ratio_yb, mParam.vx_ratio_yc)
                        * fVxRatio;
                float vz = mParam.vel_vz[mParam.e_max] * generateVz(fError, mParam.vz_threshold, mParam.vz_xb, mParam.vz_ya)
                        * generateVxRatio(avg_pr_pl, mParam.vz_ratio_xa, mParam.vz_ratio_xb, mParam.vz_ratio_xc, mParam.vz_ratio_xd, mParam.vz_ratio_ya, mParam.vz_ratio_yb, mParam.vz_ratio_yc);
                fCtrlVel[mParam.e_vx] = mMotionUtil.Bound(vx, fCtrlVel[mParam.e_vx] - Float.MAX_VALUE, fCtrlVel[mParam.e_vx] + mParam.vx_accl_upper);
                fCtrlVel[mParam.e_vz] = mMotionUtil.Bound(vz, fCtrlVel[mParam.e_vz] - Float.MAX_VALUE, fCtrlVel[mParam.e_vz] + Float.MAX_VALUE);
                // print log
                Log.i(TAG, String.format("lineTrackingVelocity: vx, vz, nor_gray_r, nor_gray_l, fError, avg_pr_pl, fVxRatio = %.3f, %.3f, %.3f, %.3f, %.3f, %.3f, %.1f", fCtrlVel[mParam.e_vx], fCtrlVel[mParam.e_vz], nor_gray_r, nor_gray_l, fError, avg_pr_pl, fVxRatio));
            }
        }
        vel[mParam.e_vx] = fCtrlVel[mParam.e_vx];
        vel[mParam.e_vz] = fCtrlVel[mParam.e_vz];
        return vel;
    }

    public void computeAllSensors() {
        getUpdatedRGBValue(mRGBCenter);
        getUpdatedRGBValue(mRGBLeft);
        getUpdatedRGBValue(mRGBRight);
        if (mRGBCenter.changed == true) {
            mRGBCenter.gray = getGray(mRGBCenter);
            float[] hsl_c = getHSL(mRGBCenter);
            mRGBCenter.color = recognizeColor(hsl_c);
            Log.i(TAG, String.format("computeAllSensors: Center change, (R, G, B, gray, color, change) = (%.2f, %.2f, %.2f, %.2f, %d)", mRGBCenter.r, mRGBCenter.g, mRGBCenter.b, mRGBCenter.gray/255f, mRGBCenter.color));
        }
        if (mRGBLeft.changed == true) {
            mRGBLeft.gray = getGray(mRGBLeft);
            float[] hsl_l = getHSL(mRGBLeft);
            mRGBLeft.color = recognizeColor(hsl_l);
            Log.i(TAG, String.format("computeAllSensors: Left change,   (R, G, B, gray, color, change) = (%.2f, %.2f, %.2f, %.2f, %d)", mRGBLeft.r, mRGBLeft.g, mRGBLeft.b, mRGBLeft.gray/255f, mRGBLeft.color));
        }
        if (mRGBRight.changed == true) {
            mRGBRight.gray = getGray(mRGBRight);
            float[] hsl_r = getHSL(mRGBRight);
            mRGBRight.color = recognizeColor(hsl_r);
            Log.i(TAG, String.format("computeAllSensors: Right change,  (R, G, B, gray, color, change) = (%.2f, %.2f, %.2f, %.2f, %d)", mRGBRight.r, mRGBRight.g, mRGBRight.b, mRGBRight.gray/255f, mRGBRight.color));
        }
        if(mRGBCenter.color == mParam.e_color_b && mRGBLeft.color == mParam.e_color_b && mRGBRight.color == mParam.e_color_b){
            if ((System.currentTimeMillis() - lLastCountTime) > 5000) Log.i(TAG, String.format("Stress Test: iCount++ = " + ++iCount));
            lLastCountTime = System.currentTimeMillis();
        }
//        getUpdatedRGBRawValue(mRGBRawCenter);
//        getUpdatedRGBRawValue(mRGBRawLeft);
//        getUpdatedRGBRawValue(mRGBRawRight);
//        if (mRGBRawLeft.changed == true || mRGBRight.changed == true) {
//            Log.i(TAG, String.format("mRGBRawLeft onChange(R, G, B, gray, color, change) = (%.2f, %.2f, %.2f)", mRGBRawLeft.r, mRGBRawLeft.g, mRGBRawLeft.b));
//            Log.i(TAG, String.format("mRGBRawRight onChange(R, G, B, gray, color, change) = (%.2f, %.2f, %.2f)", mRGBRawRight.r, mRGBRawRight.g, mRGBRawRight.b));
//        }
    }

    public RGBSensor getUpdatedRGBValue(RGBSensor rgb) {
        mFirmwareInfo = getFirmwareInfo();
//         Log.i(TAG, "getUpdatedRGBValue, " + String.format("input %s = %b, %.5f, %.5f, %.5f", rgb.label, rgb.changed, rgb.r, rgb.g, rgb.b));
        if (rgb.label == mParam.e_center) {
            if ((rgb.r != mFirmwareInfo[e_MCUIndex.Color_Center_Red]) || (rgb.g != mFirmwareInfo[e_MCUIndex.Color_Center_Green]) || (rgb.b != mFirmwareInfo[e_MCUIndex.Color_Center_Blue])) {
                rgb.changed = true;
                rgb.r = mFirmwareInfo[e_MCUIndex.Color_Center_Red];
                rgb.g = mFirmwareInfo[e_MCUIndex.Color_Center_Green];
                rgb.b = mFirmwareInfo[e_MCUIndex.Color_Center_Blue];
            } else rgb.changed = false;
        } else if (rgb.label == mParam.e_left) {
            if ((rgb.r != mFirmwareInfo[e_MCUIndex.Color_Left_Red]) || (rgb.g != mFirmwareInfo[e_MCUIndex.Color_Left_Green]) || (rgb.b != mFirmwareInfo[e_MCUIndex.Color_Left_Blue])) {
                rgb.changed = true;
                rgb.r = mFirmwareInfo[e_MCUIndex.Color_Left_Red];
                rgb.g = mFirmwareInfo[e_MCUIndex.Color_Left_Green];
                rgb.b = mFirmwareInfo[e_MCUIndex.Color_Left_Blue];
            } else rgb.changed = false;
        } else if (rgb.label == mParam.e_right) {
            if ((rgb.r != mFirmwareInfo[e_MCUIndex.Color_Right_Red]) || (rgb.g != mFirmwareInfo[e_MCUIndex.Color_Right_Green]) || (rgb.b != mFirmwareInfo[e_MCUIndex.Color_Right_Blue])) {
                rgb.changed = true;
                rgb.r = mFirmwareInfo[e_MCUIndex.Color_Right_Red];
                rgb.g = mFirmwareInfo[e_MCUIndex.Color_Right_Green];
                rgb.b = mFirmwareInfo[e_MCUIndex.Color_Right_Blue];
            } else rgb.changed = false;
        } else Log.i(TAG, String.format("rgb_name = %d", rgb.label) + " Please Define it");
//        Log.i(TAG,String.format("getUpdatedRGBValue, output %d = %b, %.5f, %.5f, %.5f", rgb.label, rgb.changed, rgb.r, rgb.g, rgb.b));
        return rgb;
    }

    public RGBSensor getUpdatedRGBRawValue(RGBSensor rgb) {
        mFirmwareInfo = getFirmwareInfo();
//         Log.i(TAG, "getUpdatedRGBRAWValue, " + String.format("input %s = %b, %.5f, %.5f, %.5f", rgb.label, rgb.changed, rgb.r, rgb.g, rgb.b));
        if (rgb.label == mParam.e_center) {
            if ((rgb.r != mFirmwareInfo[e_MCUIndex.Color_Center_Raw_Red]) || (rgb.g != mFirmwareInfo[e_MCUIndex.Color_Center_Raw_Green]) || (rgb.b != mFirmwareInfo[e_MCUIndex.Color_Center_Raw_Blue])) {
                rgb.changed = true;
                rgb.r = mFirmwareInfo[e_MCUIndex.Color_Center_Raw_Red];
                rgb.g = mFirmwareInfo[e_MCUIndex.Color_Center_Raw_Green];
                rgb.b = mFirmwareInfo[e_MCUIndex.Color_Center_Raw_Blue];
            } else rgb.changed = false;
        } else if (rgb.label == mParam.e_left) {
            if ((rgb.r != mFirmwareInfo[e_MCUIndex.Color_Left_Raw_Red]) || (rgb.g != mFirmwareInfo[e_MCUIndex.Color_Left_Raw_Green]) || (rgb.b != mFirmwareInfo[e_MCUIndex.Color_Left_Raw_Blue])) {
                rgb.changed = true;
                rgb.r = mFirmwareInfo[e_MCUIndex.Color_Left_Raw_Red];
                rgb.g = mFirmwareInfo[e_MCUIndex.Color_Left_Raw_Green];
                rgb.b = mFirmwareInfo[e_MCUIndex.Color_Left_Raw_Blue];
            } else rgb.changed = false;
        } else if (rgb.label == mParam.e_right) {
            if ((rgb.r != mFirmwareInfo[e_MCUIndex.Color_Right_Raw_Red]) || (rgb.g != mFirmwareInfo[e_MCUIndex.Color_Right_Raw_Green]) || (rgb.b != mFirmwareInfo[e_MCUIndex.Color_Right_Raw_Blue])) {
                rgb.changed = true;
                rgb.r = mFirmwareInfo[e_MCUIndex.Color_Right_Raw_Red];
                rgb.g = mFirmwareInfo[e_MCUIndex.Color_Right_Raw_Green];
                rgb.b = mFirmwareInfo[e_MCUIndex.Color_Right_Raw_Blue];
            } else rgb.changed = false;
        } else Log.i(TAG, String.format("rgb_name = %d", rgb.label) + " Please Define it");
//        Log.i(TAG,String.format("getUpdatedRGBRAWValue, output %d = %b, %.5f, %.5f, %.5f", rgb.label, rgb.changed, rgb.r, rgb.g, rgb.b));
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

    public void changeSpeed(int input) {
        if (input == mParam.e_behavior_speed_down) fVxRatio = 0.5f;
        else if (input == mParam.e_behavior_speed_up) fVxRatio = 1.5f;
        else if (input == mParam.e_behavior_speed_normal) fVxRatio = 1.0f;
    }

    public float[] getRGB(float[] rgb_raw) {
//        Log.i(TAG, "getRGB, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb_raw[mParam.e_r], rgb_raw[mParam.e_g], rgb_raw[mParam.e_b]));
        float[] rgb = rgb_raw;
        float max_rgb = Math.max(Math.max(rgb_raw[mParam.e_r], rgb_raw[mParam.e_g]), rgb_raw[mParam.e_b]);
        if (max_rgb > 255.0f) {
            for (int i = 0; i < 3; i++)
                rgb[i] = 255.0f * rgb[i] / max_rgb;
        }
//        Log.i(TAG, "getRGB, output rgb = " + Arrays.toString(rgb));
        return rgb;
    }

    public float[] getHSL(RGBSensor rgb) {
//        Log.i(TAG, "getHSL, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb.r, rgb.g, rgb.b));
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
//        Log.i(TAG, "getHSL, output hsl = " + Arrays.toString(hsl));
        return hsl;
    }

    public float getGray(RGBSensor rgb) {
//        Log.i(TAG, "getGray, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb.r, rgb.g, rgb.b));
        float gray = (rgb.r + rgb.g + rgb.b) / 3.0f;
//        Log.i(TAG, "getGray, output gray = " + String.format("%.3f", gray));
        return gray;
    }

    public int recognizeColor(float[] hsl) {
        // r, g, b, k, other = 1, 2, 3, 4, 0
//        Log.i(TAG, "recognizeColor, input hsl = " + String.format("%.3f, %.3f, %.3f", hsl[mParam.e_h], hsl[mParam.e_s], hsl[mParam.e_l]));
        int color = mParam.e_color_other;
        if (hsl[mParam.e_h] > 0.0f && hsl[mParam.e_h] < 20.0f && hsl[mParam.e_s] > 0.20f && hsl[mParam.e_l] > 0.30f && hsl[mParam.e_l] < 0.80f)
            color = mParam.e_color_r;
        else if (hsl[mParam.e_h] > 300.0f && hsl[mParam.e_s] > 0.20f && hsl[mParam.e_l] > 0.30f && hsl[mParam.e_l] < 0.80f)
            color = mParam.e_color_r;
        else if (hsl[mParam.e_h] > 90.0f && hsl[mParam.e_h] < 190.0f && hsl[mParam.e_s] > 0.08f && hsl[mParam.e_l] > 0.20f && hsl[mParam.e_l] < 0.80f)
            color = mParam.e_color_g;
        else if (hsl[mParam.e_h] > 200.0f && hsl[mParam.e_h] < 255.0f && hsl[mParam.e_s] > 0.30f && hsl[mParam.e_l] > 0.20f && hsl[mParam.e_l] < 0.80f)
            color = mParam.e_color_b;
        else if (hsl[mParam.e_l] < 0.5f && hsl[mParam.e_s] < 0.50f)
            color = mParam.e_color_k;
//        Log.i(TAG, "recognizeColor, output color = " + String.format("%d", color));
        return color;
    }

    public int decideBehavior(int color) {
        // update RGB_temp
        if (color != mParam.e_color_k  && color != mParam.e_color_other) {
            long update_color_interval = System.currentTimeMillis() - lLastColorTime;
            // clear RGB_temp when the interval of detecting color is longer than 300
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
            Log.i(TAG, String.format("decideBehavior: RGB_temp = %d, color_tmp = %s", RGB_temp.size(), color_tmp));
            if (color_tmp.equals("323"))
                behavior = mParam.e_behavior_right_turn;
            else if (color_tmp.equals("232"))
                behavior = mParam.e_behavior_u_turn;
            else if (color_tmp.equals("212"))
                behavior = mParam.e_behavior_stop;
            else if (color_tmp.equals("123")){
                behavior = mParam.e_behavior_stop;
                Log.i(TAG, String.format("Stress Test: iStopCount++ = " + ++iStopCount));
            }
            else if (color_tmp.equals("313"))
                behavior = mParam.e_behavior_left_turn;
            else if (color_tmp.equals("131"))
                behavior = mParam.e_behavior_speed_up;
            else if (color_tmp.equals("213"))
                behavior = mParam.e_behavior_speed_down;
            else if (color_tmp.equals("312"))
                behavior = mParam.e_behavior_speed_normal;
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
        int e_behavior_speed_up = 5;
        int e_behavior_speed_down = 6;
        int e_behavior_speed_normal = 7;
        //  LastColorTime Minimum
        int MinLastColorTime = 1000;
        // black & white setting
        float black = 0.2f;
        float white = 0.9f;
        float gray = (black + white) / 2.0f;
        // velocity boundary
        float [] vel_vz = {0.0f, 0.4f};//0.5
        float [] vel_vx = {0.0f, 0.2f};
        // control parameters: vz
        float vz_threshold = 0.0f;//0.6
        float vz_xb = 0.6f;//rotation parameter //0.8
        float vz_ya = vel_vz[0] / vel_vz[1];
        // control parameters: vz ratio
        float vz_ratio_xa = 0.20f;
        float vz_ratio_xb = 0.25f;
        float vz_ratio_xc = 0.30f;
        float vz_ratio_xd = 0.70f;
        float vz_ratio_ya = 4.0f;
        float vz_ratio_yb = 3.0f;
        float vz_ratio_yc = 1.0f;
        // control parameters: vx
        float vx_threshold = 0.0f;//0.5
        float vx_accl_upper = 0.003f;
        float vx_xb = 0.7f;//0.7
        float vx_yb = vel_vx[0] / vel_vx[1];
        // control parameters: vx ratio
        float vx_ratio_xa = 0.20f;
        float vx_ratio_xb = 0.25f;
        float vx_ratio_xc = 0.30f;
        float vx_ratio_xd = 0.70f;
        float vx_ratio_ya = 0.05f;
        float vx_ratio_yb = 0.8f;
        float vx_ratio_yc = 1.0f;
        // recovery parameters : vx_recovery
        float vx_recovery = -0.03f;
        //PD-Control parameter
        float Kp = 1.0f;
        float Kd = 1.7f;
    }
}
