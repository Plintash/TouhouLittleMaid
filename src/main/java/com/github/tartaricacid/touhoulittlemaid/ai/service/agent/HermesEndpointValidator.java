package com.github.tartaricacid.touhoulittlemaid.ai.service.agent;

import java.net.URI;
import java.util.Locale;

public final class HermesEndpointValidator {
    private HermesEndpointValidator() {
    }

    public static boolean isLoopbackHttpEndpoint(URI url) {
        String scheme = url.getScheme();
        if (!"http".equalsIgnoreCase(scheme)) {
            return false;
        }
        if (url.getUserInfo() != null) {
            return false;
        }
        return isLoopbackHost(url.getHost());
    }

    private static boolean isLoopbackHost(String host) {
        if (host == null || host.isBlank()) {
            return false;
        }
        String normalized = host.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            normalized = normalized.substring(1, normalized.length() - 1);
        }
        return "localhost".equals(normalized)
                || "::1".equals(normalized)
                || "0:0:0:0:0:0:0:1".equals(normalized)
                || isIpv4LoopbackLiteral(normalized);
    }

    private static boolean isIpv4LoopbackLiteral(String host) {
        String[] octets = host.split("\\.", -1);
        if (octets.length != 4) {
            return false;
        }
        for (String octet : octets) {
            if (octet.isEmpty()) {
                return false;
            }
            for (int i = 0; i < octet.length(); i++) {
                if (!Character.isDigit(octet.charAt(i))) {
                    return false;
                }
            }
            int value;
            try {
                value = Integer.parseInt(octet);
            } catch (NumberFormatException exception) {
                return false;
            }
            if (value < 0 || value > 255) {
                return false;
            }
        }
        return Integer.parseInt(octets[0]) == 127;
    }
}
