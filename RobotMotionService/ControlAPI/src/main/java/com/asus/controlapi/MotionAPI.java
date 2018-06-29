package com.asus.controlapi;

import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.RemoteException;
import android.util.Log;

import com.asus.android.robot.RobotControlManager;
import com.asus.controlapi.constant.e_CmdID;
import com.asus.controlapi.constant.e_Neck;
import com.asus.controlapi.constant.e_Sensor;
import com.asus.controlapi.constant.e_Status;
import com.asus.controlapi.constant.e_rtn;
import com.asus.controlapi.listener.SensorListener;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Objects;


/**
 * Created by Justin_Liang on 2018/5/8.
 */

public class MotionAPI implements SensorListener {
    /**
     * Log messages identifier
     */
    private static final String TAG = MotionAPI.class.getSimpleName();

    private static final int MCU_UNIT_M = 1000, MCU_UNIT_DEG = 10, MCU_UNIT_MSEC = 1000;

    private Context mContext;
    private RobotControlManager mRobotControlManager;

    /**
     * About time constant
     */
    private static final int TIME_SLEEP = 100;
    private final static int TIME_RESPOND = 3000; // OLP detect time

    private float[] curNeckJointAngle = {0, 0};
    /**
     * Creates a MotionAPI with the arguments
     *
     * @param context             scene of the app
     * @param robotControlManager communication interface to mcu in order to send command
     */
    ///Leocy LineFollowing Flag & Parameter
    private boolean lineFollowing_flag = true;
    ParamLineTracking sParamLineTracking = new ParamLineTracking();
    ////////////////////////////////////////////////////

    public MotionAPI(Context context, RobotControlManager robotControlManager) {
        this.mContext = context;
        this.mRobotControlManager = robotControlManager;
    }

