package com.homemate.app.booking;

public final class Region {
    public String maKhuVuc;
    public String tenKhuVuc;

    public boolean valid() {
        return maKhuVuc != null && !maKhuVuc.isBlank() && maKhuVuc.length() <= 20
                && tenKhuVuc != null && !tenKhuVuc.isBlank();
    }

    @Override
    public String toString() {
        return tenKhuVuc == null ? "" : tenKhuVuc;
    }
}
