package monopoly.engine;

import java.util.List;
import java.util.Optional;
import monopoly.command.GameCommand;
import monopoly.command.property.BuyPropertyCommand;
import monopoly.command.property.DeclinePurchaseCommand;
import monopoly.command.turn.EndTurnCommand;
import monopoly.command.turn.RollDiceCommand;
import monopoly.event.GameEvent;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.auction.PendingAuction;
import monopoly.model.finance.Debt;
import monopoly.model.property.ColorGroup;
import monopoly.model.property.PropertyCell;
import monopoly.state.TurnPhase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class EconomyTest {
    private static final GameCommand ROLL = new RollDiceCommand();
    private static final GameCommand BUY = new BuyPropertyCommand();
    private static final GameCommand DECLINE = new DeclinePurchaseCommand();
    private static final GameCommand END = new EndTurnCommand();

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 12, 39})
    void shouldBuyStreetRailroadOrUtility(int index) {
        GameEngine engine = landOn(initialGame(), index);
        GameSnapshot offered = engine.getSnapshot();
        PropertyCell property = (PropertyCell) offered.game().getBoard().getCell(index);
        assertEquals(TurnPhase.AWAITING_PURCHASE, offered.phase());
        assertTrue(offered.game().getOwner(index).isEmpty());
        ActionResult result = engine.execute(BUY);
        assertEquals(1500 - property.getPrice(), current(engine).getBalance());
        assertEquals("owner", engine.getSnapshot().game().getOwner(index).orElseThrow().getId());
        assertEquals(TurnPhase.TURN_END, result.snapshot().phase());
        assertTrue(result.events().contains(new GameEvent.PropertyPurchased("owner", index, property.getPrice())));
        assertTrue(result.events().contains(new GameEvent.MoneyChanged("owner", -property.getPrice(),
                GameEvent.MoneyReason.PURCHASE)));
        assertEquals(1500, offered.game().getCurrentPlayer().getBalance());
        assertTrue(offered.game().getOwner(index).isEmpty());
    }

    @Test
    void shouldAllowPurchaseUsingExactBalance() {
        GameState game = initialGame();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(60));
        GameEngine engine = landOn(game, 3);
        engine.execute(BUY);
        assertEquals(0, current(engine).getBalance());
        assertTrue(engine.getSnapshot().game().getOwner(3).isPresent());
        engine.execute(END);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 59})
    void shouldRejectUnaffordablePurchaseWithoutCreatingDebt(int balance) {
        GameState game = initialGame();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(balance));
        GameEngine engine = landOn(game, 3);
        GameSnapshot offered = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(BUY));
        assertEquals(offered, engine.getSnapshot());
        assertEquals(balance, current(engine).getBalance());
        assertTrue(engine.getSnapshot().debt().isEmpty());
        assertTrue(engine.getSnapshot().game().getOwner(3).isEmpty());
        engine.execute(DECLINE);
        assertEquals(TurnPhase.AWAITING_AUCTION, engine.getSnapshot().phase());
    }

    @Test
    void shouldStartAuctionWithoutChangingMoneyOrOwnership() {
        GameEngine engine = landOn(initialGame(), 3);
        ActionResult result = engine.execute(DECLINE);
        PendingAuction pending = new PendingAuction(3, "owner");
        assertEquals(Optional.of(pending), result.snapshot().pendingAuction());
        assertEquals(TurnPhase.AWAITING_AUCTION, result.snapshot().phase());
        assertEquals(1500, current(engine).getBalance());
        assertTrue(result.snapshot().game().getOwner(3).isEmpty());
        assertTrue(result.events().contains(new GameEvent.AuctionRequested(pending)));
        assertAllCommandsRejected(engine);
    }

    @Test
    void shouldRequirePurchaseDecisionBeforeAnotherRollOrTurnEnd() {
        GameEngine engine = landOn(initialGame(), 3);
        GameSnapshot before = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(END));
        assertThrows(InvalidCommandException.class, () -> engine.execute(ROLL));
        assertEquals(before, engine.getSnapshot());
    }

    @Test
    void shouldKeepDoubleUntilPurchaseDecisionIsCompleted() {
        GameState game = initialGame();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(2));
        GameEngine engine = new GameEngine(game, 28398); // 2+2 → улица 6, затем 1+2
        engine.execute(ROLL);
        assertEquals(1, engine.getSnapshot().consecutiveDoubles());
        assertAllMovementRejected(engine);
        engine.execute(BUY);
        assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
        assertThrows(InvalidCommandException.class, () -> engine.execute(END));
        engine.execute(ROLL);
        assertEquals(new DiceRoll(1, 2), engine.getSnapshot().lastRoll().orElseThrow());
        assertEquals(9, current(engine).getPosition());
    }

    @Test
    void shouldPreserveDoubleWhenWaitingForAuction() {
        GameState game = initialGame();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(2));
        GameEngine engine = new GameEngine(game, 28398);
        engine.execute(ROLL);
        engine.execute(DECLINE);
        assertEquals(1, engine.getSnapshot().consecutiveDoubles());
        assertEquals(TurnPhase.AWAITING_AUCTION, engine.getSnapshot().phase());
        assertEquals("owner", current(engine).getId());
    }

    @Test
    void shouldRejectRepeatedPurchaseAndPreserveRandomSequence() {
        GameEngine engine = landOn(initialGame(), 3);
        engine.execute(BUY);
        GameSnapshot purchased = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(BUY));
        assertThrows(InvalidCommandException.class, () -> engine.execute(DECLINE));
        assertEquals(purchased, engine.getSnapshot());
        engine.execute(END);
        engine.execute(ROLL);
        assertEquals(new DiceRoll(3, 6), engine.getSnapshot().lastRoll().orElseThrow());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 12})
    void shouldRejectBuyingOwnedProperty(int index) {
        GameEngine engine = landOn(ownedByFirst(index), index);
        GameSnapshot before = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(BUY));
        assertThrows(InvalidCommandException.class, () -> engine.execute(DECLINE));
        assertEquals(before, engine.getSnapshot());
        assertEquals("owner", engine.getSnapshot().game().getOwner(index).orElseThrow().getId());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 12})
    void shouldNotPayRentOnOwnProperty(int index) {
        GameState game = ownedByFirst(index).nextPlayer();
        int balance = game.getCurrentPlayer().getBalance();
        GameEngine engine = landOn(game, index);
        assertEquals(balance, current(engine).getBalance());
        assertEquals(TurnPhase.TURN_END, engine.getSnapshot().phase());
        assertEquals(0, RentCalculator.calculate(engine.getSnapshot().game(), index, new DiceRoll(1, 2)));
    }

    @Test
    void shouldPayOrdinaryRentAndResolveOwnerAgainstCurrentSnapshot() {
        GameState before = ownedByFirst(3);
        int ownerBalance = before.getPlayer("owner").getBalance();
        GameEngine engine = landOn(before, 3);
        GameState after = engine.getSnapshot().game();
        assertEquals(1496, current(engine).getBalance());
        assertEquals(ownerBalance + 4, after.getPlayer("owner").getBalance());
        assertSame(after.getPlayer("owner"), after.getOwner(3).orElseThrow());
        assertEquals(ownerBalance, before.getOwner(3).orElseThrow().getBalance());
        assertEquals(1500 + ownerBalance,
                after.getPlayers().stream().mapToInt(Player::getBalance).sum());
    }

    @Test
    void shouldReportRentPaymentAndBothMoneyChanges() {
        GameState game = ownedByFirst(3);
        GameEngine engine = engineBeforeLanding(game, 3);
        ActionResult result = engine.execute(ROLL);
        assertTrue(result.events().contains(new GameEvent.RentPaid("payer", "owner", 3, 4)));
        assertTrue(result.events().contains(new GameEvent.MoneyChanged("payer", -4, GameEvent.MoneyReason.RENT)));
        assertTrue(result.events().contains(new GameEvent.MoneyChanged("owner", 4, GameEvent.MoneyReason.RENT)));
        assertFalse(result.events().stream().anyMatch(GameEvent.PurchaseOffered.class::isInstance));
        assertEquals(TurnPhase.TURN_END, result.snapshot().phase());
    }

    @ParameterizedTest
    @CsvSource({"BROWN,1,3", "DARK_BLUE,37,39"})
    void shouldRecognizeTwoStreetMonopoly(ColorGroup color, int first, int second) {
        GameState partial = ownedByFirst(first);
        assertFalse(partial.hasMonopoly("owner", color));
        GameState complete = ownedByFirst(first, second);
        assertTrue(complete.hasMonopoly("owner", color));
        assertFalse(complete.hasMonopoly("payer", color));
    }

    @Test
    void shouldRequireAllThreeStreetsForThreeStreetMonopoly() {
        assertFalse(ownedByFirst(6, 8).hasMonopoly("owner", ColorGroup.LIGHT_BLUE));
        assertEquals(6, RentCalculator.calculate(ownedByFirst(6, 8), 6, new DiceRoll(1, 2)));
        assertEquals(12, RentCalculator.calculate(ownedByFirst(6, 8, 9), 6, new DiceRoll(1, 2)));
        assertTrue(ownedByFirst(6, 8, 9).hasMonopoly("owner", ColorGroup.LIGHT_BLUE));
        GameState split = ownedByFirst(6, 8);
        split = split.withCurrentPlayer(split.getCurrentPlayer().withPosition(9)).withPurchase(9);
        assertFalse(split.hasMonopoly("owner", ColorGroup.LIGHT_BLUE));
        assertFalse(split.hasMonopoly("payer", ColorGroup.LIGHT_BLUE));
    }

    @Test
    void shouldDoubleBaseRentForCompleteColorGroup() {
        GameState complete = ownedByFirst(1, 3);
        GameEngine engine = landOn(complete, 3);
        assertEquals(1492, current(engine).getBalance());
        assertEquals(8, RentCalculator.calculate(complete, 3, new DiceRoll(1, 2)));
        assertEquals(4, RentCalculator.calculate(ownedByFirst(3), 3, new DiceRoll(1, 2)));
    }

    @ParameterizedTest
    @CsvSource({"1,25", "2,50", "3,100", "4,200"})
    void shouldCalculateAndPayRailroadRent(int count, int rent) {
        int[] railroads = {5, 15, 25, 35};
        GameState game = ownedByFirst(java.util.Arrays.copyOf(railroads, count));
        assertEquals(rent, RentCalculator.calculate(game, 5, new DiceRoll(1, 2)));
        GameEngine engine = landOn(game, 5);
        assertEquals(1500 - rent, current(engine).getBalance());
        assertEquals(game.getPlayer("owner").getBalance() + rent,
                engine.getSnapshot().game().getPlayer("owner").getBalance());
    }

    @Test
    void shouldCountOnlyRailroadsOfSameOwner() {
        GameState split = ownedByFirst(5);
        split = split.withCurrentPlayer(split.getCurrentPlayer().withPosition(15)).withPurchase(15);
        assertEquals(25, RentCalculator.calculate(split, 5, new DiceRoll(1, 2)));
    }

    @ParameterizedTest
    @CsvSource({"1,1,1,8", "1,6,6,48", "2,1,1,20", "2,6,6,120"})
    void shouldUseDiceSumAndUtilityCount(int count, int first, int second, int rent) {
        GameState game = count == 1 ? ownedByFirst(12) : ownedByFirst(12, 28);
        assertEquals(rent, RentCalculator.calculate(game, 12, new DiceRoll(first, second)));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void shouldPayUtilityRentUsingMovementRollWithoutExtraRandomness(int count) {
        GameState game = count == 1 ? ownedByFirst(12) : ownedByFirst(12, 28);
        GameEngine engine = landOn(game, 12);
        assertEquals(1500 - (count == 1 ? 12 : 30), current(engine).getBalance());
        assertEquals(new DiceRoll(1, 2), engine.getSnapshot().lastRoll().orElseThrow());
        engine.execute(END);
        engine.execute(ROLL);
        assertEquals(new DiceRoll(3, 6), engine.getSnapshot().lastRoll().orElseThrow());
    }

    @Test
    void shouldCountOnlyUtilitiesOfSameOwner() {
        GameState split = ownedByFirst(12);
        split = split.withCurrentPlayer(split.getCurrentPlayer().withPosition(28)).withPurchase(28);
        assertEquals(12, RentCalculator.calculate(split, 12, new DiceRoll(1, 2)));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 3})
    void shouldRecordWholeRentDebtWithoutPartialPayment(int available) {
        GameState game = ownedByFirst(3);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(available));
        int ownerBalance = game.getPlayer("owner").getBalance();
        GameEngine engine = engineBeforeLanding(game, 3);
        ActionResult result = engine.execute(ROLL);
        Debt debt = new Debt("payer", Optional.of("owner"), 4, Debt.Reason.RENT);
        assertEquals(Optional.of(debt), result.snapshot().debt());
        assertEquals(TurnPhase.DEBT, result.snapshot().phase());
        assertEquals(available, current(engine).getBalance());
        assertEquals(ownerBalance, result.snapshot().game().getPlayer("owner").getBalance());
        assertTrue(result.events().contains(new GameEvent.DebtCreated(debt)));
        assertFalse(result.events().stream().anyMatch(GameEvent.RentPaid.class::isInstance));
        assertFalse(result.events().stream().anyMatch(GameEvent.MoneyChanged.class::isInstance));
        assertAllCommandsRejected(engine);
    }

    @Test
    void shouldAllowRentEqualToAvailableMoney() {
        GameState game = ownedByFirst(3);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(4));
        GameEngine engine = landOn(game, 3);
        assertEquals(0, current(engine).getBalance());
        assertTrue(engine.getSnapshot().debt().isEmpty());
        engine.execute(END);
    }

    @Test
    void shouldRollbackWholeRollAndRandomOnRecipientOverflow() {
        GameState game = ownedByFirst(3).nextPlayer();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(Integer.MAX_VALUE)).nextPlayer();
        GameEngine engine = engineBeforeLanding(game, 3);
        GameSnapshot before = engine.getSnapshot();
        assertThrows(ArithmeticException.class, () -> engine.execute(ROLL));
        assertEquals(before, engine.getSnapshot());
        assertThrows(ArithmeticException.class, () -> engine.execute(ROLL));
        assertEquals(before, engine.getSnapshot());
    }

    @Test
    void shouldRestorePreviouslyUsedRandomSequenceAfterFailedExtraRoll() {
        GameState game = ownedByFirst(6).nextPlayer();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(Integer.MAX_VALUE)).nextPlayer();
        GameEngine engine = new GameEngine(game, 195023); // 1+1, затем 2+2
        ActionResult first = engine.execute(ROLL); // казна на клетке 2
        GameSnapshot before = engine.getSnapshot();
        assertEquals(1, before.consecutiveDoubles());
        assertEquals(new DiceRoll(1, 1), before.lastRoll().orElseThrow());
        assertThrows(ArithmeticException.class, () -> engine.execute(ROLL));
        assertEquals(before, engine.getSnapshot());
        assertThrows(ArithmeticException.class, () -> engine.execute(ROLL));
        assertEquals(before, engine.getSnapshot());
        assertFalse(first.events().stream().anyMatch(GameEvent.RentPaid.class::isInstance));
    }

    @Test
    void shouldBlockExtraRollWhileRentDebtIsUnresolved() {
        GameState game = ownedByFirst(6);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(2).withBalance(5));
        GameEngine engine = new GameEngine(game, 28398); // 2+2 → улица 6, аренда 6
        engine.execute(ROLL);
        assertEquals(1, engine.getSnapshot().consecutiveDoubles());
        assertEquals(TurnPhase.DEBT, engine.getSnapshot().phase());
        assertEquals(5, current(engine).getBalance());
        assertAllCommandsRejected(engine);
    }

    @Test
    void shouldRollbackSalaryOverflow() {
        GameState game = initialGame();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(Integer.MAX_VALUE));
        GameEngine engine = engineBeforeLanding(game, 1); // 38 + 3, прохождение старта
        GameSnapshot before = engine.getSnapshot();
        assertThrows(ArithmeticException.class, () -> engine.execute(ROLL));
        assertEquals(before, engine.getSnapshot());
    }

    @Test
    void shouldPreserveAllOldOwnershipSnapshotsAndProtectCollections() {
        GameState original = initialGame();
        GameState positioned = original.withCurrentPlayer(original.getCurrentPlayer().withPosition(3));
        GameState purchased = positioned.withPurchase(3);
        assertTrue(original.getOwner(3).isEmpty());
        assertTrue(positioned.getOwner(3).isEmpty());
        assertEquals(1440, purchased.getCurrentPlayer().getBalance());
        assertThrows(UnsupportedOperationException.class, () -> purchased.getProperties("owner").clear());
        assertEquals(1, purchased.getProperties("owner").size());
        assertEquals(0, purchased.getProperties("payer").size());
        GameState moved = purchased.withCurrentPlayer(purchased.getCurrentPlayer().withPosition(5));
        assertEquals("owner", moved.getOwner(3).orElseThrow().getId());
    }

    @Test
    void shouldRejectInvalidModelPurchasesWithoutModifyingSnapshot() {
        GameState game = initialGame();
        assertThrows(IllegalArgumentException.class, () -> game.withPurchase(0));
        assertThrows(IllegalArgumentException.class, () -> game.withPurchase(3));
        GameState owned = ownedByFirst(3);
        GameState positioned = owned.withCurrentPlayer(owned.getCurrentPlayer().withPosition(3));
        assertThrows(IllegalStateException.class, () -> positioned.withPurchase(3));
        assertEquals("owner", positioned.getOwner(3).orElseThrow().getId());
        assertEquals(1500, positioned.getCurrentPlayer().getBalance());
    }

    @Test
    void shouldValidateBalancesAndModelPaymentArguments() {
        GameState game = initialGame();
        assertThrows(IllegalArgumentException.class, () -> game.getCurrentPlayer().withBalance(-1));
        assertThrows(IllegalArgumentException.class, () -> game.payBank(0));
        assertThrows(IllegalArgumentException.class, () -> game.transferTo("payer", -1));
        assertThrows(IllegalArgumentException.class, () -> game.transferTo("owner", 1));
        assertThrows(IllegalArgumentException.class, () -> game.transferTo("missing", 1));
        assertThrows(IllegalStateException.class, () -> game.payBank(1501));
        assertThrows(IllegalStateException.class, () -> game.transferTo("payer", 1501));
        assertEquals(1500, game.getCurrentPlayer().getBalance());
        assertThrows(IndexOutOfBoundsException.class, () -> game.getOwner(40));
        assertThrows(IllegalArgumentException.class, () -> game.getProperties("missing"));
        assertThrows(NullPointerException.class, () -> game.hasMonopoly("owner", null));
    }

    @Test
    void shouldValidateDebtAndAuctionDescriptions() {
        assertThrows(IllegalArgumentException.class, () -> new Debt("", Optional.empty(), 10, Debt.Reason.TAX));
        assertThrows(IllegalArgumentException.class, () -> new Debt("a", Optional.of("a"), 10, Debt.Reason.RENT));
        assertThrows(IllegalArgumentException.class, () -> new Debt("a", Optional.of(" "), 10, Debt.Reason.RENT));
        assertThrows(IllegalArgumentException.class, () -> new Debt("a", Optional.empty(), 0, Debt.Reason.TAX));
        assertThrows(NullPointerException.class, () -> new Debt("a", null, 10, Debt.Reason.TAX));
        assertThrows(NullPointerException.class, () -> new Debt("a", Optional.empty(), 10, null));
        assertThrows(IllegalArgumentException.class, () -> new PendingAuction(40, "a"));
        assertThrows(IllegalArgumentException.class, () -> new PendingAuction(3, ""));
    }

    @Test
    void shouldReturnZeroForUnownedRentAndRejectNonProperty() {
        assertEquals(0, RentCalculator.calculate(initialGame(), 3, new DiceRoll(1, 2)));
        assertThrows(IllegalArgumentException.class,
                () -> RentCalculator.calculate(initialGame(), 0, new DiceRoll(1, 2)));
    }

    private void assertAllCommandsRejected(GameEngine engine) {
        GameSnapshot before = engine.getSnapshot();
        for (GameCommand command : List.of(ROLL, BUY, DECLINE, END)) {
            assertThrows(InvalidCommandException.class, () -> engine.execute(command));
            assertEquals(before, engine.getSnapshot());
        }
    }

    private void assertAllMovementRejected(GameEngine engine) {
        assertThrows(InvalidCommandException.class, () -> engine.execute(ROLL));
        assertThrows(InvalidCommandException.class, () -> engine.execute(END));
    }

    private GameState initialGame() {
        return new GameState(List.of(new Player("owner", "Анна"), new Player("payer", "Борис")));
    }

    private GameState ownedByFirst(int... propertyIndices) {
        GameState game = initialGame();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(10000));
        for (int index : propertyIndices) {
            game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(index)).withPurchase(index);
        }
        return game.nextPlayer();
    }

    private GameEngine engineBeforeLanding(GameState game, int index) {
        GameState positioned = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(Math.floorMod(index - 3, 40)));
        return new GameEngine(positioned, 7026);
    }

    private GameEngine landOn(GameState game, int index) {
        GameEngine engine = engineBeforeLanding(game, index);
        engine.execute(ROLL);
        return engine;
    }

    private Player current(GameEngine engine) {
        return engine.getSnapshot().game().getCurrentPlayer();
    }

}
