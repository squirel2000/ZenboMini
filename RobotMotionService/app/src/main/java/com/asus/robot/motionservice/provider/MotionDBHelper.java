package com.asus.robot.motionservice.provider;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/**
 * Created by Benjamin on 2018/08/09
 */
public class MotionDBHelper extends SQLiteOpenHelper {

    private final static String DB_NAME = "motion.db";
    private final static int DB_VERSION = 1;
    public static final String MOTION_TABLE_NAME = "motionStatus";

    private String CREATE_MOTION_TABLE = "CREATE TABLE IF NOT EXISTS "
            + MOTION_TABLE_NAME + " (id INTEGER PRIMARY KEY,"
			+ "baseWheelLock INTEGER,"
            + "avoidanceEnablement INTEGER,"
			+ "antiDroppingEnablement INTEGER"
			+ ");";

    public MotionDBHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(CREATE_MOTION_TABLE);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {

    }
}
