package com.songoda.ultimatekits.reward;

import com.songoda.ultimatekits.kit.KitDefinition;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class ImmediateRewardPresenterTest {

    @Test
    void presentingRunsTheDeliveryRightAway() {
        AtomicBoolean delivered = new AtomicBoolean();

        new ImmediateRewardPresenter().present(null, new KitDefinition("tools"), List.of(), () -> delivered.set(true));

        assertThat(delivered).isTrue();
    }
}
