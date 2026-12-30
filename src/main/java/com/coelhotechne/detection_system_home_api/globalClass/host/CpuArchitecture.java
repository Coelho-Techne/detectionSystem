package com.coelhotechne.detection_system_home_api.globalClass.host;

import java.util.Locale;

public enum CpuArchitecture {
    X86_64,
    X86,
    ARM64,
    ARM32,
    RISCV64,
    PPC64LE,
    S390X,
    MIPS,
    OTHER,
    UNKNOWN;

    public static CpuArchitecture detect(String arch){
        if (arch == null || arch.isBlank()){
            return UNKNOWN;
        }

        String s = arch.trim().toLowerCase(Locale.ROOT).replace(' ','_');
        return switch (s){
            case "x86_64", "amd64", "x64", "em64t", "intel64", "x86-64" -> X86_64;
            case "x86", "i386", "i486", "i586", "i686", "ia32" -> X86;
            case "aarch64", "arm64", "armv8", "armv8l", "arm64e" -> ARM64;
            case "arm", "armv6", "armv6l", "armv7", "armv7l", "armhf", "armel", "arm32" -> ARM32;
            case "riscv64", "riscv" -> RISCV64;
            case "ppc64le", "ppc64el", "powerpc64le" -> PPC64LE;
            case "s390x" -> S390X;
            case "mips", "mipsel", "mips64", "mips64el" -> MIPS;
            default -> fromDescription(s);
        };
    }

    private static CpuArchitecture fromDescription(String s){
        boolean is64 = s.contains("64");
        if (s.contains("arm")){
            return is64 ? ARM64 : ARM32;
        }
        if (is64 && (s.contains("bit") || s.contains("x86"))){
            return X86_64;
        }
        if (s.contains("32_bit")|| s.contains("32-bit")|| s.contains("32_bits")){
            return X86;
        }
        return OTHER;
    }
}
