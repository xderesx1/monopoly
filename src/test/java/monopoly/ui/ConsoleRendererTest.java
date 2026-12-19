package monopoly.ui;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import monopoly.engine.GameEngine;
import monopoly.engine.GameSnapshot;
import monopoly.event.GameEvent;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.card.Card;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.model.finance.MortgageInheritance;
import monopoly.state.TurnPhase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConsoleRendererTest {
    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private final ConsoleRenderer renderer = new ConsoleRenderer(new PrintStream(buffer, true, StandardCharsets.UTF_8));

    @Test
    void shouldSupportEveryExistingEventType() {
        List<Class<?>> events = Arrays.stream(GameEvent.class.getDeclaredClasses())
                .filter(GameEvent.class::isAssignableFrom).toList();
        assertFalse(events.isEmpty());
        for (Class<?> event : events) {
            assertTrue(renderer.supports(event), event.getSimpleName());
        }
    }

    @Test
    void shouldKeepTechnicalEventsInJournalAndHideThemInLiveOutput() {
        List<GameEvent> events = List.of(new GameEvent.DiceRolled("p1", new DiceRoll(1, 2)),
                new GameEvent.PhaseChanged(TurnPhase.AWAITING_ROLL, TurnPhase.RESOLVING_CELL));
        renderer.events(events, initial(), false);
        assertTrue(text().contains("Анна (p1) бросает 1 + 2 = 3"));
        assertFalse(text().contains("Обработка клетки"));
        buffer.reset();
        renderer.events(events, initial(), true);
        assertTrue(text().contains("1. Анна (p1) бросает"));
        assertTrue(text().contains("2. Ожидание броска → Обработка клетки"));
    }

    @Test
    void shouldShowBuildingsMortgageAndHeldJailCard() {
        GameState game = initial();
        for (int index : new int[]{1, 3, 5}) {
            game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(index)).withPurchase(index);
        }
        game = game.withBuilding(1).withMortgage(5);
        GameSnapshot snapshot = snapshot(game, TurnPhase.AWAITING_ROLL, Optional.empty(),
                Map.of(DeckType.COMMUNITY_CHEST, "p1"), Optional.empty());
        renderer.properties(snapshot);
        assertTrue(text().contains("коричневая, домов 1"));
        assertTrue(text().contains("[5] Reading Railroad, В ЗАЛОГЕ"));
        assertTrue(text().contains("Карточка освобождения — Общественная казна"));
        assertTrue(text().contains("Борис (p2), баланс 1500"));
    }

    @Test
    void shouldShowActualDebtorAndExplainAutomaticPayment() {
        Debt debt = new Debt("p2", Optional.of("p1"), 2000, Debt.Reason.CARD);
        renderer.status(snapshot(initial(), TurnPhase.DEBT, Optional.of(debt), Map.of(), Optional.empty()));
        assertTrue(text().contains("Текущий игрок — Анна (p1)"));
        assertTrue(text().contains("Должник: Борис (p2) должен 2000, кредитор — Анна (p1)"));
        assertTrue(text().contains("долг погасится автоматически"));
    }

    @Test
    void shouldShowRecipientForInheritedMortgageDecision() {
        renderer.status(snapshot(initial(), TurnPhase.MORTGAGE_INHERITANCE, Optional.empty(), Map.of(),
                Optional.of(new MortgageInheritance("p2", List.of(1)))));
        assertTrue(text().contains("Решение принимает получатель имущества Борис (p2), баланс 1500"));
    }

    @Test
    void shouldShowBankruptcyAndWinnerAndKeepOldPlayerNamesInJournal() {
        Debt debt = new Debt("p1", Optional.of("p2"), 2000, Debt.Reason.RENT);
        GameState game = initial().withBankruptcy(debt);
        renderer.status(new GameEngine(game, 7026).getSnapshot());
        renderer.properties(new GameEngine(game, 7026).getSnapshot());
        renderer.events(List.of(new GameEvent.PlayerBankrupt(debt, 1500, List.of()),
                new GameEvent.GameFinished("p2")), game, true);
        assertTrue(text().contains("Победитель — Борис (p2)!"));
        assertTrue(text().contains("БАНКРОТ"));
        assertTrue(text().contains("Банкротство: Анна (p1), получатель — Борис (p2)"));
    }

    @Test
    void shouldExplainCardEffectsInRussian() {
        GameState game = initial();
        assertTrue(ConsoleText.card(Card.CHANCE_REPAIRS, game).contains("25 за дом и 100 за отель"));
        assertTrue(ConsoleText.card(Card.CHANCE_UTILITY, game).contains("отдельному броску × 10"));
        assertTrue(ConsoleText.card(Card.CHANCE_BACK_THREE, game).contains("3 клетки назад"));
        assertTrue(ConsoleText.card(Card.CHEST_BIRTHDAY, game).contains("от каждого другого игрока 10"));
        assertTrue(renderer.describe(new GameEvent.CardDrawn("p1", Card.CHANCE_GO), game).contains("[0] Старт"));
    }

    private GameState initial() {
        return new GameState(List.of(new Player("p1", "Анна"), new Player("p2", "Борис")));
    }

    private GameSnapshot snapshot(GameState game, TurnPhase phase, Optional<Debt> debt,
                                  Map<DeckType, String> holders, Optional<MortgageInheritance> inheritance) {
        return new GameSnapshot(game, phase, 0, Optional.empty(), debt, Optional.empty(), Optional.empty(),
                Map.of(), holders, List.of(), List.of(), inheritance, List.of());
    }

    private String text() {
        return buffer.toString(StandardCharsets.UTF_8);
    }
}
