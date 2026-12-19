package monopoly.bot;

import java.util.List;
import monopoly.command.GameCommand;
import monopoly.command.auction.RaiseBidCommand;
import monopoly.command.auction.WithdrawFromAuctionCommand;
import monopoly.command.finance.DeclareBankruptcyCommand;
import monopoly.command.finance.KeepInheritedMortgageCommand;
import monopoly.command.finance.MortgageCommand;
import monopoly.command.finance.RedeemMortgageCommand;
import monopoly.command.property.BuyPropertyCommand;
import monopoly.command.property.DeclinePurchaseCommand;
import monopoly.command.property.SellAllBuildingsCommand;
import monopoly.command.turn.EndTurnCommand;
import monopoly.command.turn.RollDiceCommand;
import monopoly.engine.GameEngine;
import monopoly.engine.GameSnapshot;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.property.ColorGroup;
import monopoly.state.TurnPhase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static monopoly.bot.PurchaseStrategy.AGGRESSIVE;
import static monopoly.bot.PurchaseStrategy.CAUTIOUS;
import static org.junit.jupiter.api.Assertions.*;

class PurchaseStrategyTest {
    private static final long SEED = 7026L; // Первый бросок 1 + 2.

    @Test
    void shouldMakeDifferentPurchaseDecisionsWithoutChangingSnapshot() {
        GameEngine engine = offer(200, 1500);
        GameSnapshot snapshot = engine.getSnapshot();

        assertInstanceOf(DeclinePurchaseCommand.class, CAUTIOUS.chooseCommand(snapshot, "p1"));
        GameCommand purchase = AGGRESSIVE.chooseCommand(snapshot, "p1");
        assertInstanceOf(BuyPropertyCommand.class, purchase);
        assertEquals(snapshot, engine.getSnapshot());

        engine.execute(purchase);
        assertEquals(140, engine.getSnapshot().game().getPlayer("p1").getBalance());
        assertEquals("p1", engine.getSnapshot().game().getOwner(3).orElseThrow().getId());
    }

    @ParameterizedTest
    @CsvSource({"CAUTIOUS,359,false", "CAUTIOUS,360,true", "AGGRESSIVE,159,false", "AGGRESSIVE,160,true"})
    void shouldRespectPurchaseReserve(PurchaseStrategy strategy, int cash, boolean buys) {
        GameSnapshot snapshot = offer(cash, 1500).getSnapshot();
        GameCommand command = strategy.chooseCommand(snapshot, "p1");
        Class<? extends GameCommand> expected = buys ? BuyPropertyCommand.class : DeclinePurchaseCommand.class;
        assertEquals(expected, command.getClass());
    }

    @Test
    void shouldAcceptSeventyPercentButOnlyAggressiveStrategyGoesHigher() {
        GameEngine engine = startAuction(1500);
        engine.execute(new RaiseBidCommand("p1", 41));
        assertEquals(new RaiseBidCommand("p2", 42), CAUTIOUS.chooseCommand(engine.getSnapshot(), "p2"));

        engine = startAuction(1500);
        engine.execute(new RaiseBidCommand("p1", 42));
        GameSnapshot snapshot = engine.getSnapshot();
        assertEquals(new WithdrawFromAuctionCommand("p2"), CAUTIOUS.chooseCommand(snapshot, "p2"));
        GameCommand bid = AGGRESSIVE.chooseCommand(snapshot, "p2");
        assertEquals(new RaiseBidCommand("p2", 43), bid);
        engine.execute(bid);
        assertEquals(43, engine.getSnapshot().auction().orElseThrow().getHighestBid().orElseThrow().amount());
    }

    @ParameterizedTest
    @CsvSource({"9,false", "109,false", "110,true"})
    void shouldUseBidderBalanceAndPreserveReserveAtOpeningBid(int cash, boolean bids) {
        GameSnapshot snapshot = startAuction(cash).getSnapshot();
        GameCommand expected = bids ? new RaiseBidCommand("p2", 10) : new WithdrawFromAuctionCommand("p2");
        assertEquals(expected, AGGRESSIVE.chooseCommand(snapshot, "p2"));
    }

    @Test
    void shouldDeclineBidAboveIntegerLimitAndRejectLeaderAsDecisionMaker() {
        GameEngine engine = offer(Integer.MAX_VALUE, Integer.MAX_VALUE);
        engine.execute(new DeclinePurchaseCommand());
        engine.execute(new RaiseBidCommand("p1", Integer.MAX_VALUE));
        GameSnapshot snapshot = engine.getSnapshot();
        assertEquals(new WithdrawFromAuctionCommand("p2"), AGGRESSIVE.chooseCommand(snapshot, "p2"));
        assertThrows(IllegalArgumentException.class, () -> CAUTIOUS.chooseCommand(snapshot, "p1"));
    }

