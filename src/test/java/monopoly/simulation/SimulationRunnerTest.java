package monopoly.simulation;

import java.util.List;
import java.util.Map;
import monopoly.bot.PurchaseStrategy;
import monopoly.command.auction.RaiseBidCommand;
import monopoly.command.property.DeclinePurchaseCommand;
import monopoly.command.turn.RollDiceCommand;
import monopoly.event.GameEvent;
import monopoly.model.Player;
import monopoly.state.TurnPhase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SimulationRunnerTest {
    private static final long SEED = 7026L;
    private static final Map<String, PurchaseStrategy> STRATEGIES =
            Map.of("p1", PurchaseStrategy.CAUTIOUS, "p2", PurchaseStrategy.AGGRESSIVE);

    @Test
    void shouldFinishNaturallyAndRepeatTheSameCommandsAndEvents() {
        SimulationRunner runner = new SimulationRunner();
        SimulationResult first = runner.run(players(), STRATEGIES, SEED, 50_000);
        SimulationResult second = runner.run(players(), STRATEGIES, SEED, 50_000);

        Player winner = first.winner().orElseThrow();
        assertTrue(first.completed());
        assertTrue(second.completed());
        assertEquals(first.finalSnapshot().game().getCurrentPlayer().getId(), winner.getId());
        assertEquals(winner.getId(), second.winner().orElseThrow().getId());
        assertEquals(winner.getBalance(), second.winner().orElseThrow().getBalance());
        assertEquals(1, first.finalSnapshot().game().getActivePlayers().size());
        assertEquals(new GameEvent.GameFinished(winner.getId()), first.events().get(first.events().size() - 1));
        assertEquals(trace(first), trace(second));
        assertEquals(first.events(), second.events());
        assertTrue(first.events().stream().anyMatch(GameEvent.BuildingChanged.class::isInstance));
        assertTrue(first.events().stream().anyMatch(GameEvent.AuctionFinished.class::isInstance));
        assertTrue(first.events().stream().anyMatch(GameEvent.PlayerBankrupt.class::isInstance));
    }

    @Test
    void shouldLetNonCurrentBidderRespondToTheLeadingBid() {
        List<Player> players = List.of(new Player("p1", "Осторожный").withBalance(350),
                new Player("p2", "Агрессивный"));
        SimulationResult result = new SimulationRunner().run(players, STRATEGIES, SEED, 4);

        assertInstanceOf(RollDiceCommand.class, result.decisions().get(0).command());
        assertInstanceOf(DeclinePurchaseCommand.class, result.decisions().get(1).command());
        assertEquals(new SimulationResult.Decision("p1", TurnPhase.AWAITING_AUCTION, new RaiseBidCommand("p1", 10)),
                result.decisions().get(2));
        assertEquals(new SimulationResult.Decision("p2", TurnPhase.AWAITING_AUCTION, new RaiseBidCommand("p2", 11)),
                result.decisions().get(3));
        assertEquals("p1", result.finalSnapshot().game().getCurrentPlayer().getId());
    }

    @Test
    void shouldReportLimitWithoutInventingAWinner() {
        SimulationResult result = new SimulationRunner().run(players(), STRATEGIES, SEED, 1);
        assertEquals(1, result.decisions().size());
        assertEquals(TurnPhase.AWAITING_PURCHASE, result.finalSnapshot().phase());
        assertFalse(result.completed());
        assertTrue(result.winner().isEmpty());
        assertTrue(result.events().stream().noneMatch(GameEvent.GameFinished.class::isInstance));
    }

    @Test
    void shouldRejectMissingStrategyAndNonPositiveLimit() {
        SimulationRunner runner = new SimulationRunner();
        assertThrows(IllegalArgumentException.class, () -> runner.run(players(),
                Map.of("p1", PurchaseStrategy.CAUTIOUS, "unknown", PurchaseStrategy.AGGRESSIVE), SEED, 10));
        assertThrows(IllegalArgumentException.class, () -> runner.run(players(), STRATEGIES, SEED, 0));
    }

    private List<Player> players() {
        return List.of(new Player("p1", "Осторожный"), new Player("p2", "Агрессивный"));
    }

    private List<DecisionValue> trace(SimulationResult result) {
        return result.decisions().stream().map(decision -> {
            // Команды с аргументами — record с равенством по данным.
            // Команды без аргументов сравниваются по их типу.
            Object command = decision.command().getClass().isRecord()
                    ? decision.command()
                    : decision.command().getClass();
            return new DecisionValue(decision.playerId(), decision.phase(), command);
        }).toList();
    }

    private record DecisionValue(String playerId, TurnPhase phase, Object command) {
    }
}
