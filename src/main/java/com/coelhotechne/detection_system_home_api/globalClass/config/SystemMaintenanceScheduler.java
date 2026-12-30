package com.coelhotechne.detection_system_home_api.globalClass.config;

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SystemMaintenanceScheduler {

    @Scheduled(fixedDelay = 60000)
    @SchedulerLock(name = "systemMaintenance"
    ,lockAtLeastFor = "5m",
    lockAtMostFor = "10m")
    public void executeMaintenance(){
        System.out.println("Performing system maintenance");
    }
}
