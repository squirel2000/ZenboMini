package com.asus.controlapi;

import android.util.Log;

import com.asus.controlapi.constant.e_Sensor;

/**
 * Created by Leocy_Cheng on 2018/7/9.
 */

public class LineFollower {
    private final String TAG = this.getClass().getSimpleName();

    private float[] SensorData;
    private ParamLineTracking sParamLineTracking = new ParamLineTracking();

    public static class RGBSensor {
        String name = "Null";// Center, Left, Right
        boolean changed = false;
        float r = 0.0f;
        float g = 0.0f;
        float b = 0.0f;
    }

    public RGBSensor getUpdatedRGBValue(RGBSensor rgb, float[] mSensorData) {
        this.SensorData = mSensorData;
        switch (rgb.name){
            case "Center" :
//                Log.i(TAG, "getUpdatedRGBValue, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb.r, rgb.g, rgb.b));
                if (rgb.r != SensorData[e_Sensor.DropIR_Dist_R70] || rgb.g != SensorData[e_Sensor.DropIR_Dist_L70] || rgb.b != SensorData[e_Sensor.DropIR_Dist_B60]) {
                    rgb.changed = true;
                    rgb.r = SensorData[e_Sensor.DropIR_Dist_R70];
                    rgb.g = SensorData[e_Sensor.DropIR_Dist_L70];
                    rgb.b = SensorData[e_Sensor.DropIR_Dist_B60];
                } else rgb.changed = false;
//                Log.i(TAG, "getUpdatedRGBValue, output rgb = " + String.format("%b, %.3f, %.3f, %.3f", rgb.changed, rgb.r, rgb.g, rgb.b));
                break;
            case "Left" :
                break;
            case"Right" :
                break;
            case"Null" :
                Log.i(TAG, String.format("rgb_name = %s", rgb.name ) + " Please Define it");
                break;
        }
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
//        Log.i(TAG, "getRGB, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb_raw[sParamLineTracking.e_r], rgb_raw[sParamLineTracking.e_g], rgb_raw[sParamLineTracking.e_b]));
        float [] rgb = rgb_raw;
        float max_rgb = Math.max(Math.max(rgb_raw[sParamLineTracking.e_r], rgb_raw[sParamLineTracking.e_g]), rgb_raw[sParamLineTracking.e_b]);
        if (max_rgb > 255.0f) {
            for (int i = 0; i < 3; i++)
                rgb[i] = 255.0f * rgb[i] / max_rgb;
        }
//        Log.i(TAG, "getRGB, output rgb = " + Arrays.toString(rgb));
        return rgb;
    }

    public float[] getHSL(float [] rgb) {
//        Log.i(TAG, "getHSL, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb[sParamLineTracking.e_r], rgb[sParamLineTracking.e_g], rgb[sParamLineTracking.e_b]));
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
//        Log.i(TAG, "getHSL, output hsl = " + Arrays.toString(hsl));
        return hsl;
    }

    public float getGray(float[] rgb){
        float gray = 0;
        for(int i = 0; i<3; i++) gray = gray+rgb[i];
        gray = gray/3;
        return gray;
    }

    public int recognizeColor(float [] hsl) {
        // r, g, b, k, other = 1, 2, 3, 4, 0
//        Log.i(TAG, "recognizeColor, input hsl = " + String.format("%.3f, %.3f, %.3f", hsl[sParamLineTracking.e_h], hsl[sParamLineTracking.e_s], hsl[sParamLineTracking.e_l]));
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
//        Log.i(TAG, "recognizeColor, output color = " + String.format("%d", color));
        return color;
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
        float w_std = 0.0f;
        // velocity boundary
        float [] vel_vz = {0.15f, 1.00f};
        float [] vel_vx = {0.00f, 0.15f};
        // control parameters
        float vz_xb = 0.80f;//rotation parameter
        float vz_ya = vel_vz[0] / vel_vz[1];
        float vx_xb = 0.80f;//rotation parameter
        float vx_yb = vel_vx[0] / vel_vx[1];
        // boundary
        // BR = 3.70f, BL = 4.00f, GR = 6.00f, GL = 6.50f, G0 = 1.00f, B0 = 0.00f;  tape K1
        // BR = 0.70f, BL = 0.72f, GR = 6.00f, GL = 6.50f, G0 = 1.00f, B0 = 0.00f;  tape K2
        // BR = 0.90f, BL = 0.90f, GR = 10.00f, GL = 10.70f, G0 = 1.00f, B0 = 0.00f; paper
        float [] param_boundary = {0.70f, 0.72f, 6.00f, 6.50f, 1.00f, 0.00f};
    }

}