    public int ctrlNeckJointBridge(float yawAngle, float yawTime, float pitchAngle, float pitchTime) {
        Log.i(TAG, String.format("Neck before action(%.3f, %.3f)", Math.toDegrees(SensorData[e_Sensor.NeckYawEnc]), Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc])));
        Log.i(TAG, String.format("ctrlNeckJoint(yaw, yawTime, pitch, pitchTime) = (%3.3f, %3.3f, %3.3f, %3.3f)", Math.toDegrees(yawAngle), yawTime, Math.toDegrees(pitchAngle), pitchTime));
        long startTimeStamp1 = System.currentTimeMillis();
        int result = sendCommand(ctrlNeckJoint(yawAngle, yawTime, pitchAngle, pitchTime));
        if(result >= e_rtn.Pass){
            int executedTime = (int) (Math.max(yawTime, pitchTime) * MCU_UNIT_MSEC);
            result = checkNeckStatus(result, executedTime);
            long startTimeStamp2 = System.currentTimeMillis();
            if (result > e_rtn.Initial) {
                curNeckJointAngle = new float[]{yawAngle, pitchAngle};
            } else {
                curNeckJointAngle = new float[]{SensorData[e_Sensor.NeckYawEnc], SensorData[e_Sensor.NeckPitchEnc]};
            }
            Log.i(TAG, String.format("Neck after action(%.3f, %.3f) and Time(%d, %d) and result: %d", Math.toDegrees(SensorData[e_Sensor.NeckYawEnc]), Math.toDegrees(SensorData[e_Sensor.NeckPitchEnc]), (System.currentTimeMillis() - startTimeStamp1), (System.currentTimeMillis() - startTimeStamp2), result));
        }

        return result;
    }

    private String ctrlNeckJoint(float yawAngle, float yawTime, float pitchAngle, float pitchTime) {
        short targetPose[] = {(short) (Math.toDegrees(yawAngle) * MCU_UNIT_DEG), (short) (Math.toDegrees(pitchAngle) * MCU_UNIT_DEG), (short) (yawTime * MCU_UNIT_MSEC), (short) (pitchTime * MCU_UNIT_MSEC)};  // Convert to 0.1 deg and msec

        return MotionUtil.cmdBytesToHex(e_CmdID.NeckJointCtrl, targetPose);
    }
    public float calLineFollowerBridge(int color, float refIntensity, int avoidanceMode) {
        return calibrationLineFollower(color, refIntensity, avoidanceMode);
    }

    private float calibrationLineFollower(int color, float refIntensity, int avoidanceMode) {
        switch (color){
            case 0 :
                //calibration black tape
                sParamLineTracking.param_boundary[sParamLineTracking.e_bl] = SensorData[e_Sensor.DropIR_Rate_L70];
                sParamLineTracking.param_boundary[sParamLineTracking.e_br] = SensorData[e_Sensor.DropIR_Rate_R70];
                break;
            case 1 :
                //calibration white floor
                sParamLineTracking.param_boundary[sParamLineTracking.e_gl] = SensorData[e_Sensor.DropIR_Rate_L70];
                sParamLineTracking.param_boundary[sParamLineTracking.e_gr] = SensorData[e_Sensor.DropIR_Rate_R70];
                break;
        }
        return (SensorData[e_Sensor.DropIR_Rate_L70] + SensorData[e_Sensor.DropIR_Rate_R70] / 2);
    }

    public float initLineFollowerBridge(int color, float refIntensity, int avoidanceMode) {
        return initLineFollower(color, refIntensity, avoidanceMode);
    }

    private float initLineFollower(int color, float refIntensity, int avoidanceMode) {
        setBaseVel(0.0f, 0.25f, 0.005f, avoidanceMode);
        long init_time = System.currentTimeMillis();
        float time_out = 0.0f, error_sum = 0.0f, error_avg = 0.0f, error_std = 0.0f;
        ArrayList<Float> array_error_p = new ArrayList<Float>();
        array_error_p.clear();
        ProximitySensor p_sensor = new ProximitySensor();
        while ((array_error_p.size() < 120) && ( time_out < 8000.0f )){
            p_sensor = getUpdatePValue(p_sensor);
            if(p_sensor.changed){
                ProximitySensor p_sensor_nor = normalizePValue(p_sensor);
                array_error_p.add(p_sensor_nor.pr - p_sensor_nor.pl);
                // Log.i(TAG+"initLineFollower", String.format("initLineFollower array_error_p size = %d",array_error_p.size()));
            }
            time_out = System.currentTimeMillis()-init_time;
        }
        setBaseVel(0.0f, 0.0f, 0.005f, avoidanceMode);
        for(int i = 0; i < array_error_p.size(); i++) error_sum += array_error_p.get(i);
        error_avg = error_sum / array_error_p.size();
        for(int i = 0; i < array_error_p.size(); i++) error_std = error_std + (float) Math.pow( (array_error_p.get(i) - error_avg), 2);
        error_std = (float) Math.pow( (error_std / array_error_p.size()), 0.5);
        Log.i(TAG, "initLineFollower" + String.format("initLineFollower error_avg, error_std = %.3f, %.3f", error_avg, error_std));
        sParamLineTracking.w_std = error_std;
        return error_std;
    }

    public int startLineFollowerBridge(float refDistance, float refIntensity, int avoidanceMode) {
        return startLineFollower(refDistance, refIntensity, avoidanceMode);
    }

    private int startLineFollower(float refDistance, float refIntensity, int avoidanceMode) {
        //TODO LeoCY implement here
        Log.i(TAG, String.format("StartLineFollower"));
        lineFollowing_flag = true;
        float color_r_gain = 1.399f/0.652f, color_b_gain = 1.399f/1.021f;
        float[] rgb ,hsl;
        ArrayList<String> RGB_temp = new ArrayList<String>();
        String behavior = "LineFollowing", last_color ="", tmp ="";;
        int color, no_color_count = 0;
        // init ProximitySensor
        ProximitySensor p_sensor = new ProximitySensor();
        while (lineFollowing_flag) {
            ////////////////////////////////////////RGB Calibration & RGB to HSL & RecognizeColor//////////////////////////////////////////////
            RGBSensor rgb_sensor = new RGBSensor();
            getUpdatedRGBValue(rgb_sensor);
            if(rgb_sensor.changed) {
                float[] rgb_raw = {SensorData[e_Sensor.DropIR_Dist_R70] * 1000.f * color_r_gain, SensorData[e_Sensor.DropIR_Dist_L70] * 1000.f, SensorData[e_Sensor.DropIR_Dist_B60] * 1000.f * color_b_gain};
                rgb = getRGB(rgb_raw);
                hsl = getHSL(rgb);
                color = recognizeColor(hsl);
                /////////////////////////////////////////Decide Behavior/////////////////////////////////////////
                if ((color == 1) && (RGB_temp.size() < 3)) {
                    if (Objects.equals(last_color, "R")) {
                    } else {
                        RGB_temp.add("R");
                        last_color = "R";
                    }
                } else if ((color == 2) && (RGB_temp.size() < 3)) {
                    if (Objects.equals(last_color, "G")) {
                    } else {
                        RGB_temp.add("G");
                        last_color = "G";
                    }
                } else if ((color == 3) && (RGB_temp.size() < 3)) {
                    if (Objects.equals(last_color, "B")) {
                    } else {
                        RGB_temp.add("B");
                        last_color = "B";
                    }
                } else {
                    if ((RGB_temp.size() == 3) && (no_color_count > 40)) {
                        for (int i = 0; i < RGB_temp.size(); i++) tmp = tmp + RGB_temp.get(i);
                        Log.i(TAG, String.format("tmp = %s ", tmp));
                        if (Objects.equals(tmp, "BGB")) behavior = "Left";
                        if (Objects.equals(tmp, "GBG")) behavior = "Right";
                        if (Objects.equals(tmp, "GRG")) behavior = "UTurn";
                        if (Objects.equals(tmp, "BRB")) behavior = "UTurn";
                        Log.i(TAG, String.format("behavior = %s", behavior));
                        RGB_temp.clear();
                        last_color = "";
                        tmp = "";
                        no_color_count = 0;
                    } else if (RGB_temp.size() == 3) {
                        no_color_count++;
                    }
                }
            }
            /////////////////////////////////////////////////Behavior Content/////////////////////////////////////
            switch (behavior) {
                case "LineFollowing":
                    p_sensor = getUpdatePValue(p_sensor);
                    if (p_sensor.changed == true) {
                        ProximitySensor p_sensor_nor = normalizePValue(p_sensor);
                        float error_pr_pl = p_sensor_nor.pr - p_sensor_nor.pl;
                        float vx = sParamLineTracking.vel_vx[sParamLineTracking.e_max] * generateVx(error_pr_pl, sParamLineTracking.w_std * 1.0f, sParamLineTracking.vx_xb, sParamLineTracking.vx_yb);
                        float vz = sParamLineTracking.vel_vz[sParamLineTracking.e_max] * generateVz(error_pr_pl, sParamLineTracking.w_std * 3.0f, sParamLineTracking.vz_xb, sParamLineTracking.vz_ya);
                        setBaseVel(vx, vz, (0.005f+0.145f*Math.abs(error_pr_pl)), avoidanceMode);
                    }
                    break;
                case "Left":
                    Log.i(TAG, String.format("Go Left"));
                    setBaseVel(0, 0, 0.500f , avoidanceMode);
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e1) {
                        e1.printStackTrace();
                    }
                    behavior = "LineFollowing";
                    break;
                case "Right":
                    Log.i(TAG, String.format("Go Right"));
                    setBaseVel(0, 0, 0.500f , avoidanceMode);
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e1) {
                        e1.printStackTrace();
                    }
                    behavior = "LineFollowing";
                    break;
                case "UTurn":
                    Log.i(TAG, String.format("U Turn"));
                    setBaseVel(0, 0, 0.500f , avoidanceMode);
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException e1) {
                        e1.printStackTrace();
                    }
                    behavior = "LineFollowing";
                    break;
            }
            if(!lineFollowing_flag){
                setBaseVel(0, 0, 0.500f , avoidanceMode);
                break;
            }
        }
        return e_rtn.Pass;
    }

    public ProximitySensor normalizePValue(ProximitySensor p_sensor) {
        ProximitySensor p_sensor_nor = new ProximitySensor();
        p_sensor_nor.pr = (p_sensor.pr - sParamLineTracking.param_boundary[sParamLineTracking.e_br]) * ((sParamLineTracking.param_boundary[sParamLineTracking.e_g0] - sParamLineTracking.param_boundary[sParamLineTracking.e_b0]) / (sParamLineTracking.param_boundary[sParamLineTracking.e_gr] - sParamLineTracking.param_boundary[sParamLineTracking.e_br]));
        p_sensor_nor.pl = (p_sensor.pl - sParamLineTracking.param_boundary[sParamLineTracking.e_bl]) * ((sParamLineTracking.param_boundary[sParamLineTracking.e_g0] - sParamLineTracking.param_boundary[sParamLineTracking.e_b0]) / (sParamLineTracking.param_boundary[sParamLineTracking.e_gl] - sParamLineTracking.param_boundary[sParamLineTracking.e_bl]));
        return p_sensor_nor;
    }

    public ProximitySensor getUpdatePValue(ProximitySensor p) {
        Log.i(TAG, "getUpdatePValue, input p = " + String.format("%.3f, %.3f", p.pl, p.pr));
        if (p.pl != SensorData[e_Sensor.DropIR_Rate_L70] || p.pr != SensorData[e_Sensor.DropIR_Rate_R70]) {
            p.changed = true;
            p.pl = SensorData[e_Sensor.DropIR_Rate_L70];
            p.pr = SensorData[e_Sensor.DropIR_Rate_R70];
        } else p.changed = false;
        Log.i(TAG, "getUpdatePValue, output p = " + String.format("%b, %.3f, %.3f", p.changed, p.pl, p.pr));
        return p;
    }

    public RGBSensor getUpdatedRGBValue(RGBSensor rgb) {
        Log.i(TAG, "getUpdatedRGBValue, input rgb = " + String.format("%.3f, %.3f, %.3f", rgb.r, rgb.g, rgb.b));
        if (rgb.r != SensorData[e_Sensor.DropIR_Dist_R70] || rgb.g != SensorData[e_Sensor.DropIR_Dist_L70] || rgb.b != SensorData[e_Sensor.DropIR_Dist_B60]) {
            rgb.changed = true;
            rgb.r = SensorData[e_Sensor.DropIR_Dist_R70];
            rgb.g = SensorData[e_Sensor.DropIR_Dist_L70];
            rgb.b = SensorData[e_Sensor.DropIR_Dist_B60];
        } else rgb.changed = false;
        Log.i(TAG, "getUpdatedRGBValue, output rgb = " + String.format("%b, %.3f, %.3f, %.3f", rgb.changed, rgb.r, rgb.g, rgb.b));
        return rgb;
    }

    public float [] generateVel(float x, float xa, float xb, float ya) {
        float [] vel = {1.0f, 0.0f};
        float abs_x = Math.abs(x);
        if (xa > xb) vel[sParamLineTracking.e_vz] = 1.0f;
        else if (abs_x <= xa) vel[sParamLineTracking.e_vz] = 0.0f;
        else if (abs_x >= xb) vel[sParamLineTracking.e_vz] = 1.0f;
        else vel[sParamLineTracking.e_vz] = ya + (1.0f - ya) * (abs_x - xa) / (xb - xa);
        if (x < 0.0f) vel[sParamLineTracking.e_vz] = -1.0f * vel[sParamLineTracking.e_vz];
        vel[sParamLineTracking.e_vx] = 1.0f - Math.abs(vel[sParamLineTracking.e_vz]);
        return vel;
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

    public int stopLineFollowerBridge() {
        return stopLineFollower();
    }

    private int stopLineFollower() {

        //TODO LeoCY implement here
        lineFollowing_flag = false;
        Log.i(TAG, String.format("StopLineFollower"));
        setBaseVel(0.0f, 0.0f, 0.0f, 1);
        return e_rtn.Pass;
    }

    public class ProximitySensor {
        boolean changed = false;
        float pl = 0.0f;
        float pr = 0.0f;
    }

    public class RGBSensor {
        boolean changed = false;
        float r = 0.0f;
        float g = 0.0f;
        float b = 0.0f;
    }

    public class ParamLineTracking {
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
        float vz_xb = 0.67f;//rotation parameter
        float vz_ya = vel_vz[0] / vel_vz[1];
        float vx_xb = 0.67f;//rotation parameter
        float vx_yb = vel_vx[0] / vel_vx[1];
        // boundary
        // BR = 3.70f, BL = 4.00f, GR = 6.00f, GL = 6.50f, G0 = 1.00f, B0 = 0.00f;  tape K1
        // BR = 0.70f, BL = 0.72f, GR = 6.00f, GL = 6.50f, G0 = 1.00f, B0 = 0.00f;  tape K2
        // BR = 0.90f, BL = 0.90f, GR = 10.00f, GL = 10.70f, G0 = 1.00f, B0 = 0.00f; paper
        float [] param_boundary = {0.70f, 0.72f, 6.00f, 6.50f, 1.00f, 0.00f};

    }

    /**
     * Parameter setting or key-in commands w/o defined APIs
     */
    public int sendRawDataBridge(int CmdID, byte[] CmdData) throws RemoteException {
        String str = "";
        for (int i = 0; i < CmdData.length; i++) str += String.format("%d, ", CmdData[i]);
        Log.i(TAG, String.format("sendRawDataBridge: (%d, %d), mCmdData(byte): ", CmdID, CmdData.length) + str);
        return sendCommandDirect(CmdID, CmdData.length, CmdData);
    }

    public int setBaseVelBridge(float vx, float wz, float time, int avoidanceMode) {
        return setBaseVel(vx, wz, time, avoidanceMode);
    }

    /**
     * Ask mcu to do base velocity control within assigned time.
     * This function will not check safety.
     *
     * @param vx            linear velocity (m/s)
     * @param wz            angular velocity (rad/s)
     * @param time          acceleration time (sec)
     * @param avoidanceMode enable/disable obstacle-avoidance
     * @return
     */
    private int setBaseVel(float vx, float wz, float time, int avoidanceMode) {
        if (time < 0.005) time = 0.005f;   // If time = 0.0f, the robot may not stop 2017/03/21
        short[] targetPose = new short[]{(short) (vx * MCU_UNIT_M), (short) (Math.toDegrees(wz) * MCU_UNIT_DEG), (short) (time * MCU_UNIT_MSEC), (short) avoidanceMode};
        Log.i(TAG, String.format("setBaseVel (vx, wz, time) = (%.3f(m/s), %.3f(deg/s), %.3f(s)), AvoidMode = %d", vx, (Math.toDegrees(wz)), time, avoidanceMode));

        return sendCommand(MotionUtil.cmdBytesToHex(e_CmdID.TaskSpaceVelCtrl, targetPose));
    }


    /**
     * Create arrays to put sensor(sensor manager) and status data(robot control manager)
     */
    private static final int receivedSensorDataSize = 50;

    private float[] SensorData = new float[receivedSensorDataSize];
    private int[] StatusData = new int[receivedSensorDataSize];

    @Override
    public void onSensorChanged(float[] sensorData) {
        SensorData = sensorData;
    }

    @Override
    public void onStatusChanged(int[] statusData) {
        StatusData = statusData;
    }

    @Override
    public void onCollisionDetected(int collisionMode) {

    }

    private int checkNeckStatus(int status, int executedTime) {
        int timeStamp = TIME_SLEEP / 2;
        int count = 0, CounterOfLowerBound = (int) Math.floor(executedTime / timeStamp * 0.9f);   // Check the status after 90% of the max. of yawTime or pitchTime
        int CounterOfTimeout = (int) Math.ceil((executedTime + TIME_RESPOND) / timeStamp);
        do {
            try {
                Thread.sleep(timeStamp);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
            if (status > e_rtn.Initial) {
                //TODO implement safety check
//                status = checkSafety();
                if (count >= CounterOfLowerBound &&
                        ((StatusData[e_Status.NeckStatus] & e_Neck.YawBusy) | (StatusData[e_Status.NeckStatus] & e_Neck.PitchBusy)) == 0) {
                    break;    // Finish the neck motion and status
                } else if (!((status <= e_rtn.OT_Neck_Yaw && status > e_rtn.OT_Wheel_L) || (status <= e_rtn.OC_Neck_Yaw && status > e_rtn.OC_Wheel_L) || (status <= e_rtn.OL_Neck_Yaw && status >= e_rtn.OL_Wheel_L))) {
                    status = e_rtn.Pass; //Just return status about neck motors
                }
            }
            count++;
        }
        while (count < CounterOfTimeout && status >= 0 /*&& NeckStopFlag == 0*/ );   // NeckStopFlag added while StopNeck is triggered on 2017/7/13

        if (status > e_rtn.Initial && count >= CounterOfTimeout) {
            Log.i(TAG, String.format("Time out(%d, %d) with NeckStatus: %d, OCP/OLP/OTP = (%d, %d)", count, CounterOfTimeout, StatusData[e_Status.NeckStatus], StatusData[e_Status.CurrentFlag], StatusData[e_Status.TempFlag]));
            status = e_rtn.FailTimeout;
        }
//        else if (NeckStopFlag == 1) {
//            Log.i(TAG, String.format("Terminated by stop command: Stop(motorNo = 5 or 6, stopTime = xxx) "));
//            NeckStopFlag = 0;   // Reset the flag as 0 for the following process.
//        }

        return status;
    }

    /**
     * Send a byte-array command given by user to MCU. This command is not used or defined in MotionService.
     *
     * @param CmdID   Command ID defined by MCU
     * @param CmdSize Command size of the transmitted data
     * @param CmdData Command data in byte array (less than 10 bytes) defined in MCU
     * @return >0 Pass; <0 Fail
     */
    private int sendCommandDirect(int CmdID, int CmdSize, byte[] CmdData) throws RemoteException {
        short[] temp_CmdData = new short[CmdSize];
        short[] mCmdData = new short[CmdSize / 2];
        String str = "";

        for (int i = 0; i < CmdSize; i++) {
            temp_CmdData[i] = (short) (CmdData[i] & 0xFF); // In order to be unsigned byte
        }
        for (int i = 0; i < CmdSize / 2; i++) {
            mCmdData[i] = (short) (temp_CmdData[2 * i + 1] << 8 | temp_CmdData[2 * i]);
            str += String.format("%d, ", mCmdData[i]);
        }
//        short[] mCmdData = new short[]{(short) (temp_CmdData[1] << 8 | temp_CmdData[0]), (short) (temp_CmdData[3] << 8 | temp_CmdData[2]), (short) (temp_CmdData[5] << 8 | temp_CmdData[4]), (short) (temp_CmdData[7] << 8 | temp_CmdData[6]), (short) (temp_CmdData[9] << 8 | temp_CmdData[8])};
        Log.i(TAG, String.format("sendCommand = CmdID: %d; CmdSize: %d; mCmdData(short): ", CmdID, CmdSize) + str);
        return sendCommand(sendCommandDirect((short) CmdID, (short) CmdSize / 2, mCmdData));
    }

    /**
     * Send a command given by user to MCU
     *
     * @param CmdID
     * @param CmdSize
     * @param CmdData
     * @return
     */
    private String sendCommandDirect(int CmdID, int CmdSize, short CmdData[]) {
        String cmdHex = MotionUtil.cmdBytesToHex((short) CmdID, CmdData);
        return (cmdHex);
    }

    /**
     * aa55 + LengthByte + (CmdID + CmdSize + CmdData) + CheckSum, where CheckSum = bytesToHex( XOR(textCommandPacket) ).substring(6, 8)
     *
     * @param CmdPacket
     * @return e_rtn
     */
    private int sendCommand(String CmdPacket) {
        int count = 0, result;
        String LengthByte = MotionUtil.bytesToHex((ByteBuffer.allocate(4).putInt(CmdPacket.length() / 2).array())).substring(6, 8);    // Only take the last two byte, that is, 0xFFFFFFFF -> 0xFF
        String textCommandPacket = LengthByte + CmdPacket;
        String sendCommandPacket = "aa55" + textCommandPacket + MotionUtil.bytesToHex(MotionUtil.CheckSum(textCommandPacket)).substring(6, 8);
        do {
            try {
                mRobotControlManager.writeCommand(MotionUtil.hexStringToByteArray(sendCommandPacket));
                Log.d(TAG, "--sendCommand()--> Success: " + sendCommandPacket);
                result = e_rtn.Pass;
                break;
            } catch (Exception e) {
                count++;
                Log.d(TAG, String.format("--sendCommand()--> failed: " + sendCommandPacket + ", retry = %d", count));
                result = e_rtn.FailSendCmdData;

                try {
                    Thread.sleep(5);
                } catch (InterruptedException e1) {
                    e1.printStackTrace();
                }
            }
        } while (count < 3); //Fail and retry 3 times
        Log.d(TAG, String.format("--sendCommand()--> " + sendCommandPacket + ", result = %d", result));
        return result;
    }
}
