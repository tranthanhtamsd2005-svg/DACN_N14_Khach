package com.homemate.app.home;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class HomeCategoryOrder {
    private HomeCategoryOrder() {
    }

    public static List<ServiceCategory> sort(List<ServiceCategory> categories) {
        List<ServiceCategory> ordered = new ArrayList<>(categories);
        ordered.sort(Comparator.comparingInt(category -> rank(category.getCode())));
        return ordered;
    }

    private static int rank(String code) {
        switch (code) {
            case "DM_DIEN":
                return 0;
            case "DM_DIEN_LANH":
                return 1;
            case "DM_NUOC":
                return 2;
            case "DM_GIAT":
                return 3;
            case "DM_XAY_DUNG":
                return 4;
            case "DM_CO_KHI":
                return 5;
            case "DM_NOI_THAT":
                return 6;
            case "DM_VE_SINH":
                return 7;
            case "DM_THONG_NGHET":
                return 8;
            case "DM_CHUYEN_NHA":
                return 9;
            case "DM_KHAC":
                return 11;
            default:
                return 10;
        }
    }
}
