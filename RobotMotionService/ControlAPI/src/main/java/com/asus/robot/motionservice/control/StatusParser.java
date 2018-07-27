package com.asus.robot.motionservice.control;

import android.util.Log;

import com.asus.robot.motionservice.control.constant.e_MCUIndex;

import java.nio.ByteBuffer;

/**
 * Created by Justin_Liang on 2018/5/8.
 * This class is to parse mcu status like mobile status, neck status, dropIR flag ... etc
 */

public class StatusParser {
    /**
     * Log messages identifier
     */
    private final static String TAG = StatusParser.class.getSimpleName();

    /**
     * size of each status ID
     */
    private final static int BASIC_SENSOR_SIZE = 14;

    private final static int FIRMWARE_VERSION_SIZE = 4;

    private final static int DROPIR_TYPE_SIZE = 1;

    private final static int CONTROLLER_LIMIT_SIZE = 6;

    private final static int CONTROLLER_OFFSET_SIZE = 4;

    private final static int CONTROLLER_PID_SIZE = 8;

    private final static int CALIBRATION_VALUE_SIZE = 5;

    private final static int COLOR_CALIBRATED_DATA_SIZE = 9;

    private final static int COLOR_RAW_DATA_SIZE = 9;

    /**
     * the ID of status from MCU
     */
    private final static int BASIC_SENSOR = 0x01;

    private final static int FIRMWARE_VERSION = 0x11;

    private final static int DROPIR_TYPE = 0x12;

    private final static int CONTROLLER_LIMIT = 0x13;

    private final static int CONTROLLER_OFFSET = 0x14;

    private final static int CONTROLLER_PID = 0x15;

    private final static int CALIBRATION_VALUE = 0x18;

    private final static int COLOR_CALIBRATED_DATA = 0x24;

    private final static int COLOR_RAW_DATA = 0x25;

    private static final int receivedSensorDataSizeTemp = 68;

    private static int[] FirmwareInfo = new int[receivedSensorDataSizeTemp];

    private static final int receivedSensorDataSize = 50;

    private static int[] SensorStatus = new int[receivedSensorDataSize];

