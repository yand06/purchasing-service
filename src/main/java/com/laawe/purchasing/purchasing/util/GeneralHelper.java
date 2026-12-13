package com.laawe.purchasing.purchasing.util;

public final class GeneralHelper {

    public static final String DRAFT = "DRAFT";
    public static final String SUBMITTED = "SUBMITTED";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";
    public static final String ANOMALI = "ANOMALI";

    private GeneralHelper() {
    }

    public static String extractPoStatus(Integer poStatus) {
        if (poStatus == null) return ANOMALI;
        return switch (poStatus) {
            case 1 -> DRAFT;
            case 2 -> SUBMITTED;
            case 3 -> APPROVED;
            case 4 -> REJECTED;
            case 5 -> COMPLETED;
            case 6 -> CANCELLED;
            default -> ANOMALI;
        };
    }
}
