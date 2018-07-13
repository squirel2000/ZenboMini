package com.asus.controlapi;

import android.util.Log;

import com.asus.controlapi.constant.e_MCUIndex;
import com.asus.controlapi.constant.e_Sensor;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * Created by Leocy_Cheng on 2018/7/9.
 */

public class LineFollower {

    private final String TAG = this.getClass().getSimpleName();

    private int[] mFirmwareInfo;
    private ParamLineTracking sParamLineTracking = new ParamLineTracking();
    private long last_color_time =  System.currentTimeMillis(), last_color_time_interval= 0;
    private int last_color = 0;
    private ArrayList<Integer> RGB_temp = new ArrayList<Integer>();
    private String color_tmp = "";

    public static final String LineFollowing = "LineFollowing", Right_Turn = "Right_Turn", Left_Turn = "Left_Turn", Stop = "Stop", UTurn = "UTurn", Center = "Center", Left = "Left", Right = "Right";
    public String behavior = "LineFollowing";
    public long last_on_line_time = System.currentTimeMillis();

    public static class RGBSensor {
        String name = "Null";// Center, Left, Right
        boolean changed = false;
        float r = 0.0f;
        float g = 0.0f;
        float b = 0.0f;
    }

    public static int[]  getFirmwareInfo() {
        return StatusParser.getFirmwareInfo();
    }

