package com.coelhotechne.detection_system_home_api.serverCoupling.api.dto;

import com.coelhotechne.detection_system_home_api.globalClass.host.CpuArchitecture;
import com.coelhotechne.detection_system_home_api.globalClass.host.OsFamily;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.NodePlatformReport;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;

public record NodeHeartbeatRequest(
        @Size(max = 255)
        String hostname,
        @Size(max = 128)
        String machineId,
        @Size(max = 128)
        String bootId,
        @Size(max = 40)
        String osFamily,
        @Size(max = 100)
        String osName,
        @Size(max = 100)
        String osVersion,
        @Size(max = 150)
        String kernel,
        @Size(max = 40) String architecture,
        @PositiveOrZero @Max(4096)
        Integer cpuCores,
        @PositiveOrZero
        Long memoryMb,
        @Size(max = 100)
        String hardwareVendor,
        @Size(max = 100)
        String hardwareModel,
        @Size(max = 100)
        String firmwareVersion,
        @PastOrPresent
        LocalDate firmwareDate,
        @Size(max = 50)
        String agentVersion,
        @Size(max = 64)
        String timeZone,
        Instant nodeTime
) {
    public NodePlatformReport toReport(){
        return new NodePlatformReport(
                hostname,
                machineId,
                bootId,
                family(),
                osName,
                osVersion,
                kernel,
                CpuArchitecture.detect(architecture),
                cpuCores,
                memoryMb,
                hardwareVendor,
                hardwareModel,
                firmwareVersion,
                firmwareDate,
                agentVersion,
                timeZone
        );
    }

    private OsFamily family(){
        if (osFamily == null || osFamily.isBlank()){
            return OsFamily.detect(osName);
        }
        try {
          return OsFamily.valueOf(osFamily.trim().toUpperCase(Locale.ROOT));
        }catch (IllegalArgumentException notAnEnumName){
            return OsFamily.detect(osFamily);
        }
    }
}
