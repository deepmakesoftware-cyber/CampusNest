package com.campusnest.common;

import java.time.LocalDate;
import java.time.ZoneId;

/** Calendar dates are Indian dates: "today" for a student in Mumbai, whatever the server's time zone. */
public final class Dates {

    public static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private Dates() {
    }

    public static LocalDate today() {
        return LocalDate.now(INDIA);
    }
}
