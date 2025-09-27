import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
    private static List<String> getActiveConnections() {
        List<String> connections = new ArrayList<>();
        try {
            Process proc = Runtime.getRuntime().exec(new String[]{"sh", "-c", "netstat -tunp 2>/dev/null | grep ESTABLISHED"});
            BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                connections.add(line);
            }
            proc.waitFor();
        } catch (Exception e) {
            connections.add("Error running netstat: " + e.getMessage());
        }
        return connections;
    }
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import java.io.BufferedReader;
import java.io.FileReader;

public class NetworkMonitor {
    private static Map<String, long[]> getInterfaceStats() {
        Map<String, long[]> stats = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/net/dev"))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.contains(":")) {
                    String[] parts = line.split(":");
                    String iface = parts[0].trim();
                    String[] data = parts[1].trim().split("\\s+");
                    long rxBytes = Long.parseLong(data[0]);
                    long txBytes = Long.parseLong(data[8]);
                    stats.put(iface, new long[]{rxBytes, txBytes});
                }
            }
        } catch (Exception e) {
            System.err.println("Error reading /proc/net/dev: " + e.getMessage());
        }
        return stats;
    }

    public static void main(String[] args) {
        final int interval = 1000; // ms
        Map<String, long[]> prevStats = getInterfaceStats();
        while (true) {
            try {
                Thread.sleep(interval);
            } catch (InterruptedException e) {
                break;
            }
            Map<String, long[]> currStats = getInterfaceStats();
            System.out.print("\033[H\033[2J"); // Clear terminal
            System.out.flush();
            System.out.println("Network Monitor (refresh: " + (interval/1000) + "s)");
            System.out.println("--------------------------------------------------");
            try {
                for (NetworkInterface netIf : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                    String name = netIf.getName();
                    System.out.println("Interface: " + name);
                    System.out.println("  Display Name: " + netIf.getDisplayName());
                    System.out.println("  Up: " + netIf.isUp());
                    System.out.println("  Loopback: " + netIf.isLoopback());
                    System.out.println("  Virtual: " + netIf.isVirtual());
                    System.out.println("  MTU: " + netIf.getMTU());
                    long[] prev = prevStats.getOrDefault(name, new long[]{0,0});
                    long[] curr = currStats.getOrDefault(name, new long[]{0,0});
                    long rxRate = curr[0] - prev[0];
                    long txRate = curr[1] - prev[1];
                    System.out.printf("  RX: %d bytes/s, TX: %d bytes/s\n", rxRate, txRate);
                    System.out.println();
                }
            } catch (SocketException e) {
                System.err.println("Error retrieving network interfaces: " + e.getMessage());
            }
            System.out.println("Active Network Connections (ESTABLISHED):");
            System.out.println("Proto  Local Address          Foreign Address        State       PID/Program name");
            List<String> conns = getActiveConnections();
            if (conns.isEmpty()) {
                System.out.println("  (none)");
            } else {
                for (String conn : conns) {
                    System.out.println(conn);
                }
            }
            System.out.println();
            prevStats = currStats;
        }
    }
}
