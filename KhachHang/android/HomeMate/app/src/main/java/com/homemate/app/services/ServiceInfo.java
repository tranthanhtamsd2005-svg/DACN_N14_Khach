package com.homemate.app.services;

import java.math.BigDecimal;

public final class ServiceInfo {
    private final String code;
    private final String categoryCode;
    private final String categoryName;
    private final String name;
    private final String description;
    private final BigDecimal minPrice;
    private final BigDecimal maxPrice;
    private final int warrantyHours;
    private final int complaintHours;

    public ServiceInfo(String code, String categoryCode, String categoryName, String name,
                       String description, BigDecimal minPrice, BigDecimal maxPrice,
                       int warrantyHours, int complaintHours) {
        this.code = code;
        this.categoryCode = categoryCode;
        this.categoryName = categoryName;
        this.name = name;
        this.description = description;
        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
        this.warrantyHours = warrantyHours;
        this.complaintHours = complaintHours;
    }

    public String getCode() {
        return code;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getMinPrice() {
        return minPrice;
    }

    public BigDecimal getMaxPrice() {
        return maxPrice;
    }

    public int getWarrantyHours() {
        return warrantyHours;
    }

    public int getComplaintHours() {
        return complaintHours;
    }
}
