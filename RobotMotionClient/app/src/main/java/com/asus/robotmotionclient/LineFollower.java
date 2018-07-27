package com.asus.robotmotionclient;

import android.util.Log;

import com.asus.robotmotionclient.constant.e_MCUIndex;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Created by Leocy_Cheng on 2018/7/9.
 */

public class LineFollower {

    private final String TAG = this.getClass().getSimpleName();

    private int[] mFirmwareInfo;

    public ParamLineTracking mParam = new ParamLineTracking();

    // time variables for color detection
    private long lLastColorTime = System.currentTimeMillis(), lLastColorTimeInterval = 0;

    // time variable for line tracking
    public long lLastOnLineTime = System.currentTimeMillis();

    // color variables
    private int iLastColor = 0;
    private ArrayList<Integer> RGB_temp = new ArrayList<Integer>();


    // fCtrlVel
    float [] fCtrlVel = {0.0f, 0.0f};

    public static class RGBSensor {
        // Center, Left, Right
        int label = 0;
        boolean changed = false;
        float r = 0.0f;
        float g = 0.0f;
        float b = 0.0f;
    }

    private RGBSensor mRGBCenter = new LineFollower.RGBSensor();
    private RGBSensor mRGBLeft = new LineFollower.RGBSensor();
    private RGBSensor mRGBRight = new LineFollower.RGBSensor();
    private RGBSensor mRGBRawCenter = new LineFollower.RGBSensor();
    private RGBSensor mRGBRawLeft = new LineFollower.RGBSensor();
    private RGBSensor mRGBRawRight = new LineFollower.RGBSensor();


    public static int[]  getFirmwareInfo() {
        return StatusParser.getFirmwareInfo();
    }


    public void initLineFlower() {
        mRGBCenter.label = mParam.e_center;
        mRGBLeft.label   = mParam.e_left;
        mRGBRight.label  = mParam.e_right;
        fCtrlVel[mParam.e_vx] = 0.0f;
        fCtrlVel[mParam.e_vz] = 0.0f;
        lLastOnLineTime = System.currentTimeMillis();
    }

    public int lineFollowingStatus() {
        long diff_time = System.currentTimeMillis() - lLastOnLineTime;
        if (diff_time > 3000){
            // print log
            Log.i(TAG, String.format("lineFollower: Time out and stop because can not follow line 3 secs = (%d)", diff_time));
            // return error
            return mParam.e_error_not_on_black_line;
        }
        return 1;
    }

    public int lineFollowingColor() {
        getUpdatedRGBValue(mRGBCenter);
        float[] rgb_raw = {mRGBCenter.r, mRGBCenter.g, mRGBCenter.b};
        float[] rgb = getRGB(rgb_raw);
        float[] hsl = getHSL(rgb);
        int color = recognizeColor(hsl);
        return color;
    }

    public float[] lineFollowingHSL() {
        getUpdatedRGBValue(mRGBCenter);
        float[] rgb_raw = {mRGBCenter.r, mRGBCenter.g, mRGBCenter.b};
        float[] rgb = getRGB(rgb_raw);
        float[] hsl = getHSL(rgb);
        return hsl;
    }

    public float [] lineTrackingVelocity() {
        float [] vel = new float[2];
        getUpdatedRGBValue(mRGBLeft);
        getUpdatedRGBValue(mRGBRight);
        if (mRGBLeft.changed == true || mRGBRight.changed == true) {
            float nor_gray_l = getGray(mRGBLeft) / 255.0f;
            float nor_gray_r = getGray(mRGBRight) / 255.0f;
            float error_pr_pl = nor_gray_r - nor_gray_l;
            float min_pr_pl = Math.min(nor_gray_r, nor_gray_l);
            float avg_pr_pl = 0.5f * (nor_gray_r + nor_gray_l);
            // print log
//            Log.i(TAG, String.format("lineFollower: gray_r, gray_l = %.3f, %.3f", nor_gray_r, nor_gray_l));
            float vx = mParam.vel_vx[mParam.e_max] * generateVx(error_pr_pl, mParam.vx_threshold, mParam.vx_xb, mParam.vx_yb);
            float vz = mParam.vel_vz[mParam.e_max] * generateVz(error_pr_pl, mParam.vz_threshold, mParam.vz_xb, mParam.vz_ya);
            fCtrlVel[mParam.e_vx] = Bound(vx, fCtrlVel[mParam.e_vx] - mParam.vx_accl_lower, fCtrlVel[mParam.e_vx] + mParam.vx_accl_upper);
            fCtrlVel[mParam.e_vz] = Bound(vz, fCtrlVel[mParam.e_vz] - mParam.vz_accl_lower, fCtrlVel[mParam.e_vz] + mParam.vz_accl_upper);
        }
        vel[mParam.e_vx] = fCtrlVel[mParam.e_vx];
        vel[mParam.e_vz] = fCtrlVel[mParam.e_vz];
        return vel;
    }

