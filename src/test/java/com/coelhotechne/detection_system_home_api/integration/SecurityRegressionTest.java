package com.coelhotechne.detection_system_home_api.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "app.bootstrap.admin-email=admin@security.local",
        "app.bootstrap.admin-password=admin-password-security"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityRegressionTest {

    @Autowired
    MockMvc mvc;

    private String adminToken;

    @BeforeEach
    void login()throws Exception{
        adminToken = JsonPath.read(mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@security.local\",\"password\":\"admin-password-security\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(),"$.token");
    }

    @Test
    void sensorCommandDoesNotFailWithLazyZone()throws Exception{
        String zoneId = createZone();
        String sensorId = JsonPath.read(mvc.perform(auth(post("/api/v1/sensor"),adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"cmd%s","sensor_niche":"ENVIRONMENT","data_description":"sala","zone_uuid":"%s",
                                 "installation":{"installed_by":"tec","installation_status":"ACTIVE"}}
                   """.formatted(suffix().substring(0,6),zoneId))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(),"$.uuid");

        mvc.perform(auth(post("/api/v1/sensor/{id}/commands/{cmd}",sensorId,"READ_NOW"),adminToken))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void passwordAboveBcryptLimitIsRejectedWith400() throws Exception{
        String longPassword = "a".repeat(100);
        mvc.perform(auth(post("/api/v1/user"),adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"long%s@security.local","password":"%s","role":"HOME_USER","full_name":"Long"}
                        """.formatted(suffix(),longPassword))).andExpect(status().isBadRequest());
        mvc.perform(auth(post("/api/v1/user"),adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"utf%s@security.local","password":"%s","role":"HOME_USER","full_name":"Utf"}
                        """.formatted(suffix(),"ç".repeat(40)))).andExpect(status().isBadRequest());
    }

    private String createZone() throws Exception{
        return JsonPath.read(mvc.perform(auth(post("/api/v1/zone"),adminToken).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"z-%s","zone_type":"INTERNAL","center_latitude":-23.5,"center_longitude":-46.6,
                                 "radius_meters":20,"active":true}
                """.formatted(suffix()))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(),"$.uuid");
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b, String token){
        return b.header(HttpHeaders.AUTHORIZATION,"Bearer "+ token);
    }

    private static String suffix(){
        return Long.toString(System.nanoTime(),36);
    }
}
