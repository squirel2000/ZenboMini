package com.asus.robotmotionclient;

import android.support.v4.app.Fragment;
import android.support.v4.app.FragmentManager;
import android.support.v4.app.FragmentPagerAdapter;

/**
 * Created by Justin_Liang on 2018/5/10.
 */

public class TabPagerAdapter extends FragmentPagerAdapter {
    private int mNumOfTabs;

    public TabPagerAdapter(FragmentManager fm, int NumOfTabs) {
        super(fm);
        this.mNumOfTabs = NumOfTabs;
    }

    @Override
    public Fragment getItem(int position) {
        switch (position) {
            case 0:
                return new Sensor_Frag();
            case 1:
                return new Basic_Frag();
            case 2:
                return new Moderate_Frag();
            case 3:
                return new Advance_Frag();
            case 4:
                return new Vendor_Frag();
            case 5:
                return new Calibration_Frag();
            case 6:
                return new Setting_Frag();
            default:
                return null;
        }

    }

    @Override
    public int getCount() {
        return mNumOfTabs;
    }

    @Override
    public CharSequence getPageTitle(int position) {
        switch (position) {
            case 0:
                return "Sensor_Frag";
            case 1:
                return "Basic_Frag";
            case 2:
                return "Moderate_Frag";
            case 3:
                return "Advance_Frag";
            case 4:
                return "Vendor_Frag";
            case 5:
                return "Calibration_Frag";
            case 6:
                return "Setting_Frag";

        }
        return super.getPageTitle(position);
    }
}
