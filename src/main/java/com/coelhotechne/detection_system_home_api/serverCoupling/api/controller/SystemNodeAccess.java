package com.coelhotechne.detection_system_home_api.serverCoupling.api.controller;

 final class SystemNodeAccess {
     static final String NODE = "hasAuthority('SYSTEM_NODE')";
     static final String READ_EDIT = "hasAnyRole('ADMIN','TECHNICIAN')";
     static final String ONLY_ADM = "hasRole('ADMIN')";

     static final String READ_AGENT = READ_EDIT + " and @agentGuard.check('DEVICE_READ')";
     static final String EDIT_AGENT = READ_EDIT + " and @agentGuard.check('DEVICE_UPDATE')";
     static final String CONTROLLER = "hasAuthority('NODE_ROLE_DRONE_CONTROLLER')";

     private SystemNodeAccess(){}
}