    private static float Bound(float x, float Lower, float Upper) {
        if (x > Upper) {
            return (Upper);
        } else if (x < Lower) {
            return Lower;
        } else {
            return x;
        }
    }

    public RGBSensor getUpdatedRGBValue(RGBSensor rgb) {
        mFirmwareInfo = this.getFirmwareInfo();
        // Log.i(TAG, "getUpdatedRGBValue, " + String.format("input %s = %b, %.3f, %.3f, %.3f", rgb.label, rgb.changed, rgb.r, rgb.g, rgb.b));
        if (rgb.label == mParam.e_center) {
            if (rgb.r != mFirmwareInfo[e_MCUIndex.Color_Center_Red] || rgb.g != mFirmwareInfo[e_MCUIndex.Color_Center_Green] || rgb.b != mFirmwareInfo[e_MCUIndex.Color_Center_Blue]) {
                rgb.changed = true;
                rgb.r = mFirmwareInfo[e_MCUIndex.Color_Center_Red];
                rgb.g = mFirmwareInfo[e_MCUIndex.Color_Center_Green];
                rgb.b = mFirmwareInfo[e_MCUIndex.Color_Center_Blue];
            } else rgb.changed = false;
        } else if (rgb.label == mParam.e_left) {
            if (rgb.r != mFirmwareInfo[e_MCUIndex.Color_Left_Red] || rgb.g != mFirmwareInfo[e_MCUIndex.Color_Left_Green] || rgb.b != mFirmwareInfo[e_MCUIndex.Color_Left_Blue]) {
                rgb.changed = true;
                rgb.r = mFirmwareInfo[e_MCUIndex.Color_Left_Red];
                rgb.g = mFirmwareInfo[e_MCUIndex.Color_Left_Green];
                rgb.b = mFirmwareInfo[e_MCUIndex.Color_Left_Blue];
            } else rgb.changed = false;
        } else if (rgb.label == mParam.e_right) {
            if (rgb.r != mFirmwareInfo[e_MCUIndex.Color_Right_Red] || rgb.g != mFirmwareInfo[e_MCUIndex.Color_Right_Green] || rgb.b != mFirmwareInfo[e_MCUIndex.Color_Right_Blue]) {
                rgb.changed = true;
                rgb.r = mFirmwareInfo[e_MCUIndex.Color_Right_Red];
                rgb.g = mFirmwareInfo[e_MCUIndex.Color_Right_Green];
                rgb.b = mFirmwareInfo[e_MCUIndex.Color_Right_Blue];
            } else rgb.changed = false;
        } else Log.i(TAG, String.format("rgb_name = %d", rgb.label ) + " Please Define it");
        // Log.i(TAG, "getUpdatedRGBValue, " + String.format("output %d = %b, %.3f, %.3f, %.3f", rgb.label, rgb.changed, rgb.r, rgb.g, rgb.b));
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

    public float[] getRGB(float [] rgb_raw) {
//        Log.i(TAG, "getRGB, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb_raw[mParam.e_r], rgb_raw[mParam.e_g], rgb_raw[mParam.e_b]));
        float [] rgb = rgb_raw;
        float max_rgb = Math.max(Math.max(rgb_raw[mParam.e_r], rgb_raw[mParam.e_g]), rgb_raw[mParam.e_b]);
        if (max_rgb > 255.0f) {
            for (int i = 0; i < 3; i++)
                rgb[i] = 255.0f * rgb[i] / max_rgb;
        }
//        Log.i(TAG, "getRGB, output rgb = " + Arrays.toString(rgb));
        return rgb;
    }

    public float[] getHSL(float [] rgb) {
//        Log.i(TAG, "getHSL, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb[mParam.e_r], rgb[mParam.e_g], rgb[mParam.e_b]));
        float[] hsl = {0.0f, 0.0f, 0.0f};
        rgb[mParam.e_r] = rgb[mParam.e_r] / 255.0f;
        rgb[mParam.e_g] = rgb[mParam.e_g] / 255.0f;
        rgb[mParam.e_b] = rgb[mParam.e_b] / 255.0f;
        float max_rgb = Math.max(Math.max(rgb[mParam.e_r], rgb[mParam.e_g]), rgb[mParam.e_b]);
        float min_rgb = Math.min(Math.min(rgb[mParam.e_r], rgb[mParam.e_g]), rgb[mParam.e_b]);
        // get h
        if (max_rgb == min_rgb)
            hsl[mParam.e_h] = 0.0f;
        else if ((max_rgb == rgb[mParam.e_r]) && (rgb[mParam.e_g] >= rgb[mParam.e_b]))
            hsl[mParam.e_h] = 60.0f * (rgb[mParam.e_g] - rgb[mParam.e_b]) / (max_rgb - min_rgb);
        else if ((max_rgb == rgb[mParam.e_r]) && (rgb[mParam.e_g] < rgb[mParam.e_b]))
            hsl[mParam.e_h] = 60.0f * (rgb[mParam.e_g] - rgb[mParam.e_b]) / (max_rgb - min_rgb) + 360.0f;
        else if (max_rgb == rgb[mParam.e_g])
            hsl[mParam.e_h] = 60.0f * (rgb[mParam.e_b] - rgb[mParam.e_r]) / (max_rgb - min_rgb) + 120.0f;
        else if (max_rgb == rgb[mParam.e_b])
            hsl[mParam.e_h] = 60.0f * (rgb[mParam.e_r] - rgb[mParam.e_g]) / (max_rgb - min_rgb) + 240.0f;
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

    public float getGray(RGBSensor rgb){
//        Log.i(TAG, "getGray, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb.r, rgb.g, rgb.b));
        float gray = (rgb.r+ rgb.g + rgb.b) / 3.0f;
//        Log.i(TAG, "getGray, output gray = " + String.format("%.3f", gray));
        return gray;
    }

    public int recognizeColor(float [] hsl) {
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
        else if (hsl[mParam.e_l] < 0.5f || hsl[mParam.e_s] < 0.50f) {
            color = mParam.e_color_other;
        }
//        Log.i(TAG, "recognizeColor, output color = " + String.format("%d", color));
        return color;
    }
    public String decideBehavior(int color) {
        // update RGB_temp
        if (color != mParam.e_color_k  && color != mParam.e_color_other) {
            long update_color_interval = System.currentTimeMillis() - lLastColorTime;
            // clear RGB_temp when the interval of detecting color is longer than 300
            if (System.currentTimeMillis() - lLastColorTime > 300 && RGB_temp.size() > 0) {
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
            for (int i = 0; i < RGB_temp.size(); i++) {
                if (RGB_temp.get(i) == 1) color_tmp = color_tmp + "R";
                if (RGB_temp.get(i) == 2) color_tmp = color_tmp + "G";
                if (RGB_temp.get(i) == 3) color_tmp = color_tmp + "B";
            }
            RGB_temp.clear();
            Log.i(TAG, String.format(" color_tmp = %s",  color_tmp));
            return color_tmp;
        }else{
            return null;
        }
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
        int e_error_not_on_black_line = -1;
        int e_behavior_unchanged = -1;
        int e_behavior_line_tracking = 0;
        int e_behavior_stop = 1;
        int e_behavior_left_turn = 2;
        int e_behavior_right_turn = 3;
        int e_behavior_u_turn = 4;
        // velocity boundary
        float [] vel_vz = {0.125f, 1.25f};
        float [] vel_vx = {0.0f, 0.13f};
        // control parameters: vz
        float vz_threshold = 0.05f;
        float vz_xb = 0.5f;
        float vz_accl_lower = 0.5f;
        float vz_accl_upper = 0.5f;
        float vz_ya = vel_vz[0] / vel_vz[1];
        // control parameters: vx
        float vx_threshold = 0.0f;
        float vx_xb = 0.4f;//rotation parameter
        float vx_accl_lower = 0.5f;
        float vx_accl_upper = 0.0025f;
        float vx_yb = vel_vx[0] / vel_vx[1];
    }

}
