package com.songoda.ultimatekits.api;

import com.songoda.core.vinject.annotation.Api;
import com.songoda.ultimatekits.api.block.KitBlockManager;
import com.songoda.ultimatekits.api.cooldown.CooldownManager;
import com.songoda.ultimatekits.api.give.KitGiver;
import com.songoda.ultimatekits.api.kit.KitManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class UltimateKitsApiTest {

    @AfterEach
    void clearInjectedServices() throws ReflectiveOperationException {
        setService("kitManager", null);
        setService("kitBlockManager", null);
        setService("cooldownManager", null);
        setService("kitGiver", null);
    }

    @Test
    void isASongodaApiEntryPointWithAPrivateConstructor() throws ReflectiveOperationException {
        assertThat(UltimateKitsApi.class.getAnnotation(Api.class)).isNotNull();

        var constructor = UltimateKitsApi.class.getDeclaredConstructor();
        assertThat(Modifier.isPrivate(constructor.getModifiers())).isTrue();
    }

    @Test
    void gettersExposeInjectedServices() throws ReflectiveOperationException {
        KitManager kitManager = mock(KitManager.class);
        KitBlockManager kitBlockManager = mock(KitBlockManager.class);
        CooldownManager cooldownManager = mock(CooldownManager.class);
        KitGiver kitGiver = mock(KitGiver.class);

        setService("kitManager", kitManager);
        setService("kitBlockManager", kitBlockManager);
        setService("cooldownManager", cooldownManager);
        setService("kitGiver", kitGiver);

        assertThat(UltimateKitsApi.getKitManager()).isSameAs(kitManager);
        assertThat(UltimateKitsApi.getKitBlockManager()).isSameAs(kitBlockManager);
        assertThat(UltimateKitsApi.getCooldownManager()).isSameAs(cooldownManager);
        assertThat(UltimateKitsApi.getKitGiver()).isSameAs(kitGiver);
    }

    private static void setService(String name, Object service) throws ReflectiveOperationException {
        Field field = UltimateKitsApi.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, service);
    }
}
