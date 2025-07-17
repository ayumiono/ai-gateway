package com.mysteel.ai.gateway.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StringUtils {

    public static boolean matchStatus(int status, String[] patterns) {
        for (String pattern : patterns) {
            Matcher matcher = Pattern.compile(pattern).matcher(String.valueOf(status));
            if (matcher.find()) {
                return true;
            }
        }
        return false;
    }
    
}