    @Test
    void shouldRollFromJailAndEndTurnAfterFailedAttempt() {
        GameState game = new GameState(List.of(new Player("p1", "Анна").sentToJail(), new Player("p2", "Борис")));
        GameEngine engine = new GameEngine(game, SEED);
        GameCommand roll = CAUTIOUS.chooseCommand(engine.getSnapshot(), "p1");
        assertInstanceOf(RollDiceCommand.class, roll);
        engine.execute(roll);
        assertTrue(engine.getSnapshot().game().getPlayer("p1").isInJail());
        assertInstanceOf(EndTurnCommand.class, AGGRESSIVE.chooseCommand(engine.getSnapshot(), "p1"));
    }

    @Test
    void shouldSellBuildingsThenMortgageUntilTaxDebtIsPaid() {
        GameState game = at(initial(140, 1500), 1).withPurchase(1);
        game = at(game, 3).withPurchase(3);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(210)).withBuilding(1);
        GameEngine engine = new GameEngine(at(game, 1), SEED);
        engine.execute(new RollDiceCommand()); // Налог 200, наличные 160.

        GameSnapshot debt = engine.getSnapshot();
        assertEquals(TurnPhase.DEBT, debt.phase());
        assertThrows(IllegalArgumentException.class, () -> CAUTIOUS.chooseCommand(debt, "p2"));
        GameCommand sell = CAUTIOUS.chooseCommand(debt, "p1");
        assertEquals(new SellAllBuildingsCommand(ColorGroup.BROWN), sell);
        engine.execute(sell);

        GameCommand mortgage = AGGRESSIVE.chooseCommand(engine.getSnapshot(), "p1");
        assertInstanceOf(MortgageCommand.class, mortgage);
        engine.execute(mortgage);
        assertTrue(engine.getSnapshot().debt().isEmpty());
        assertEquals(15, engine.getSnapshot().game().getPlayer("p1").getBalance());
    }

    @Test
    void shouldDeclareBankruptcyIfThereIsNoPropertyAndStopChoosingAfterGameOver() {
        GameState game = new GameState(List.of(new Player("p1", "Анна").withBalance(0), new Player("p2", "Борис")));
        GameEngine engine = new GameEngine(at(game, 1), SEED);
        engine.execute(new RollDiceCommand());
        GameCommand bankruptcy = CAUTIOUS.chooseCommand(engine.getSnapshot(), "p1");
        assertInstanceOf(DeclareBankruptcyCommand.class, bankruptcy);
        engine.execute(bankruptcy);
        assertEquals(TurnPhase.GAME_OVER, engine.getSnapshot().phase());
        assertThrows(IllegalStateException.class, () -> CAUTIOUS.chooseCommand(engine.getSnapshot(), "p2"));
    }

    @ParameterizedTest
    @CsvSource({"82,false", "83,true"})
    void shouldUseRecipientsBalanceForInheritedMortgage(int recipientCash, boolean redeems) {
        GameState game = at(initial(1500, 1500), 12).withPurchase(12).withMortgage(12)
                .withCurrentPlayerId("p3");
        game = at(game, 3).withPurchase(3);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(recipientCash)).withCurrentPlayerId("p1");
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0));
        GameEngine engine = new GameEngine(at(game, 0), SEED);
        engine.execute(new RollDiceCommand());
        engine.execute(new DeclareBankruptcyCommand());
        GameSnapshot snapshot = engine.getSnapshot();
        assertEquals(TurnPhase.MORTGAGE_INHERITANCE, snapshot.phase());
        assertEquals("p2", snapshot.game().getCurrentPlayer().getId());
        GameCommand expected = redeems ? new RedeemMortgageCommand(12) : new KeepInheritedMortgageCommand(12);
        GameCommand choice = AGGRESSIVE.chooseCommand(snapshot, "p3");
        assertEquals(expected, choice);
        engine.execute(choice);
        assertEquals(!redeems, engine.getSnapshot().game().isMortgaged(12));
        assertEquals("p2", engine.getSnapshot().game().getCurrentPlayer().getId());
    }

    private GameEngine startAuction(int bidderCash) {
        GameEngine engine = offer(1500, bidderCash);
        engine.execute(new DeclinePurchaseCommand());
        return engine;
    }

    private GameEngine offer(int currentCash, int bidderCash) {
        GameEngine engine = new GameEngine(initial(currentCash, bidderCash), SEED);
        engine.execute(new RollDiceCommand());
        assertEquals(TurnPhase.AWAITING_PURCHASE, engine.getSnapshot().phase());
        return engine;
    }

    private GameState initial(int currentCash, int secondCash) {
        return new GameState(List.of(new Player("p1", "Анна").withBalance(currentCash),
                new Player("p2", "Борис").withBalance(secondCash), new Player("p3", "Виктор")));
    }

    private GameState at(GameState game, int index) {
        return game.withCurrentPlayer(game.getCurrentPlayer().withPosition(index));
    }
}
