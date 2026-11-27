package com.homemate.app.home;

import androidx.annotation.DrawableRes;

import com.homemate.app.R;

public final class CategoryIcons {
    private CategoryIcons() {
    }

    @DrawableRes
    public static int forCode(String code) {
        if (code == null) return R.drawable.ic_category_other;
        switch (code) {
            case "DM_DIEN":
                return R.drawable.ic_category_electric;
            case "DM_DIEN_LANH":
                return R.drawable.ic_category_cooling;
            case "DM_NUOC":
                return R.drawable.ic_category_plumbing;
            case "DM_GIAT":
                return R.drawable.ic_category_appliances;
            case "DM_XAY_DUNG":
                return R.drawable.ic_category_construction;
            case "DM_CO_KHI":
                return R.drawable.ic_category_metal;
            case "DM_NOI_THAT":
                return R.drawable.ic_category_furniture;
            case "DM_VE_SINH":
                return R.drawable.ic_category_cleaning;
            case "DM_THONG_NGHET":
                return R.drawable.ic_category_drain;
            case "DM_CHUYEN_NHA":
                return R.drawable.ic_category_moving;
            case "DM_KHAC":
                return R.drawable.ic_category_other;
            default:
                return R.drawable.ic_category_other;
        }
    }
}
