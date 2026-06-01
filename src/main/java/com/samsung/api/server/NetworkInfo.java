package com.samsung.api.server;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class NetworkInfo {
    /** Запрет создания экземпляров. */
    private NetworkInfo() {
    }

    /** Собирает локальные IPv4-адреса активных не-loopback интерфейсов. */
    static List<String> localIpv4Addresses() {
        List<String> out = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        out.add(addr.getHostAddress());
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Печатает в консоль URL для localhost, эмулятора Android и физических устройств. */
    static void printStartupUrls(int port) {
        System.out.println("LibBookServer listening on http://127.0.0.1:" + port);
        System.out.println("Health check: http://127.0.0.1:" + port + "/health");
        System.out.println("Android emulator (LibBook): http://10.0.2.2:" + port);
        List<String> ips = localIpv4Addresses();
        if (ips.isEmpty()) {
            System.out.println("Physical device: set api_base_url to http://<PC-LAN-IP>:" + port);
        } else {
            for (String ip : ips) {
                System.out.println("Physical device (LibBook): http://" + ip + ":" + port);
            }
        }
    }
}
