package com.buddyapps.iplay.sync;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

public class NetUtil {

    private static boolean isCellularOrVirtual(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.US);
        return n.contains("rmnet") || n.contains("ccmni") || n.contains("clat")
                || n.startsWith("v4-") || n.contains("tun") || n.contains("dummy")
                || n.contains("tailscale") || n.contains("wg") || n.contains("ppp")
                || n.contains("docker") || n.contains("veth");
    }

    /**
     * Best-effort: bind a TCP socket to the active Wi-Fi Network so Android phones with
     * 4G/5G Mobile Data ON + Hotspot/Wi-Fi ("No Internet") route LAN packets properly.
     */
    public static void bindSocketToWifi(Context ctx, Socket s, String targetIp) {
        if (s == null || Build.VERSION.SDK_INT < 23) return;
        try {
            // Only force-bind for private LAN IPs
            if (!isPrivateLanIp(targetIp)) return;
            ConnectivityManager cm = (ConnectivityManager) ctx.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;
            for (Network net : cm.getAllNetworks()) {
                NetworkCapabilities nc = cm.getNetworkCapabilities(net);
                if (nc == null || !nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue;
                LinkProperties lp = cm.getLinkProperties(net);
                if (lp == null) continue;
                for (LinkAddress la : lp.getLinkAddresses()) {
                    InetAddress a = la.getAddress();
                    if (a instanceof Inet4Address && isPrivateLanIp(a.getHostAddress())) {
                        // Prefer matching /24 or /16 subnet
                        String local = a.getHostAddress();
                        if (local != null && sameSubnetPrefix(local, targetIp)) {
                            net.bindSocket(s);
                            return;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private static boolean sameSubnetPrefix(String a, String b) {
        if (a == null || b == null) return false;
        int i1 = a.indexOf('.');
        int i2 = b.indexOf('.');
        if (i1 <= 0 || i2 <= 0) return false;
        if (!a.substring(0, i1).equals(b.substring(0, i2))) return false;
        int j1 = a.indexOf('.', i1 + 1);
        int j2 = b.indexOf('.', i2 + 1);
        if (j1 <= 0 || j2 <= 0) return false;
        return a.substring(0, j1).equals(b.substring(0, j2));
    }

    private static boolean isPrivateLanIp(String ip) {
        if (ip == null) return false;
        if (ip.startsWith("192.168.")) return true;
        if (ip.startsWith("10.")) return true;
        if (ip.startsWith("172.")) {
            String[] parts = ip.split("\\.");
            if (parts.length >= 2) {
                try {
                    int s = Integer.parseInt(parts[1]);
                    return s >= 16 && s <= 31;
                } catch (Exception ignored) {}
            }
        }
        return false;
    }

    public static List<String> getLocalIpv4s() {
        List<String> ips = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
            if (en != null) {
                for (NetworkInterface ni : Collections.list(en)) {
                    try {
                        if (!ni.isUp() || ni.isLoopback() || isCellularOrVirtual(ni.getName())) continue;
                        Enumeration<InetAddress> addrs = ni.getInetAddresses();
                        while (addrs.hasMoreElements()) {
                            InetAddress a = addrs.nextElement();
                            if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                                String ip = a.getHostAddress();
                                if (ip != null && !ip.startsWith("169.254.") && isPrivateLanIp(ip) && !ips.contains(ip)) {
                                    ips.add(ip);
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}

        Collections.sort(ips, new Comparator<String>() {
            @Override public int compare(String a, String b) { return score(a) - score(b); }
        });
        return ips;
    }

    private static int score(String ip) {
        if (ip.startsWith("192.168.")) {
            if (ip.endsWith(".1") || ip.endsWith(".43.1")) return 0;
            return 1;
        }
        if (ip.startsWith("10.")) return 2;
        if (ip.startsWith("172.")) return 3;
        return 4;
    }

    public static String getPrimaryIp(Context ctx) {
        // Prefer Portable Hotspot (ap0 / swlan0 / softap) or wlan0 via ConnectivityManager
        try {
            Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
            String apIp = null;
            String wlanIp = null;
            while (en != null && en.hasMoreElements()) {
                NetworkInterface ni = en.nextElement();
                if (!ni.isUp() || ni.isLoopback() || isCellularOrVirtual(ni.getName())) continue;
                String n = ni.getName() != null ? ni.getName().toLowerCase(Locale.US) : "";
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (!(a instanceof Inet4Address) || a.isLoopbackAddress()) continue;
                    String ip = a.getHostAddress();
                    if (!isPrivateLanIp(ip)) continue;
                    if (n.contains("ap") || n.contains("swlan") || n.contains("softap") || n.contains("p2p")) {
                        if (apIp == null) apIp = ip;
                    } else if (n.contains("wlan")) {
                        if (wlanIp == null) wlanIp = ip;
                    }
                }
            }
            if (apIp != null) return apIp;
            if (wlanIp != null) return wlanIp;
        } catch (Exception ignored) {}

        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null && Build.VERSION.SDK_INT >= 23) {
                for (Network net : cm.getAllNetworks()) {
                    NetworkCapabilities nc = cm.getNetworkCapabilities(net);
                    if (nc == null || !nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue;
                    LinkProperties lp = cm.getLinkProperties(net);
                    if (lp == null) continue;
                    for (LinkAddress la : lp.getLinkAddresses()) {
                        InetAddress a = la.getAddress();
                        if (a instanceof Inet4Address && !a.isLoopbackAddress() && isPrivateLanIp(a.getHostAddress())) {
                            return a.getHostAddress();
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        List<String> ips = getLocalIpv4s();
        if (!ips.isEmpty()) return ips.get(0);
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                WifiInfo wi = wm.getConnectionInfo();
                int ip = wi.getIpAddress();
                if (ip != 0) {
                    String s = (ip & 0xff) + "." + ((ip >> 8) & 0xff) + "." + ((ip >> 16) & 0xff) + "." + ((ip >> 24) & 0xff);
                    if (isPrivateLanIp(s)) return s;
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    public static List<InetAddress> getBroadcastTargets(Context ctx) {
        List<InetAddress> list = new ArrayList<>();
        try {
            list.add(InetAddress.getByName("255.255.255.255"));
        } catch (Exception ignored) {}
        try {
            Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
            if (en != null) {
                for (NetworkInterface ni : Collections.list(en)) {
                    try {
                        if (!ni.isUp() || ni.isLoopback() || isCellularOrVirtual(ni.getName())) continue;
                        for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                            InetAddress b = ia.getBroadcast();
                            if (b != null && !list.contains(b)) list.add(b);
                        }
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static String getDeviceName(Context ctx) {
        String saved = ctx.getSharedPreferences("iplay_sync_prefs", Context.MODE_PRIVATE).getString("device_name", "");
        if (saved != null && !saved.trim().isEmpty()) return saved.trim();
        String model = Build.MODEL;
        String man = Build.MANUFACTURER;
        if (model == null || model.isEmpty()) model = "iPlay Phone";
        if (man != null && model.toLowerCase(Locale.US).startsWith(man.toLowerCase(Locale.US))) return model;
        return (man != null ? capitalize(man) + " " : "") + model;
    }

    private static String capitalize(String s) {
        if (s.length() == 0) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