    public static void onStatusChanged(byte[] mBuffer) {
        int index = 3; // ID start index
        int segPacketSize, iRawData;
        while (index < mBuffer.length - 1) {
            switch (mBuffer[index]) {
                case BASIC_SENSOR:
                    iRawData = index + 2;
                    segPacketSize = 4;
                    // make sure the data length is aligned
                    int minSize = Math.min(mBuffer[index + 1], BASIC_SENSOR_SIZE);
                    for (int i = 0; i < (minSize - 3); i++) { // timestamp is 4 bytes
                        SensorStatus[i] = statusParser(mBuffer, segPacketSize, iRawData);
                        iRawData += segPacketSize;
                        segPacketSize = 1;
                    }
                    if (mBuffer[index + 1] > BASIC_SENSOR_SIZE) {
                        Log.i(TAG, String.format("Packet size(%d) is longer than android defined(%d)...", mBuffer[index + 1], BASIC_SENSOR_SIZE));
                        index = iRawData + (mBuffer[index + 1] - BASIC_SENSOR_SIZE);
                    } else
                        index = iRawData;
//                    Log.i(TAG,String.format("BASIC_SENSOR DONE..."));
                    break;
//                    case FIRMWARE_VERSION:
//                        iRawData = index + 2;
//                        segPacketSize = 1;
//                        for(int i = 0; i < FIRMWARE_VERSION_SIZE; i++){
//                            FirmwareInfo[e_MCUIndex.Firmware0 + i] = statusParser(mBuffer, segPacketSize, iRawData);
//                            iRawData += segPacketSize;
//                        }
//                        index = iRawData;
////                    Log.i(TAG,String.format("FIRMWARE_VERSION DONE..."));
//                        break;
//                    case DROPIR_TYPE:
//                        iRawData = index + 2;
//                        segPacketSize = 1;
//                        for(int i = 0; i < DROPIR_TYPE_SIZE; i++){
//                            FirmwareInfo[e_MCUIndex.DropIRInfo + i] = statusParser(mBuffer, segPacketSize, iRawData);
//                            iRawData += segPacketSize;
//                        }
//                        index = iRawData;
////                    Log.i(TAG,String.format("DROPIR_TYPE DONE..."));
//                        break;
//                    case CONTROLLER_LIMIT:
//                        iRawData = index + 2;
//                        segPacketSize = 1;
//                        for(int i = 0; i < CONTROLLER_LIMIT_SIZE; i++){
//                            FirmwareInfo[e_MCUIndex.Limit0+ i] = statusParser(mBuffer, segPacketSize, iRawData);
//                            iRawData += segPacketSize;
//                        }
//                        index = iRawData;
////                    Log.i(TAG,String.format("CONTROLLER_LIMIT DONE..."));
//                        break;
//                    case CONTROLLER_OFFSET:
//                        iRawData = index + 2;
//                        segPacketSize = 1;
//                        for(int i = 0; i < CONTROLLER_OFFSET_SIZE; i++){
//                            FirmwareInfo[e_MCUIndex.Offset0 + i] = statusParser(mBuffer, segPacketSize, iRawData);
//                            iRawData += segPacketSize;
//                        }
//                        index = iRawData;
////                    Log.i(TAG,String.format("CONTROLLER_OFFSET DONE..."));
//                        break;
//                    case CONTROLLER_PID:
//                        iRawData = index + 2;
//                        segPacketSize = 1;
//                        for(int i = 0; i < CONTROLLER_PID_SIZE; i++){
//                            FirmwareInfo[e_MCUIndex.PID0 + i] = statusParser(mBuffer, segPacketSize, iRawData);
//                            iRawData += segPacketSize;
//                        }
//                        index = iRawData;
////                    Log.i(TAG,String.format("CONTROLLER_PID DONE..."));
//                        break;
//                    case CALIBRATION_VALUE:
//                        iRawData = index + 2;
//                        segPacketSize = 1;
//                        for(int i = 0; i < (CALIBRATION_VALUE_SIZE - 1); i++){
//                            if(i < 3){
//                                FirmwareInfo[e_MCUIndex.CalibrationType + i] = statusParser(mBuffer, segPacketSize, iRawData);
//                                iRawData += segPacketSize;
//                            }else{
//                                int dataLowPart = statusParser(mBuffer, segPacketSize, iRawData);
//                                int dataHighPart = statusParser(mBuffer, segPacketSize, iRawData + 1);
//                                if(dataLowPart < 0) {
//                                    if (dataHighPart < 0)
//                                        FirmwareInfo[e_MCUIndex.CalibrationType + i] = (dataLowPart + 256) + (dataHighPart + 256) * 256;
//                                    else
//                                        FirmwareInfo[e_MCUIndex.CalibrationType + i] = (dataLowPart + 256) + dataHighPart * 256;
//                                }
//                                else {
//                                    if (dataHighPart < 0)
//                                        FirmwareInfo[e_MCUIndex.CalibrationType + i] = dataLowPart + (dataHighPart + 256) * 256;
//                                    else
//                                        FirmwareInfo[e_MCUIndex.CalibrationType + i] = dataLowPart + dataHighPart * 256;
//                                }
//                                iRawData += segPacketSize * 2;
//                            }
//                        }
//                        index = iRawData;
////                    Log.i(TAG,String.format("CALIBRATION_VALUE DONE..."));
//                        break;
                case CALIBRATION_VALUE:
                    iRawData = index + 2;
                    segPacketSize = 1;
                    for (int i = 0; i < (CALIBRATION_VALUE_SIZE - 1); i++) {
                        if (i < 3) {
                            FirmwareInfo[e_MCUIndex.CalibrationType + i] = statusParser(mBuffer, segPacketSize, iRawData);
                            iRawData += segPacketSize;
                        } else {
                            int dataLowPart = statusParser(mBuffer, segPacketSize, iRawData);
                            int dataHighPart = statusParser(mBuffer, segPacketSize, iRawData + 1);
                            if (dataLowPart < 0) {
                                if (dataHighPart < 0)
                                    FirmwareInfo[e_MCUIndex.CalibrationType + i] = (dataLowPart + 256) + (dataHighPart + 256) * 256;
                                else
                                    FirmwareInfo[e_MCUIndex.CalibrationType + i] = (dataLowPart + 256) + dataHighPart * 256;
                            } else {
                                if (dataHighPart < 0)
                                    FirmwareInfo[e_MCUIndex.CalibrationType + i] = dataLowPart + (dataHighPart + 256) * 256;
                                else
                                    FirmwareInfo[e_MCUIndex.CalibrationType + i] = dataLowPart + dataHighPart * 256;
                            }
                            iRawData += segPacketSize * 2;
                        }
                    }
                    index = iRawData;
//                    Log.i(TAG,String.format("CALIBRATION_VALUE DONE..."));
                    break;
                case COLOR_CALIBRATED_DATA:
                    iRawData = index + 2;
                    segPacketSize = 1;
                    for (int i = 0; i < COLOR_CALIBRATED_DATA_SIZE; i++) {
                        FirmwareInfo[e_MCUIndex.Color_Center_Red + i] = statusParser(mBuffer, segPacketSize, iRawData);
                        iRawData += segPacketSize;
                    }
                    index = iRawData;
                    Log.i(TAG, String.format("COLOR_CALIBRATED_DATA"));
                    break;

                case COLOR_RAW_DATA:
                    iRawData = index + 2;
                    segPacketSize = 4;
                    for (int i = 0; i < COLOR_RAW_DATA_SIZE; i++) {
                        FirmwareInfo[e_MCUIndex.Color_Center_Raw_Red + i] = statusParser(mBuffer, segPacketSize, iRawData);
                        iRawData += segPacketSize;
                    }
                    index = iRawData;
                    break;

                default:
                    if (index < mBuffer.length - 1) {
                        index = index + mBuffer[index + 1] + 2;
                    }
//                    Log.i(TAG,String.format("default DONE..."));
                    break;
            }
        }
//        Log.i(TAG,String.format("onStatusChanged DONE..."));
    }

    /**
     * Decodes the packet from MCU
     *
     * @param mBuffer       packet from MCU
     * @param segPacketSize segment packet size
     * @param iData         the index which data start
     * @return decoded status
     */
    private static int statusParser(byte[] mBuffer, int segPacketSize, int iData) {
        byte[] arr = new byte[]{0, 0, 0, 0};
        if (segPacketSize == 1)
            arr = new byte[]{0, 0, 0, mBuffer[iData]};
        else if (segPacketSize == 2)
            arr = new byte[]{0, 0, mBuffer[iData + 1], mBuffer[iData]};
        else if (segPacketSize == 4)
            arr = new byte[]{mBuffer[iData + 3], mBuffer[iData + 2], mBuffer[iData + 1], mBuffer[iData]};

        ByteBuffer wrapped = ByteBuffer.wrap(arr);

        return (wrapped.getInt());
    }

    public static int[] getStatusData() {
        return SensorStatus;
    }

    public static int[] getFirmwareInfo() {
        return FirmwareInfo;
    }
}
