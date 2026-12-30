package com.coelhotechne.detection_system_home_api.alert.config;

import com.coelhotechne.detection_system_home_api.device.application.auth.DeviceAuthService;
import com.coelhotechne.detection_system_home_api.security.application.CustomUserDetailsService;
import com.coelhotechne.detection_system_home_api.security.domain.jwt.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.security.Principal;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StompWatchAudioSubscriptionTest {

    @Test
    void watchSubscribesToItsOwnAudioButNotToAnotherOne(){
        DeviceAuthService authService = mock(DeviceAuthService.class);
        UUID id = UUID.randomUUID();
        when(authService.isValidAccessKey(id,"key")).thenReturn(true);
        when(authService.activeKeyFingerprint(id)).thenReturn(Optional.of("fp"));
        var interceptor = new StompAuthChannelInterceptor(mock(JwtTokenProvider.class),
                mock(CustomUserDetailsService.class),authService,mock(StompSessionRegistry.class));
        Map<String,Object> session = new HashMap<>();
        var connect = StompHeaderAccessor.create(StompCommand.CONNECT);
        connect.setNativeHeader("X-Device-Id",id.toString());
        connect.setNativeHeader("X-Access-Key","key");
        connect.setSessionId("s1");
        connect.setSessionAttributes(session);
        connect.setLeaveMutable(true);
        interceptor.preSend(MessageBuilder.createMessage(new byte[0],connect.getMessageHeaders()),null);
        AtomicReference<Principal>user = new AtomicReference<>(UsernamePasswordAuthenticationToken.authenticated(
                id.toString(),null, List.of(new SimpleGrantedAuthority(StompAuthChannelInterceptor.DEVICE_AUTHORITY))
        ));

        assertThatCode(()-> interceptor.preSend(subscribe(user.get(),session,"/topic/devices/"+id+"/audio"),null)).doesNotThrowAnyException();
        assertThatCode(()-> interceptor.preSend(subscribe(user.get(),session,"/topic/devices/"+UUID.randomUUID()+"/audio"),null)).isInstanceOf(MessageDeliveryException.class);
    }

    private static Message<byte[]> subscribe(Principal user,Map<String,Object>session,String destination){
        var s =StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        s.setDestination(destination);
        s.setSessionId("s1");
        s.setSessionAttributes(session);
        s.setUser(user);
        s.setLeaveMutable(true);
        return MessageBuilder.createMessage(new  byte[0],s.getMessageHeaders());
    }
}
