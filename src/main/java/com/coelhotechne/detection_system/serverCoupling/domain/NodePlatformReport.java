package com.coelhotechne.detection_system.serverCoupling.domain;

import com.coelhotechne.detection_system.globalClass.host.CpuArchitecture;
import com.coelhotechne.detection_system.globalClass.host.OsFamily;

import java.time.LocalDate;

public record NodePlatformReport(
        String hostname,
        String machineId,
        String bootId,
        OsFamily osFamily,
        String osName,
        String osVersion,
        String kernel,
        CpuArchitecture architecture,
        Integer cpuCores,
        Long memoryMb,
        String hardwareVendor,
        String hardwareModel,
        String firmwareVersion,
        LocalDate firmwareDate,
        String agentVersion,
        String timeZone
){
}
