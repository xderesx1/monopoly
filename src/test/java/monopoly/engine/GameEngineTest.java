package monopoly.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import monopoly.command.EndTurnCommand;
import monopoly.command.BuyPropertyCommand;
import monopoly.model.Debt;
import monopoly.model.DeckType;
import monopoly.command.GameCommand;
import monopoly.command.RollDiceCommand;
import monopoly.event.GameEvent;
import monopoly.model.CellType;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.state.AwaitingDecisionState;
import monopoly.state.AwaitingRollState;
import monopoly.state.ResolvingCellState;
import monopoly.state.TurnContext;
import monopoly.state.TurnEndState;
import monopoly.state.TurnPhase;
import monopoly.state.TurnState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class GameEngineTest {
    private static final RollDiceCommand ROLL = new RollDiceCommand();
    private static final EndTurnCommand END = new EndTurnCommand();

    @Test
    void shouldStartWithFirstPlayerAndAwaitRoll() {
        GameSnapshot snapshot = engine(7026).getSnapshot();
        assertEquals("p1", snapshot.game().getCurrentPlayer().getId());
        assertEquals(TurnPhase.AWAITING_ROLL, snapshot.phase());
        assertEquals(0, snapshot.consecutiveDoubles());
        assertTrue(snapshot.lastRoll().isEmpty());
    }

    @Test
    void shouldRollKnownDiceAndMoveCurrentPlayerOnly() {
        GameEngine engine = engine(7026);
        ActionResult result = engine.execute(ROLL);
        assertEquals(new DiceRoll(1, 2), result.snapshot().lastRoll().orElseThrow());
        assertEquals(3, player(engine).getPosition());
        assertEquals(0, engine.getSnapshot().game().getPlayers().get(1).getPosition());
        assertEquals(1500, player(engine).getBalance());
        assertEquals(TurnPhase.AWAITING_PURCHASE, result.snapshot().phase());
        assertEquals(List.of(
                new GameEvent.DiceRolled("p1", new DiceRoll(1, 2)),
                new GameEvent.PlayerMoved("p1", 0, 3),
                new GameEvent.PhaseChanged(TurnPhase.AWAITING_ROLL, TurnPhase.RESOLVING_CELL),
                new GameEvent.PurchaseOffered("p1", 3, 60),
                new GameEvent.CellResolved("p1", 3, CellType.STREET),
                new GameEvent.PhaseChanged(TurnPhase.RESOLVING_CELL, TurnPhase.AWAITING_PURCHASE)),
                result.events());
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1, 7026, 28398, 262887, -1, Long.MIN_VALUE, Long.MAX_VALUE})
    void shouldReproduceEventsAndSnapshotsForSameSeedAndDecisions(long seed) {
        GameEngine first = wealthyEngine(seed);
        GameEngine second = wealthyEngine(seed);
        for (int action = 0; action < 200; action++) {
            GameCommand command = nextCommand(first.getSnapshot());
            assertEquals(first.execute(command).events(), second.execute(command).events());
            assertSnapshotsMatch(first.getSnapshot(), second.getSnapshot());
        }
    }

    @Test
    void shouldUseOneContinuousRandomSequenceAcrossPlayersAndTurns() {
        GameEngine engine = wealthyEngine(1234);
        Random reference = new Random(1234);
        DeckType.CHANCE.createDeck(reference);
        DeckType.COMMUNITY_CHEST.createDeck(reference);
        int rolls = 0;
        for (int action = 0; action < 200; action++) {
            GameCommand command = nextCommand(engine.getSnapshot());
            ActionResult result = engine.execute(command);
            if (command instanceof RollDiceCommand) {
                assertEquals(new DiceRoll(reference.nextInt(6) + 1, reference.nextInt(6) + 1),
                        result.snapshot().lastRoll().orElseThrow());
                result.events().stream().filter(GameEvent.UtilityRentRolled.class::isInstance)
                        .map(GameEvent.UtilityRentRolled.class::cast).forEach(event ->
                                assertEquals(new DiceRoll(reference.nextInt(6) + 1, reference.nextInt(6) + 1), event.roll()));
                rolls++;
            }
        }
        assertTrue(rolls > 50);
    }

    @ParameterizedTest
    @CsvSource({"37,0", "38,1", "39,2"})
    void shouldPayTwoHundredForLandingOnOrPassingGo(int start, int destination) {
        GameEngine engine = engine(new Player("p1", "Анна").withPosition(start), 7026);
        ActionResult result = engine.execute(ROLL);
        assertEquals(destination, player(engine).getPosition());
        assertEquals(destination == 2 ? 1800 : 1700, player(engine).getBalance());
        assertEquals(List.of(new GameEvent.MoneyChanged("p1", 200, GameEvent.MoneyReason.PASS_GO)),
                result.events().stream().filter(GameEvent.MoneyChanged.class::isInstance)
                        .map(GameEvent.MoneyChanged.class::cast).filter(event -> event.reason() == GameEvent.MoneyReason.PASS_GO).toList());
    }

    @Test
    void shouldNotPayForLeavingGoOrOrdinaryMovement() {
        GameEngine engine = engine(7026);
        ActionResult result = engine.execute(ROLL);
        assertEquals(1500, player(engine).getBalance());
        assertFalse(result.events().stream().anyMatch(GameEvent.MoneyChanged.class::isInstance));
    }

    @ParameterizedTest
    @CsvSource({"1,4,1300", "35,38,1400"})
    void shouldDeductTaxAndAllowTurnEnd(int start, int destination, int balance) {
        GameEngine engine = engine(new Player("p1", "Анна").withPosition(start), 7026);
        ActionResult result = engine.execute(ROLL);
        assertEquals(destination, player(engine).getPosition());
        assertEquals(balance, player(engine).getBalance());
        assertEquals(TurnPhase.TURN_END, result.snapshot().phase());
        assertTrue(result.events().contains(new GameEvent.MoneyChanged("p1", balance - 1500,
                GameEvent.MoneyReason.TAX)));
        endTurn(engine);
        assertEquals("p2", player(engine).getId());
    }

    @ParameterizedTest
    @CsvSource({"17,20", "7,10", "37,0"})
    void shouldResolveRestCellsWithoutAdditionalCharges(int start, int destination) {
        GameEngine engine = engine(new Player("p1", "Анна").withPosition(start), 7026);
        engine.execute(ROLL);
        assertEquals(destination, player(engine).getPosition());
        assertFalse(player(engine).isInJail());
        assertEquals(start == 37 ? 1700 : 1500, player(engine).getBalance());
        assertEquals(TurnPhase.TURN_END, engine.getSnapshot().phase());
    }

    @Test
    void shouldGiveExtraRollForDoubleAndResetCounterAfterNonDouble() {
        GameEngine engine = engine(28398);
        engine.execute(ROLL); // 2 + 2, налог
        assertEquals(4, player(engine).getPosition());
        assertEquals(1, engine.getSnapshot().consecutiveDoubles());
        assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
        GameSnapshot before = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(END));
        assertEquals(before, engine.getSnapshot());
        engine.execute(ROLL); // 1 + 2
        assertEquals(7, player(engine).getPosition());
        assertEquals(0, engine.getSnapshot().consecutiveDoubles());
        assertEquals("p1", player(engine).getId());
        endTurn(engine);
        assertEquals("p2", player(engine).getId());
    }

    @Test
    void shouldRollAgainFromDecisionStateAfterDouble() {
        GameEngine engine = engine(195023);
        engine.execute(ROLL); // 1 + 1, казна
        assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
        assertThrows(InvalidCommandException.class, () -> engine.execute(END));
        engine.execute(ROLL); // 2 + 2, улица
        assertEquals(2, engine.getSnapshot().consecutiveDoubles());
        assertEquals(6, player(engine).getPosition());
        buyIfOffered(engine);
        engine.execute(ROLL); // 3 + 4
        assertEquals(13, player(engine).getPosition());
        assertEquals(0, engine.getSnapshot().consecutiveDoubles());
    }

    @Test
    void shouldSendToJailOnThirdDoubleWithoutNormalMovementOrGoPayment() {
        GameEngine engine = engine(new Player("p1", "Анна").withPosition(35), 262887);
        engine.execute(ROLL); // 37
        buyIfOffered(engine);
        engine.execute(ROLL); // 39
        buyIfOffered(engine);
        ActionResult third = engine.execute(ROLL); // третий дубль, сразу тюрьма
        assertEquals(10, player(engine).getPosition());
        assertTrue(player(engine).isInJail());
        assertEquals(750, player(engine).getBalance());
        assertEquals(3, engine.getSnapshot().consecutiveDoubles());
        assertEquals(TurnPhase.TURN_END, engine.getSnapshot().phase());
        assertTrue(third.events().contains(new GameEvent.SentToJail("p1", GameEvent.JailReason.THREE_DOUBLES)));
        assertFalse(third.events().stream().anyMatch(GameEvent.MoneyChanged.class::isInstance));
        assertThrows(InvalidCommandException.class, () -> engine.execute(ROLL));
        endTurn(engine);
        assertEquals(0, engine.getSnapshot().consecutiveDoubles());
    }

    @Test
    void shouldSendToJailFromCellAndCancelExtraRoll() {
        GameEngine engine = engine(new Player("p1", "Анна").withPosition(26), 28398);
        ActionResult result = engine.execute(ROLL); // дубль 2 + 2, клетка 30
        assertTrue(player(engine).isInJail());
        assertEquals(10, player(engine).getPosition());
        assertEquals(1500, player(engine).getBalance());
        assertEquals(TurnPhase.TURN_END, engine.getSnapshot().phase());
        assertTrue(result.events().contains(new GameEvent.SentToJail("p1", GameEvent.JailReason.GO_TO_JAIL_CELL)));
        assertThrows(InvalidCommandException.class, () -> engine.execute(ROLL));
        endTurn(engine);
    }

    @Test
    void shouldReleaseOnJailDoubleWithoutExtraRoll() {
        GameEngine engine = engine(new Player("p1", "Анна").sentToJail(), 28398);
        ActionResult result = engine.execute(ROLL);
        assertFalse(player(engine).isInJail());
        assertEquals(14, player(engine).getPosition());
        assertEquals(1500, player(engine).getBalance());
        assertEquals(0, engine.getSnapshot().consecutiveDoubles());
        assertTrue(result.events().contains(new GameEvent.ReleasedFromJail("p1")));
        assertThrows(InvalidCommandException.class, () -> engine.execute(ROLL));
        endTurn(engine);
    }

    @Test
    void shouldRemainInJailAfterFailedRoll() {
        GameEngine engine = engine(new Player("p1", "Анна").sentToJail(), 7026);
        ActionResult result = engine.execute(ROLL);
        assertTrue(player(engine).isInJail());
        assertEquals(10, player(engine).getPosition());
        assertEquals(1, player(engine).getJailAttempts());
        assertEquals(1500, player(engine).getBalance());
        assertEquals(TurnPhase.TURN_END, result.snapshot().phase());
        assertTrue(result.events().contains(new GameEvent.JailAttemptFailed("p1", 1)));
    }

    @Test
    void shouldPayFineAndMoveOnThirdFailedJailAttempt() {
        GameEngine engine = engine(new Player("p1", "Анна").sentToJail(), 660);
        engine.execute(ROLL); // p1, 1+2, первая попытка
        endTurn(engine);
        engine.execute(ROLL); // p2, 2+3
        endTurn(engine);
        engine.execute(ROLL); // p1, 3+4, вторая попытка
        assertEquals(2, player(engine).getJailAttempts());
        endTurn(engine);
        engine.execute(ROLL); // p2, 4+5
        endTurn(engine);
        ActionResult result = engine.execute(ROLL); // p1, 5+6, третья попытка
        assertFalse(player(engine).isInJail());
        assertEquals(21, player(engine).getPosition());
        assertEquals(1450, player(engine).getBalance());
        assertTrue(result.events().contains(new GameEvent.MoneyChanged("p1", -50, GameEvent.MoneyReason.JAIL_FINE)));
    }

    @Test
    void shouldAdvanceAllPlayersInOrderAndWrapAround() {
        GameEngine engine = new GameEngine(List.of(new Player("a", "А"), new Player("b", "Б"),
                new Player("c", "В")), 660);
        for (String id : List.of("a", "b", "c", "a", "b")) {
            assertEquals(id, player(engine).getId());
            engine.execute(ROLL);
            endTurn(engine);
            assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
            assertTrue(engine.getSnapshot().lastRoll().isEmpty());
        }
    }

    @Test
    void shouldRejectEndBeforeRollAndPreserveRandomSequence() {
        GameEngine engine = engine(7026);
        GameSnapshot initial = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(END));
        assertEquals(initial, engine.getSnapshot());
        assertEquals(new DiceRoll(1, 2), engine.execute(ROLL).snapshot().lastRoll().orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void shouldRejectSecondRollAfterNonDouble(int start) {
        GameEngine engine = engine(new Player("p1", "Анна").withPosition(start), 7026);
        engine.execute(ROLL); // start=0 → решение, start=1 → завершение
        GameSnapshot before = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(ROLL));
        assertEquals(before, engine.getSnapshot());
    }

    @Test
    void shouldRejectRepeatedEndForNextPlayerWithoutRoll() {
        GameEngine engine = engine(7026);
        engine.execute(ROLL);
        endTurn(engine);
        GameSnapshot before = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(END));
        assertEquals(before, engine.getSnapshot());
    }

    @Test
    void shouldProtectOldSnapshotsInputListsAndEventLists() {
        List<Player> players = new ArrayList<>(List.of(new Player("p1", "Анна"), new Player("p2", "Борис")));
        GameEngine engine = new GameEngine(players, 7026);
        GameSnapshot initial = engine.getSnapshot();
        players.clear();
        ActionResult rolled = engine.execute(ROLL);
        assertEquals(0, initial.game().getCurrentPlayer().getPosition());
        assertEquals(3, rolled.snapshot().game().getCurrentPlayer().getPosition());
        assertThrows(UnsupportedOperationException.class, () -> rolled.events().clear());
        assertThrows(UnsupportedOperationException.class, () -> initial.game().getPlayers().clear());
        Player changed = rolled.snapshot().game().getCurrentPlayer().withBalance(1).withPosition(25);
        rolled.snapshot().game().withCurrentPlayer(changed);
        assertEquals(1500, player(engine).getBalance());
        assertEquals(3, player(engine).getPosition());
        List<GameEvent> oldEvents = rolled.events();
        endTurn(engine);
        assertEquals(6, oldEvents.size());
    }

    @Test
    void shouldReturnEventsForCurrentActionOnly() {
        GameEngine engine = engine(7026);
        engine.execute(ROLL);
        ActionResult ended = endTurn(engine);
        assertFalse(ended.events().stream().anyMatch(GameEvent.DiceRolled.class::isInstance));
        assertTrue(ended.events().contains(new GameEvent.TurnStarted("p2")));
    }

    @Test
    void shouldExecuteNewCommandWithoutChangingDispatcher() {
        GameEngine engine = engine(7026);
        GameCommand inspect = game -> new ActionResult(game.getSnapshot(), List.of());
        assertEquals(engine.getSnapshot(), engine.execute(inspect).snapshot());
        assertEquals(new DiceRoll(1, 2), engine.execute(ROLL).snapshot().lastRoll().orElseThrow());
    }

    @Test
    void shouldRejectNullCommand() {
        GameEngine engine = engine(7026);
        assertThrows(NullPointerException.class, () -> engine.execute(null));
        assertTrue(engine.getSnapshot().lastRoll().isEmpty());
    }

    @Test
    void shouldStopForUnpaidTaxDebtAndAllowExactPayment() {
        GameEngine debtor = engine(new Player("p1", "Анна").withPosition(1).withBalance(100), 7026);
        debtor.execute(ROLL);
        assertEquals(100, player(debtor).getBalance());
        assertEquals(new Debt("p1", java.util.Optional.empty(), 200, Debt.Reason.TAX),
                debtor.getSnapshot().debt().orElseThrow());
        assertEquals(TurnPhase.DEBT, debtor.getSnapshot().phase());
        GameSnapshot before = debtor.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> debtor.execute(END));
        assertThrows(InvalidCommandException.class, () -> debtor.execute(ROLL));
        assertEquals(before, debtor.getSnapshot());
        GameEngine solvent = engine(new Player("p1", "Анна").withPosition(1).withBalance(200), 7026);
        solvent.execute(ROLL);
        assertEquals(0, player(solvent).getBalance());
        solvent.execute(END);
    }

    @Test
    void shouldHoldPlayerInJailWhenMandatoryFineCannotBePaid() {
        Player prisoner = new Player("p1", "Анна").sentToJail()
                .afterFailedJailAttempt().afterFailedJailAttempt().withBalance(49);
        GameEngine engine = engine(prisoner, 7026);
        engine.execute(ROLL);
        assertTrue(player(engine).isInJail());
        assertEquals(10, player(engine).getPosition());
        assertEquals(49, player(engine).getBalance());
        assertEquals(TurnPhase.DEBT, engine.getSnapshot().phase());
        assertThrows(InvalidCommandException.class, () -> engine.execute(END));
    }

    @Test
    void resolvingStateShouldRejectPlayerCommands() {
        TurnContext context = new TurnContext(new GameState(List.of(new Player("p1", "А"),
                new Player("p2", "Б"))), 7026);
        TurnState resolving = new ResolvingCellState();
        assertThrows(InvalidCommandException.class, () -> resolving.rollDice(context));
        assertThrows(InvalidCommandException.class, () -> resolving.endTurn(context));
        for (TurnState state : List.of(new AwaitingRollState(), new AwaitingDecisionState(), new TurnEndState())) {
            assertThrows(InvalidCommandException.class, () -> state.resolveCell(context));
        }
    }

    @ParameterizedTest
    @CsvSource({"0,1", "1,0", "7,1", "1,7", "-1,6"})
    void shouldRejectInvalidDice(int first, int second) {
        assertThrows(IllegalArgumentException.class, () -> new DiceRoll(first, second));
    }

    @Test
    void shouldCalculateDiceSumAndDouble() {
        assertEquals(2, new DiceRoll(1, 1).total());
        assertEquals(12, new DiceRoll(6, 6).total());
        assertTrue(new DiceRoll(6, 6).isDouble());
        assertFalse(new DiceRoll(1, 6).isDouble());
    }

    @Test
    void shouldValidateImmutableModelUpdates() {
        Player original = new Player("p1", "Анна");
        assertThrows(IllegalArgumentException.class, () -> original.withPosition(-1));
        assertThrows(IllegalArgumentException.class, () -> original.withPosition(40));
        assertThrows(IllegalStateException.class, original::afterFailedJailAttempt);
        Player prisoner = original.sentToJail();
        assertThrows(IllegalArgumentException.class, () -> prisoner.withPosition(11));
        Player twice = prisoner.afterFailedJailAttempt().afterFailedJailAttempt();
        Player threeTimes = twice.afterFailedJailAttempt();
        assertEquals(3, threeTimes.getJailAttempts());
        assertThrows(IllegalStateException.class, threeTimes::afterFailedJailAttempt);
        assertEquals(0, twice.releasedFromJail().getJailAttempts());
        GameState game = new GameState(List.of(original, new Player("p2", "Борис")));
        assertThrows(IllegalArgumentException.class, () -> game.withCurrentPlayer(null));
        assertThrows(IllegalArgumentException.class, () -> game.withCurrentPlayer(new Player("p2", "Борис")));
        assertEquals("p1", game.getCurrentPlayer().getId());
    }

    private GameCommand nextCommand(GameSnapshot snapshot) {
        if (snapshot.phase() == TurnPhase.AWAITING_PURCHASE) {
            return new BuyPropertyCommand();
        }
        if (snapshot.phase() == TurnPhase.AWAITING_ROLL
                || (snapshot.phase() == TurnPhase.AWAITING_DECISION && snapshot.consecutiveDoubles() > 0)) {
            return ROLL;
        }
        return END;
    }

    private void assertSnapshotsMatch(GameSnapshot first, GameSnapshot second) {
        assertEquals(first.phase(), second.phase());
        assertEquals(first.debt(), second.debt());
        assertEquals(first.pendingAuction(), second.pendingAuction());
        assertEquals(first.lastRoll(), second.lastRoll());
        assertEquals(first.consecutiveDoubles(), second.consecutiveDoubles());
        assertEquals(first.game().getCurrentPlayer().getId(), second.game().getCurrentPlayer().getId());
        for (int index = 0; index < first.game().getPlayers().size(); index++) {
            Player left = first.game().getPlayers().get(index);
            Player right = second.game().getPlayers().get(index);
            assertEquals(left.getId(), right.getId());
            assertEquals(first.game().getProperties(left.getId()).stream().map(cell -> cell.getIndex()).toList(),
                    second.game().getProperties(right.getId()).stream().map(cell -> cell.getIndex()).toList());
            assertEquals(left.getBalance(), right.getBalance());
            assertEquals(left.getPosition(), right.getPosition());
            assertEquals(left.isInJail(), right.isInJail());
            assertEquals(left.getJailAttempts(), right.getJailAttempts());
        }
    }

    private GameEngine wealthyEngine(long seed) {
        return new GameEngine(List.of(new Player("p1", "Анна").withBalance(1000000),
                new Player("p2", "Борис").withBalance(1000000)), seed);
    }

    private void buyIfOffered(GameEngine engine) {
        if (engine.getSnapshot().phase() == TurnPhase.AWAITING_PURCHASE) {
            engine.execute(new BuyPropertyCommand());
        }
    }

    private ActionResult endTurn(GameEngine engine) {
        buyIfOffered(engine);
        return engine.execute(END);
    }

    private GameEngine engine(long seed) {
        return engine(new Player("p1", "Анна"), seed);
    }

    private GameEngine engine(Player first, long seed) {
        return new GameEngine(List.of(first, new Player("p2", "Борис")), seed);
    }

    private Player player(GameEngine engine) {
        return engine.getSnapshot().game().getCurrentPlayer();
    }
}
