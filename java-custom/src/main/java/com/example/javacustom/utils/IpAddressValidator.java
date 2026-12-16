package com.example.javacustom.utils;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

public final class IpAddressValidator {

    private static final Pattern IPV6_CHARACTERS = Pattern.compile("[0-9a-fA-F:.]+");

    private IpAddressValidator() {
    }

    public static boolean isValid(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        if (value.indexOf(':') >= 0) {
            if (!IPV6_CHARACTERS.matcher(value).matches()) {
                return false;
            }
            try {
                return InetAddress.getByName(value).getAddress().length == 16;
            } catch (UnknownHostException e) {
                return false;
            }
        }

        String[] parts = value.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || !part.matches("\\d{1,3}")
                    || (part.length() > 1 && part.startsWith("0"))) {
                return false;
            }
            if (Integer.parseInt(part) > 255) {
                return false;
            }
        }
        return true;
    }
}
