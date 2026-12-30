package com.coelhotechne.detection_system_home_api.globalClass.host;

import java.net.InetAddress;

public record RuntimeHost(
        String hostname,
        OsFamily osFamily,
        String osName,
        String osVersion,
        CpuArchitecture architecture,
        int cpuCores,
        long maxMemoryMb,
        String javaVersion
) {
    public static RuntimeHost current(){
        String osName = System.getProperty("os.name");
        return new RuntimeHost(
                localHostName(),
                OsFamily.detect(osName),
                osName,
                System.getProperty("os.version"),
                CpuArchitecture.detect(System.getProperty("os.arch")),
                Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory() / (1024 * 1024),
                System.getProperty("java.version"));
    }

    static String localHostName(){
        try {
            return InetAddress.getLocalHost().getHostName();
        }catch (Exception ex){
            return "unknown";
        }
    }
}
