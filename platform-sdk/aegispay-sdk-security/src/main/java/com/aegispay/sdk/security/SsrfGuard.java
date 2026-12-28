package com.aegispay.sdk.security;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Objects;

/**
 * Validates outbound webhook URLs against SSRF targets (loopback, RFC 1918 private networks,
 * cloud metadata link-local 169.254.0.0/16, CGNAT 100.64.0.0/10, multicast, and IPv4-mapped IPv6).
 */
public final class SsrfGuard {

    @FunctionalInterface
    public interface HostResolver {
        InetAddress[] resolve(String host) throws UnknownHostException;
    }

    private SsrfGuard() {}

    public static URI validateOutboundUrl(String rawUrl) {
        return validateOutboundUrl(rawUrl, false, InetAddress::getAllByName);
    }

    public static URI validateOutboundUrl(String rawUrl, boolean allowHttp, HostResolver resolver) {
        Objects.requireNonNull(resolver, "resolver must not be null");
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new SecurityException("Webhook URL must not be blank");
        }
        final URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException malformedUriException) {
            throw new SecurityException("Malformed webhook URL: " + malformedUriException.getMessage(), malformedUriException);
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) && !(allowHttp && "http".equals(scheme))) {
            throw new SecurityException("Outbound webhook URL must use HTTPS");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new SecurityException("Webhook URL must include a valid host");
        }
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(normalizedHost) || normalizedHost.endsWith(".localhost")
                || normalizedHost.endsWith(".local")) {
            throw new SecurityException("Blocked internal host: " + host);
        }
        final InetAddress[] addresses;
        try {
            addresses = resolver.resolve(host);
        } catch (UnknownHostException resolutionException) {
            throw new SecurityException("Unable to resolve webhook host: " + host, resolutionException);
        }
        if (addresses.length == 0) {
            throw new SecurityException("Webhook host resolved to zero addresses: " + host);
        }
        for (InetAddress address : addresses) {
            if (isBlockedAddress(address)) {
                throw new SecurityException("Blocked non-public webhook destination IP: " + address.getHostAddress());
            }
        }
        return uri;
    }

    static boolean isBlockedAddress(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()) {
            return true;
        }
        byte[] addressBytes = address.getAddress();
        if (addressBytes.length == 4) {
            int firstOctet = addressBytes[0] & 0xFF;
            int secondOctet = addressBytes[1] & 0xFF;
            // CGNAT 100.64.0.0/10
            if (firstOctet == 100 && secondOctet >= 64 && secondOctet <= 127) {
                return true;
            }
            // Explicit RFC 1918 & metadata safeguard
            if (firstOctet == 10 || (firstOctet == 172 && secondOctet >= 16 && secondOctet <= 31) || (firstOctet == 192 && secondOctet == 168)) {
                return true;
            }
            if (firstOctet == 169 && secondOctet == 254) {
                return true;
            }
        } else if (addressBytes.length == 16) {
            // Unique Local IPv6 fc00::/7
            int firstByte = addressBytes[0] & 0xFF;
            if ((firstByte & 0xFE) == 0xFC) {
                return true;
            }
            // IPv4-mapped IPv6 ::ffff:a.b.c.d
            boolean isIpv4Mapped = true;
            for (int i = 0; i < 10; i++) {
                if (addressBytes[i] != 0) {
                    isIpv4Mapped = false;
                    break;
                }
            }
            if (isIpv4Mapped && (addressBytes[10] & 0xFF) == 0xFF && (addressBytes[11] & 0xFF) == 0xFF) {
                try {
                    InetAddress ipv4Address = InetAddress.getByAddress(
                            new byte[]{addressBytes[12], addressBytes[13], addressBytes[14], addressBytes[15]});
                    return isBlockedAddress(ipv4Address);
                } catch (UnknownHostException invalidAddressException) {
                    return true;
                }
            }
        }
        return false;
    }
}
