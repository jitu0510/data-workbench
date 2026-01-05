package com.tyss.data.workbench.be.utils;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

public class CommonUtils {


    public static String getCurrentTime(){
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z");
        var date = ZonedDateTime.now(ZoneId.of("Asia/Kolkata"));
        return (date.format(dtf));
    }

}
