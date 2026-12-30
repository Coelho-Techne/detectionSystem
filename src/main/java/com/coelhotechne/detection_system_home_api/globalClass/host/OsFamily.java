package com.coelhotechne.detection_system_home_api.globalClass.host;

import java.util.Locale;
import java.util.regex.Pattern;

public enum OsFamily {
    WINDOWS,
    LINUX,
    MACOS,
    ANDROID,
    IOS,
    FREEBSD,
    OPENBSD,
    NETBSD,
    SOLARIS,
    AIX,
    RTOS,
    IMUNOLOGICUS,
    OTHER,
    UNKNOWN;

    private static final Pattern IOS_WORD = Pattern.compile("\\bios\\b");
    private static final Pattern MAC_WORD = Pattern.compile("\\bmac(os)?\\b");
    private static final Pattern AIX_WORD = Pattern.compile("\\baix\\b");

    public static OsFamily detect(String osName){
        if (osName == null || osName.isBlank()){
            return UNKNOWN;
        }

        String s = osName.trim().toLowerCase(Locale.ROOT);
        if (s.contains("android")) return ANDROID;
        if (IOS_WORD.matcher(s).find() || s.contains("ipados") || s.contains("iphone")) return IOS;
        if (s.startsWith("win") || s.contains("windows") || s.startsWith("mingw") || s.startsWith("msys")
                || s.startsWith("cygwin")) return WINDOWS;
        if (MAC_WORD.matcher(s).find() || s.contains("darwin") || s.contains("os x")) return MACOS;
        if (s.contains("freebsd")) return FREEBSD;
        if (s.contains("openbsd")) return OPENBSD;
        if (s.contains("netbsd")) return NETBSD;
        if (s.contains("sunos") || s.contains("solaris") || s.contains("illumos")) return SOLARIS;
        if (AIX_WORD.matcher(s).find()) return AIX;
        if (s.contains("rtos") || s.contains("zephyr") || s.contains("vxworks") || s.contains("qnx")
                || s.contains("nuttx")) return RTOS;
        if (s.contains("linux") || s.contains("ubuntu") || s.contains("debian") || s.contains("fedora")
                || s.contains("centos") || s.contains("red hat") || s.contains("rhel") || s.contains("alpine")
                || s.contains("raspbian") || s.contains("suse")
                || s.contains("rocky") || s.contains("alma") || s.contains("amazon linux") || s.contains("openwrt")) {
            return LINUX;
        }
        return OTHER;

    }
}
