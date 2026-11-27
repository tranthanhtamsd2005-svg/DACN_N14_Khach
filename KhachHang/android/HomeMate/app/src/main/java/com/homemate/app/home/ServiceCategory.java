package com.homemate.app.home;

public final class ServiceCategory {
    private final String code;
    private final String name;
    private final long serviceCount;

    public ServiceCategory(String code, String name, long serviceCount) {
        this.code = code;
        this.name = name;
        this.serviceCount = serviceCount;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public long getServiceCount() {
        return serviceCount;
    }
}
