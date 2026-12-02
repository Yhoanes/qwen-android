package com.qw.ide.net;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * All visible DNS servers (active network first, then every other), IPv4
 * ordered before IPv6 and de-duplicated. Scoped IPv6 addresses are dropped.
 * Falls back to 1.1.1.1 / 8.8.8.8 when nothing is visible.
 */
public final class DnsCollector {

    private static final String TAG = "DnsCollector";

    private DnsCollector() {
    }

    public static List<String> collectDnsServers(Context context) {
        List<String> ipv4 = new ArrayList<>();
        List<String> ipv6 = new ArrayList<>();
        try {
            ConnectivityManager cm =
                    (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                if (active != null) {
                    addDns(ipv4, ipv6, cm.getLinkProperties(active));
                }
                for (Network network : cm.getAllNetworks()) {
                    addDns(ipv4, ipv6, cm.getLinkProperties(network));
                }
            }
        } catch (SecurityException e) {
            Log.w(TAG, "ACCESS_NETWORK_STATE missing; using fallback DNS", e);
        } catch (Exception e) {
            Log.w(TAG, "DNS discovery failed", e);
        }
        List<String> servers = new ArrayList<>(ipv4.size() + ipv6.size());
        servers.addAll(ipv4);
        servers.addAll(ipv6);
        if (servers.isEmpty()) {
            servers.add("1.1.1.1");
            servers.add("8.8.8.8");
        }
        return servers;
    }

    private static void addDns(List<String> ipv4, List<String> ipv6, LinkProperties link) {
        if (link == null) {
            return;
        }
        for (InetAddress addr : link.getDnsServers()) {
            if (addr == null) {
                continue;
            }
            String ip = addr.getHostAddress();
            if (ip == null || ip.isEmpty() || ip.indexOf('%') >= 0) {
                continue;
            }
            if (addr instanceof Inet4Address) {
                if (!ipv4.contains(ip)) {
                    ipv4.add(ip);
                }
            } else if (addr instanceof Inet6Address) {
                if (!ipv6.contains(ip)) {
                    ipv6.add(ip);
                }
            }
        }
    }

    /**
     * Builds a Node.js {@code os.networkInterfaces()}-compatible JSON object using
     * Android's ConnectivityManager LinkProperties (avoids SELinux EACCES on netlink RTM_GETLINK).
     */
    public static String collectNetworkInterfacesJson(Context context) {
        Map<String, JSONArray> ifaces = new LinkedHashMap<>();
        try {
            JSONArray lo = new JSONArray();
            lo.put(makeIfaceEntry("127.0.0.1", "255.0.0.0", "IPv4", "127.0.0.1/8", true, null));
            lo.put(makeIfaceEntry("::1", "ffff:ffff:ffff:ffff:ffff:ffff:ffff:ffff", "IPv6", "::1/128", true, 0));
            ifaces.put("lo", lo);

            ConnectivityManager cm =
                    (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network active = cm.getActiveNetwork();
                if (active != null) {
                    addLinkAddresses(ifaces, cm.getLinkProperties(active));
                }
                for (Network network : cm.getAllNetworks()) {
                    addLinkAddresses(ifaces, cm.getLinkProperties(network));
                }
            }
            JSONObject root = new JSONObject();
            for (Map.Entry<String, JSONArray> e : ifaces.entrySet()) {
                root.put(e.getKey(), e.getValue());
            }
            return root.toString();
        } catch (Throwable t) {
            Log.w(TAG, "interface discovery fallback: " + t.getMessage());
            return "{\"lo\":[{\"address\":\"127.0.0.1\",\"netmask\":\"255.0.0.0\",\"family\":\"IPv4\",\"mac\":\"00:00:00:00:00:00\",\"internal\":true,\"cidr\":\"127.0.0.1/8\"}]}";
        }
    }

    private static void addLinkAddresses(Map<String, JSONArray> ifaces, LinkProperties link) {
        if (link == null) {
            return;
        }
        String name = link.getInterfaceName();
        if (name == null || name.trim().isEmpty()) {
            name = "wlan0";
        }
        List<LinkAddress> addrs = link.getLinkAddresses();
        if (addrs == null || addrs.isEmpty()) {
            return;
        }
        JSONArray arr = ifaces.get(name);
        if (arr == null) {
            arr = new JSONArray();
            ifaces.put(name, arr);
        }
        for (LinkAddress la : addrs) {
            if (la == null || la.getAddress() == null) {
                continue;
            }
            InetAddress addr = la.getAddress();
            String ip = addr.getHostAddress();
            if (ip == null || ip.isEmpty()) {
                continue;
            }
            int pct = ip.indexOf('%');
            if (pct >= 0) {
                ip = ip.substring(0, pct);
            }
            boolean isLoopback = addr.isLoopbackAddress();
            int prefix = la.getPrefixLength();
            if (containsAddress(arr, ip)) {
                continue;
            }
            try {
                if (addr instanceof Inet4Address) {
                    int p = Math.max(0, Math.min(32, prefix));
                    String mask = ipv4Netmask(p);
                    arr.put(makeIfaceEntry(ip, mask, "IPv4", ip + "/" + p, isLoopback, null));
                } else if (addr instanceof Inet6Address) {
                    int p = Math.max(0, Math.min(128, prefix));
                    arr.put(makeIfaceEntry(ip, ipv6Netmask(p), "IPv6", ip + "/" + p, isLoopback, 0));
                }
            } catch (Throwable ignored) {
            }
        }
        if (arr.length() == 0) {
            ifaces.remove(name);
        }
    }

    private static boolean containsAddress(JSONArray arr, String ip) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.optJSONObject(i);
            if (obj != null && ip.equals(obj.optString("address"))) {
                return true;
            }
        }
        return false;
    }

    private static JSONObject makeIfaceEntry(String address, String netmask, String family,
                                             String cidr, boolean internal, Integer scopeId) throws Exception {
        JSONObject o = new JSONObject();
        o.put("address", address);
        o.put("netmask", netmask);
        o.put("family", family);
        o.put("mac", "00:00:00:00:00:00");
        o.put("internal", internal);
        o.put("cidr", cidr);
        if (scopeId != null) {
            o.put("scopeid", scopeId.intValue());
        }
        return o;
    }

    private static String ipv4Netmask(int prefix) {
        int mask = prefix == 0 ? 0 : (0xffffffff << (32 - prefix));
        return ((mask >>> 24) & 0xff) + "." + ((mask >>> 16) & 0xff) + "."
                + ((mask >>> 8) & 0xff) + "." + (mask & 0xff);
    }

    private static String ipv6Netmask(int prefix) {
        StringBuilder sb = new StringBuilder();
        int rem = prefix;
        for (int i = 0; i < 8; i++) {
            if (i > 0) sb.append(':');
            int bits = Math.max(0, Math.min(16, rem));
            rem -= bits;
            int seg = bits == 0 ? 0 : (0xffff << (16 - bits)) & 0xffff;
            sb.append(Integer.toHexString(seg));
        }
        return sb.toString();
    }
}