    public RGBSensor getUpdatedRGBValue(RGBSensor rgb) {
        mFirmwareInfo = getFirmwareInfo();
//        this.SensorData = mSensorData;
        Log.i(TAG, "getUpdatedRGBValue, " + String.format("input %s = %b, %.3f, %.3f, %.3f", rgb.name, rgb.changed, rgb.r, rgb.g, rgb.b));
        switch (rgb.name){
            case Center :
                if (rgb.r != mFirmwareInfo[e_MCUIndex.Color_Center_Red] || rgb.g != mFirmwareInfo[e_MCUIndex.Color_Center_Green] || rgb.b != mFirmwareInfo[e_MCUIndex.Color_Center_Blue]) {
                    rgb.changed = true;
                    rgb.r = mFirmwareInfo[e_MCUIndex.Color_Center_Red];
                    rgb.g = mFirmwareInfo[e_MCUIndex.Color_Center_Green];
                    rgb.b = mFirmwareInfo[e_MCUIndex.Color_Center_Blue];
                } else rgb.changed = false;
                break;
            case Left :
                if (rgb.r != mFirmwareInfo[e_MCUIndex.Color_Left_Red] || rgb.g != mFirmwareInfo[e_MCUIndex.Color_Left_Green] || rgb.b != mFirmwareInfo[e_MCUIndex.Color_Left_Blue]) {
                    rgb.changed = true;
                    rgb.r = mFirmwareInfo[e_MCUIndex.Color_Left_Red];
                    rgb.g = mFirmwareInfo[e_MCUIndex.Color_Left_Green];
                    rgb.b = mFirmwareInfo[e_MCUIndex.Color_Left_Blue];
                } else rgb.changed = false;
                break;
            case Right :
                if (rgb.r != mFirmwareInfo[e_MCUIndex.Color_Right_Red] || rgb.g != mFirmwareInfo[e_MCUIndex.Color_Right_Green] || rgb.b != mFirmwareInfo[e_MCUIndex.Color_Right_Blue]) {
                    rgb.changed = true;
                    rgb.r = mFirmwareInfo[e_MCUIndex.Color_Right_Red];
                    rgb.g = mFirmwareInfo[e_MCUIndex.Color_Right_Green];
                    rgb.b = mFirmwareInfo[e_MCUIndex.Color_Right_Blue];
                } else rgb.changed = false;
                break;
            default:
                Log.i(TAG, String.format("rgb_name = %s", rgb.name ) + " Please Define it");
                break;
        }
        Log.i(TAG, "getUpdatedRGBValue, " + String.format("output %s = %b, %.3f, %.3f, %.3f", rgb.name, rgb.changed, rgb.r, rgb.g, rgb.b));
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
        Log.i(TAG, "getRGB, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb_raw[sParamLineTracking.e_r], rgb_raw[sParamLineTracking.e_g], rgb_raw[sParamLineTracking.e_b]));
        float [] rgb = rgb_raw;
        float max_rgb = Math.max(Math.max(rgb_raw[sParamLineTracking.e_r], rgb_raw[sParamLineTracking.e_g]), rgb_raw[sParamLineTracking.e_b]);
        if (max_rgb > 255.0f) {
            for (int i = 0; i < 3; i++)
                rgb[i] = 255.0f * rgb[i] / max_rgb;
        }
        Log.i(TAG, "getRGB, output rgb = " + Arrays.toString(rgb));
        return rgb;
    }

    public float[] getHSL(float [] rgb) {
        Log.i(TAG, "getHSL, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb[sParamLineTracking.e_r], rgb[sParamLineTracking.e_g], rgb[sParamLineTracking.e_b]));
        float[] hsl = {0.0f, 0.0f, 0.0f};
        rgb[sParamLineTracking.e_r] = rgb[sParamLineTracking.e_r] / 255.0f;
        rgb[sParamLineTracking.e_g] = rgb[sParamLineTracking.e_g] / 255.0f;
        rgb[sParamLineTracking.e_b] = rgb[sParamLineTracking.e_b] / 255.0f;
        float max_rgb = Math.max(Math.max(rgb[sParamLineTracking.e_r], rgb[sParamLineTracking.e_g]), rgb[sParamLineTracking.e_b]);
        float min_rgb = Math.min(Math.min(rgb[sParamLineTracking.e_r], rgb[sParamLineTracking.e_g]), rgb[sParamLineTracking.e_b]);
        // get h
        if (max_rgb == min_rgb)
            hsl[sParamLineTracking.e_h] = 0.0f;
        else if ((max_rgb == rgb[sParamLineTracking.e_r]) && (rgb[sParamLineTracking.e_g] >= rgb[sParamLineTracking.e_b]))
            hsl[sParamLineTracking.e_h] = 60.0f * (rgb[sParamLineTracking.e_g] - rgb[sParamLineTracking.e_b]) / (max_rgb - min_rgb);
        else if ((max_rgb == rgb[sParamLineTracking.e_r]) && (rgb[sParamLineTracking.e_g] < rgb[sParamLineTracking.e_b]))
            hsl[sParamLineTracking.e_h] = 60.0f * (rgb[sParamLineTracking.e_g] - rgb[sParamLineTracking.e_b]) / (max_rgb - min_rgb) + 360.0f;
        else if (max_rgb == rgb[sParamLineTracking.e_g])
            hsl[sParamLineTracking.e_h] = 60.0f * (rgb[sParamLineTracking.e_b] - rgb[sParamLineTracking.e_r]) / (max_rgb - min_rgb) + 120.0f;
        else if (max_rgb == rgb[sParamLineTracking.e_b])
            hsl[sParamLineTracking.e_h] = 60.0f * (rgb[sParamLineTracking.e_r] - rgb[sParamLineTracking.e_g]) / (max_rgb - min_rgb) + 240.0f;
        // get l
        hsl[sParamLineTracking.e_l] = 0.5f * (max_rgb + min_rgb);
        // get s
        if ((hsl[sParamLineTracking.e_l] == 0.0f) || (max_rgb == min_rgb))
            hsl[sParamLineTracking.e_s] = 0.0f;
        else if ((hsl[sParamLineTracking.e_l] > 0.0f) && (hsl[sParamLineTracking.e_l] <= 0.5f))
            hsl[sParamLineTracking.e_s] = (max_rgb - min_rgb) / (max_rgb + min_rgb);
        else if (hsl[sParamLineTracking.e_l] > 0.5f)
            hsl[sParamLineTracking.e_s] = (max_rgb - min_rgb) / (2.0f - max_rgb - min_rgb);
        Log.i(TAG, "getHSL, output hsl = " + Arrays.toString(hsl));
        return hsl;
    }

    public float getGray(RGBSensor rgb){
        Log.i(TAG, "getGray, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb.r, rgb.g, rgb.b));
        float gray = 0;
        gray = rgb.r+ rgb.g + rgb.b;
        gray = gray / (3*255);
        Log.i(TAG, "getGray, output gray = " + String.format("%.3f", gray));
        return gray;
    }

    public int recognizeColor(float [] hsl) {
        // r, g, b, k, other = 1, 2, 3, 4, 0
        Log.i(TAG, "recognizeColor, input hsl = " + String.format("%.3f, %.3f, %.3f", hsl[sParamLineTracking.e_h], hsl[sParamLineTracking.e_s], hsl[sParamLineTracking.e_l]));
        int color = sParamLineTracking.e_color_other;
        if (hsl[sParamLineTracking.e_h] > 0.0f && hsl[sParamLineTracking.e_h] < 20.0f && hsl[sParamLineTracking.e_s] > 0.20f && hsl[sParamLineTracking.e_l] > 0.30f && hsl[sParamLineTracking.e_l] < 0.80f)
            color = sParamLineTracking.e_color_r;
        else if (hsl[sParamLineTracking.e_h] > 300.0f && hsl[sParamLineTracking.e_s] > 0.20f && hsl[sParamLineTracking.e_l] > 0.30f && hsl[sParamLineTracking.e_l] < 0.80f)
            color = sParamLineTracking.e_color_r;
        else if (hsl[sParamLineTracking.e_h] > 90.0f && hsl[sParamLineTracking.e_h] < 170.0f && hsl[sParamLineTracking.e_s] > 0.10f && hsl[sParamLineTracking.e_l] > 0.15f && hsl[sParamLineTracking.e_l] < 0.80f)
            color = sParamLineTracking.e_color_g;
        else if (hsl[sParamLineTracking.e_h] > 180.0f && hsl[sParamLineTracking.e_h] < 255.0f && hsl[sParamLineTracking.e_s] > 0.10f && hsl[sParamLineTracking.e_l] > 0.15f && hsl[sParamLineTracking.e_l] < 0.80f)
            color = sParamLineTracking.e_color_b;
        else if (hsl[sParamLineTracking.e_l] < 0.5f)
            color = sParamLineTracking.e_color_k;
        Log.i(TAG, "recognizeColor, output color = " + String.format("%d", color));
        return color;
    }

    public void decideBehavior(int color){
        if ((color!= 0) && (RGB_temp.size() < 3)) {
            last_on_line_time = System.currentTimeMillis();
            if(((System.currentTimeMillis() - last_color_time) > 300) && (RGB_temp.size()>0)){
                RGB_temp.clear();
                last_color = 0;
                Log.i(TAG+" decideBehavior" , String.format("RGB_temp clear, color = %d, last_color_time_interval = " + (System.currentTimeMillis() - last_color_time), color));
            }
            if(color == 4){
                Log.i(TAG+" decideBehavior", String.format("Following Black Line"));
            }else{
                last_color_time_interval = System.currentTimeMillis() - last_color_time;
                last_color_time = System.currentTimeMillis();
                if (color == last_color) {
                    Log.i(TAG+" decideBehavior", String.format("RGB_temp skip, color = %d, last_color_time_interval =" + last_color_time_interval, color));
                } else {
                    RGB_temp.add(color);
                    last_color = color;
                    Log.i(TAG+" decideBehavior", String.format("RGB_temp add, color = %d, last_color_time_interval =" + last_color_time_interval, color));
                }
            }
        }

        if (RGB_temp.size() == 3) {
            for (int i = 0; i < RGB_temp.size(); i++)
                color_tmp = color_tmp + RGB_temp.get(i);
            Log.i(TAG+" decideBehavior", String.format("RGB_temp == 3, New behavior, color_tmp = %s ", color_tmp));
            switch (color_tmp){
                case "323": behavior = Right_Turn; break;
                case "232": behavior = UTurn; break;
                case "212": behavior = Stop; break;
                case "313": behavior = Left_Turn; break;
            }
            RGB_temp.clear();
            last_color = 0;
            color_tmp = "";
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
        int e_br = 0;
        int e_bl = 1;
        int e_gr = 2;
        int e_gl = 3;
        int e_g0 = 4;
        int e_b0 = 5;
        int e_min = 0;
        int e_max = 1;
        // white
        float w_std = 0.05f;

        // velocity boundary
        float [] vel_vz = {0.1f, 0.3f};
        float [] vel_vx = {0.0f, 0.1f};
        // control parameters
        float vz_xb = 1f;//rotation parameter
        float vz_ya = vel_vz[0] / vel_vz[1];
        float vx_xb = 0.3f;
        //rotation parameter
        float vx_yb = vel_vx[0] / vel_vx[1];
        // boundary
        // BR = 3.70f, BL = 4.00f, GR = 6.00f, GL = 6.50f, G0 = 1.00f, B0 = 0.00f;  tape K1
        // BR = 0.70f, BL = 0.72f, GR = 6.00f, GL = 6.50f, G0 = 1.00f, B0 = 0.00f;  tape K2
        // BR = 0.90f, BL = 0.90f, GR = 10.00f, GL = 10.70f, G0 = 1.00f, B0 = 0.00f; paper
        float [] param_boundary = {0.70f, 0.72f, 6.00f, 6.50f, 1.00f, 0.00f};
    }

}
