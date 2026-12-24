package com.folypay.credit.core.identity;

import com.folypay.system.api.RemoteConfigService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 身份验证Mock开关读取sys_config并在异常时默认关闭。 */
class IdentityMockSwitchTest {

    @Test
    void readsBooleanValueFromSystemConfig() {
        RemoteConfigService remote = mock(RemoteConfigService.class);
        when(remote.getConfigValue(IdentityMockSwitch.CONFIG_KEY)).thenReturn(" true ");
        IdentityMockSwitch identityMockSwitch = identityMockSwitch(remote);

        assertTrue(identityMockSwitch.enabled());
    }

    @Test
    void defaultsToOffWhenMissingFalseOrRemoteFails() {
        RemoteConfigService remote = mock(RemoteConfigService.class);
        IdentityMockSwitch identityMockSwitch = identityMockSwitch(remote);
        when(remote.getConfigValue(IdentityMockSwitch.CONFIG_KEY)).thenReturn(null);
        assertFalse(identityMockSwitch.enabled());
        when(remote.getConfigValue(IdentityMockSwitch.CONFIG_KEY)).thenReturn("false");
        assertFalse(identityMockSwitch.enabled());
        when(remote.getConfigValue(IdentityMockSwitch.CONFIG_KEY)).thenThrow(new RuntimeException("system offline"));
        assertFalse(identityMockSwitch.enabled());
    }

    private IdentityMockSwitch identityMockSwitch(RemoteConfigService remote) {
        IdentityMockSwitch identityMockSwitch = new IdentityMockSwitch();
        ReflectionTestUtils.setField(identityMockSwitch, "remoteConfigService", remote);
        return identityMockSwitch;
    }
}
