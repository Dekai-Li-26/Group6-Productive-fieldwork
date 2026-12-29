package com.lidekai.smartpool.common;

/**
 * 项目公共常量。业务模块请使用这里的值，避免拼写不一致。
 */
public final class Constants {

    private Constants() {
    }

    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";

    public static final String SLOT_MORNING = "MORNING";
    public static final String SLOT_AFTERNOON = "AFTERNOON";
    public static final String SLOT_EVENING = "EVENING";

    public static final String BOOKING_STATUS_BOOKED = "BOOKED";
    public static final String BOOKING_STATUS_CANCELLED = "CANCELLED";

    public static final String STAFF_TYPE_COACH = "COACH";
    public static final String STAFF_TYPE_LIFEGUARD = "LIFEGUARD";

    public static final String CLEANING_STATUS_PENDING = "PENDING";
    public static final String CLEANING_STATUS_DONE = "DONE";
}
