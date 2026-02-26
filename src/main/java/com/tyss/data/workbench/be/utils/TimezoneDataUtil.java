package com.tyss.data.workbench.be.utils;


import com.tyss.data.workbench.be.data.model.dto.TimezoneDTO;

import java.util.ArrayList;
import java.util.List;

public class TimezoneDataUtil {

    private TimezoneDataUtil() {
        // Utility class
    }

    public static List<TimezoneDTO> getTimezones() {
        List<TimezoneDTO> list = new ArrayList<>();

        list.add(new TimezoneDTO("(UTC-12:00) International Date Line West - Baker Island (United States)", "Etc/GMT+12"));
        list.add(new TimezoneDTO("(UTC-11:00) Coordinated Universal Time", "Etc/GMT+11"));
        list.add(new TimezoneDTO("(UTC-10:00) USA - Hawaii", "Pacific/Honolulu"));
        list.add(new TimezoneDTO("(UTC-09:00) USA - Alaska", "America/Anchorage"));
        list.add(new TimezoneDTO("(UTC-08:00) Mexico - Baja California", "America/Santa_Isabel"));
        list.add(new TimezoneDTO("(UTC-06:00) Guatemala - Central America", "America/Guatemala"));
        list.add(new TimezoneDTO("(UTC-06:00) Mexico - Chihuahua, La Paz, Mazatlan", "America/Chihuahua"));
        list.add(new TimezoneDTO("(UTC-05:00) Colombia - Bogota", "America/Bogota"));
        list.add(new TimezoneDTO("(UTC-05:00) Peru - Lima", "America/Lima"));
        list.add(new TimezoneDTO("(UTC-05:00) Ecuador - Quito", "America/Guayaquil"));
        list.add(new TimezoneDTO("(UTC-04:00) Venezuela - Caracas", "America/Caracas"));
        list.add(new TimezoneDTO("(UTC-04:00) Canada - Atlantic Time", "America/Halifax"));
        list.add(new TimezoneDTO("(UTC-03:30) Canada - Newfoundland", "America/St_Johns"));
        list.add(new TimezoneDTO("(UTC-03:00) Chile - Santiago", "America/Santiago"));
        list.add(new TimezoneDTO("UTC-02:00) Greenland - Greenland", "America/Godthab"));
        list.add(new TimezoneDTO("(UTC-02:00) Coordinated Universal Time", "Etc/GMT+2"));
        list.add(new TimezoneDTO("(UTC-01:00) Portugal - Azores", "Atlantic/Azores"));
        list.add(new TimezoneDTO("(UTC+00:00) Morocco - Casablanca", "Africa/Casablanca"));
        list.add(new TimezoneDTO("(UTC+00:00) UK - London", "Europe/London"));
        list.add(new TimezoneDTO("(UTC+01:00) France - Paris", "Europe/Paris"));
        list.add(new TimezoneDTO("(UTC+01:00) Spain - Madrid", "Europe/Madrid"));
        list.add(new TimezoneDTO("(UTC+01:00) Denmark - Copenhagen", "Europe/Copenhagen"));
        list.add(new TimezoneDTO("(UTC+01:00) Belgium - Brussels", "Europe/Brussels"));
        list.add(new TimezoneDTO("(UTC+01:00) Germany - Berlin", "Europe/Berlin"));
        list.add(new TimezoneDTO("(UTC+01:00) Italy - Rome", "Europe/Rome"));
        list.add(new TimezoneDTO("(UTC+02:00) Romania - Bucharest", "Europe/Bucharest"));
        list.add(new TimezoneDTO("(UTC+02:00) Greece - Athens", "Europe/Athens"));
        list.add(new TimezoneDTO("(UTC+03:00) Kenya - Nairobi", "Africa/Nairobi"));
        list.add(new TimezoneDTO("(UTC+03:00) Russia - Moscow, St. Petersburg, Volgograd", "Europe/Moscow"));
        list.add(new TimezoneDTO("(UTC+03:00) Turkey - Istanbul", "Europe/Istanbul"));
        list.add(new TimezoneDTO("(UTC+03:30) Iran - Tehran", "Asia/Tehran"));
        list.add(new TimezoneDTO("(UTC+04:00) UAE - Abu Dhabi", "Asia/Dubai"));
        list.add(new TimezoneDTO("(UTC+04:00) Oman - Muscat", "Asia/Muscat"));
        list.add(new TimezoneDTO("(UTC+04:00) Russia - Astrakhan, Ulyanovsk", "Europe/Astrakhan"));
        list.add(new TimezoneDTO("(UTC+04:00) Azerbaijan - Baku", "Asia/Baku"));
        list.add(new TimezoneDTO("(UTC+04:00) Russia - Izhevsk, Samara", "Europe/Samara"));
        list.add(new TimezoneDTO("(UTC+04:00) Mauritius - Port Louis", "Indian/Mauritius"));
        list.add(new TimezoneDTO("(UTC+04:00) Russia - Saratov", "Europe/Saratov"));
        list.add(new TimezoneDTO("(UTC+04:00) Georgia - Tbilisi", "Asia/Tbilisi"));
        list.add(new TimezoneDTO("(UTC+04:00) Armenia - Yerevan", "Asia/Yerevan"));
        list.add(new TimezoneDTO("(UTC+04:30) Afghanistan - Kabul", "Asia/Kabul"));
        list.add(new TimezoneDTO("(UTC+05:00) Uzbekistan - Tashkent", "Asia/Tashkent"));
        list.add(new TimezoneDTO("(UTC+05:00) Pakistan - Islamabad, Karachi", "Asia/Karachi"));
        list.add(new TimezoneDTO("(UTC+05:30) Sri Lanka - Sri Jayewardenepura Kotte", "Asia/Colombo"));
        list.add(new TimezoneDTO("(UTC+05:30) India - Chennai, Kolkata, Mumbai, New Delhi", "Asia/Kolkata"));
        list.add(new TimezoneDTO("(UTC+05:45) Nepal - Kathmandu", "Asia/Kathmandu"));
        list.add(new TimezoneDTO("(UTC+06:00) Kazakhstan - Astana", "Asia/Almaty"));
        list.add(new TimezoneDTO("(UTC+06:30) Myanmar - Yangon", "Asia/Yangon"));
        list.add(new TimezoneDTO("(UTC+07:00) Russia - Krasnoyarsk", "Asia/Krasnoyarsk"));
        list.add(new TimezoneDTO("(UTC+07:00) Russia - Novosibirsk", "Asia/Novosibirsk"));
        list.add(new TimezoneDTO("(UTC+07:00) Thailand - Bangkok", "Asia/Bangkok"));
        list.add(new TimezoneDTO("(UTC+08:00) Russia - Irkutsk", "Asia/Irkutsk"));
        list.add(new TimezoneDTO("(UTC+08:00) Australia - Perth", "Australia/Perth"));
        list.add(new TimezoneDTO("(UTC+08:00) Singapore - Singapore", "Asia/Singapore"));
        list.add(new TimezoneDTO("(UTC+10:00) Russia - Vladivostok", "Asia/Vladivostok"));
        list.add(new TimezoneDTO("(UTC+10:00) Australia - Brisbane", "Australia/Brisbane"));
        list.add(new TimezoneDTO("(UTC+10:30) Australia - Adelaide", "Australia/Adelaide"));
        list.add(new TimezoneDTO("(UTC+11:00) Australia - Hobart", "Australia/Hobart"));
        list.add(new TimezoneDTO("(UTC+11:00) Australia - Sydney, Melbourne", "Australia/Sydney"));
        list.add(new TimezoneDTO("(UTC+12:00) Coordinated Universal Time", "Etc/GMT-12"));
        list.add(new TimezoneDTO("(UTC+13:00) Samoa - Samoa", "Pacific/Apia"));

        return list;
    }
}
