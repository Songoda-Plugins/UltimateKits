package com.songoda.ultimatekits.gui;

import com.songoda.core.vortexcore.spi.ChatPromptService;
import com.songoda.core.vortexcore.text.MiniMessagePlaceholder;
import com.songoda.core.vortexcore.spi.ChatPrompts;
import com.songoda.core.vortexcore.text.lang.Lang;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.MockedStatic;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

class PromptsTest {

    private final List<String> answers = new ArrayList<>();
    private final List<String> cancels = new ArrayList<>();
    private final List<BigDecimal> numbers = new ArrayList<>();

    private Prompts prompts;
    private ServerMock server;
    private PlayerMock player;
    private MockedStatic<Lang> lang;
    private Consumer<String> waiting;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer("Admin");
        lang = mockStatic(Lang.class);
        lang.when(() -> Lang.getString(anyString())).thenAnswer(invocation -> invocation.getArgument(0));
        lang.when(() -> Lang.getString("Prompts.Cancel Word")).thenReturn("cancel");
        ChatPrompts.setService(capturingService());
        prompts = new Prompts();
    }

    @AfterEach
    void tearDown() {
        lang.close();
        ChatPrompts.setService(null);
        MockBukkit.unmock();
    }

    @Test
    void theAnswerReachesTheMenu() {
        prompts.ask(player, "Prompts.Kit Title", (p, answer) -> answers.add(answer), p -> cancels.add("cancelled"));

        waiting.accept("  Starter Kit  ");

        assertThat(answers).containsExactly("Starter Kit");
        assertThat(cancels).isEmpty();
    }

    @Test
    void theCancelWordTakesTheCancelPath() {
        prompts.ask(player, "Prompts.Kit Title", (p, answer) -> answers.add(answer), p -> cancels.add("cancelled"));

        waiting.accept("CANCEL");

        assertThat(answers).isEmpty();
        assertThat(cancels).containsExactly("cancelled");
    }

    /**
     * The core calls the prompt consumer with {@code null} when the player leaves. Nothing may run
     * then: the menu it would reopen belongs to a player who is gone (design 6.5).
     */
    @Test
    void quittingRunsNeitherCallback() {
        prompts.ask(player, "Prompts.Kit Title", (p, answer) -> answers.add(answer), p -> cancels.add("cancelled"));

        waiting.accept(null);

        assertThat(answers).isEmpty();
        assertThat(cancels).isEmpty();
    }

    @Test
    void anAnswerFromAPlayerWhoHasSinceLeftIsIgnored() {
        prompts.ask(player, "Prompts.Kit Title", (p, answer) -> answers.add(answer), p -> cancels.add("cancelled"));
        player.disconnect();
        assertThat(Bukkit.getPlayer(player.getUniqueId())).isNull();

        waiting.accept("Starter Kit");

        assertThat(answers).isEmpty();
        assertThat(cancels).isEmpty();
    }

    @Test
    void aCancelledPromptDropsItsAnswer() {
        prompts.ask(player, "Prompts.Kit Title", (p, answer) -> answers.add(answer), p -> cancels.add("cancelled"));

        prompts.cancel(player.getUniqueId());
        waiting.accept("Starter Kit");

        assertThat(answers).isEmpty();
        assertThat(cancels).isEmpty();
    }

    @Test
    void aSecondPromptSupersedesTheFirst() {
        prompts.ask(player, "Prompts.Kit Title", (p, answer) -> answers.add("first:" + answer), p -> {
        });
        Consumer<String> first = waiting;
        prompts.ask(player, "Prompts.Kit Title", (p, answer) -> answers.add("second:" + answer), p -> {
        });

        first.accept("stale");
        waiting.accept("fresh");

        assertThat(answers).containsExactly("second:fresh");
    }

    @Test
    void aNumberReachesTheMenu() {
        prompts.askNumber(player, "Prompts.Kit Price", (p, number) -> numbers.add(number), p -> cancels.add("cancelled"));

        waiting.accept("250.5");

        assertThat(numbers).containsExactly(new BigDecimal("250.5"));
        assertThat(cancels).isEmpty();
    }

    @Test
    void somethingThatIsNotANumberTakesTheCancelPath() {
        prompts.askNumber(player, "Prompts.Kit Price", (p, number) -> numbers.add(number), p -> cancels.add("cancelled"));

        waiting.accept("lots");

        assertThat(numbers).isEmpty();
        assertThat(cancels).containsExactly("cancelled");
        lang.verify(() -> Lang.send(eq(player), eq("Commands.Not A Number"), any(MiniMessagePlaceholder.class)));
    }

    private ChatPromptService capturingService() {
        return (prompted, consumer) -> waiting = consumer;
    }
}
