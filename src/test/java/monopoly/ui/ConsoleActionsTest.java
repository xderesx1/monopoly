package monopoly.ui;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import monopoly.command.GameCommand;
import monopoly.command.auction.RaiseBidCommand;
import monopoly.command.auction.WithdrawFromAuctionCommand;
import monopoly.command.finance.DeclareBankruptcyCommand;
import monopoly.command.finance.KeepInheritedMortgageCommand;
import monopoly.command.finance.MortgageCommand;
import monopoly.command.finance.RedeemMortgageCommand;
import monopoly.command.property.BuildCommand;
import monopoly.command.property.BuyPropertyCommand;
import monopoly.command.property.DeclinePurchaseCommand;
import monopoly.command.property.SellAllBuildingsCommand;
import monopoly.command.property.SellBuildingCommand;
import monopoly.command.turn.EndTurnCommand;
import monopoly.command.turn.PayJailFineCommand;
import monopoly.command.turn.RollDiceCommand;
import monopoly.command.turn.UseJailCardCommand;
import monopoly.engine.GameEngine;
import monopoly.engine.GameSnapshot;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.auction.Auction;
import monopoly.model.auction.PendingAuction;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.model.finance.MortgageInheritance;
import monopoly.state.TurnPhase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class ConsoleActionsTest {
    private final ConsoleActions menu = new ConsoleActions();

    @Test
    void shouldOfferOnlyRollInitiallyAndLeaveRandomUntouched() {
        GameEngine engine = new GameEngine(initial(), 7026);
        GameSnapshot original = engine.getSnapshot();
        assertEquals(List.of(RollDiceCommand.class), types(original));
        menu.available(original);
        assertEquals(original, engine.getSnapshot());
        engine.execute(new RollDiceCommand());
        assertEquals(new DiceRoll(1, 2), engine.getSnapshot().lastRoll().orElseThrow());
    }

    @Test
    void shouldRequirePurchaseDecisionBeforeEndingTurn() {
        GameEngine engine = new GameEngine(initial(), 7026);
        engine.execute(new RollDiceCommand());
        assertEquals(List.of(BuyPropertyCommand.class, DeclinePurchaseCommand.class), types(engine.getSnapshot()));
        engine.execute(new BuyPropertyCommand());
        assertEquals(List.of(EndTurnCommand.class, MortgageCommand.class), types(engine.getSnapshot()));
    }

    @Test
    void shouldHideUnaffordablePurchase() {
        GameState game = initial();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0));
        GameEngine engine = new GameEngine(game, 7026);
        engine.execute(new RollDiceCommand());
        assertEquals(List.of(DeclinePurchaseCommand.class), types(engine.getSnapshot()));
    }

    @Test
    void shouldOfferAdditionalRollAfterDoubleOncePurchaseResolved() {
        GameEngine engine = new GameEngine(initial(), 28398);
        engine.execute(new RollDiceCommand()); // налог, дубль 2+2
        assertTrue(types(engine.getSnapshot()).contains(RollDiceCommand.class));
        assertFalse(types(engine.getSnapshot()).contains(EndTurnCommand.class));
    }

    @Test
    void shouldHideBuildWithoutMonopolyAndShowOnlyOwnedMortgage() {
        GameSnapshot snapshot = new GameEngine(owned(1), 7026).getSnapshot();
        assertEquals(List.of(RollDiceCommand.class, MortgageCommand.class), types(snapshot));
        MortgageCommand command = (MortgageCommand) commands(snapshot).get(1);
        assertEquals(1, command.propertyIndex());
    }

    @Test
    void shouldRespectEvenBuildingAndSellingInMenuWithoutMutatingGame() {
        GameState game = owned(1, 3).withBuilding(1);
        GameSnapshot snapshot = new GameEngine(game, 7026).getSnapshot();
        assertEquals(List.of(3), commands(snapshot).stream().filter(BuildCommand.class::isInstance)
                .map(BuildCommand.class::cast).map(BuildCommand::propertyIndex).toList());
        assertEquals(List.of(1), commands(snapshot).stream().filter(SellBuildingCommand.class::isInstance)
                .map(SellBuildingCommand.class::cast).map(SellBuildingCommand::propertyIndex).toList());
        assertTrue(types(snapshot).contains(SellAllBuildingsCommand.class));
        assertFalse(types(snapshot).contains(MortgageCommand.class));
        assertEquals(1, game.getBuildingLevel(1));
        assertEquals(0, game.getBuildingLevel(3));
        assertEquals(31, game.getBank().getAvailableHouses());
    }

    @Test
    void shouldOfferHotelAndHideFurtherConstructionAfterHotel() {
        GameState game = owned(1, 3);
        for (int i = 0; i < 4; i++) {
            game = game.withBuilding(1).withBuilding(3);
        }
        GameSnapshot snapshot = new GameEngine(game, 7026).getSnapshot();
        assertTrue(menu.available(snapshot).stream().anyMatch(group -> group.choices().stream().anyMatch(c -> c.label().contains("отель"))));
        game = game.withBuilding(1);
        assertEquals(List.of(3), commands(new GameEngine(game, 7026).getSnapshot()).stream()
                .filter(BuildCommand.class::isInstance).map(BuildCommand.class::cast).map(BuildCommand::propertyIndex).toList());
    }

    @Test
    void shouldHideBuildWhenCashInsufficient() {
        GameState game = owned(1, 3);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(49));
        assertFalse(types(new GameEngine(game, 7026).getSnapshot()).contains(BuildCommand.class));
    }

    @Test
    void shouldHideMortgagedPropertyAndUnaffordableRedemption() {
        GameState game = owned(1).withMortgage(1);
        assertTrue(types(new GameEngine(game, 7026).getSnapshot()).contains(RedeemMortgageCommand.class));
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0));
        assertEquals(List.of(RollDiceCommand.class), types(new GameEngine(game, 7026).getSnapshot()));
    }

    @Test
    void shouldAllowOnlyLegalJailExitChoices() {
        GameState game = initial();
        game = game.withCurrentPlayer(game.getCurrentPlayer().sentToJail());
        GameSnapshot withCard = snapshot(game, TurnPhase.AWAITING_ROLL, Optional.empty(), Optional.empty(),
                Map.of(DeckType.CHANCE, "p1", DeckType.COMMUNITY_CHEST, "p2"), Optional.empty());
        assertEquals(List.of(RollDiceCommand.class, PayJailFineCommand.class, UseJailCardCommand.class), types(withCard));
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(49));
        assertEquals(List.of(RollDiceCommand.class), types(new GameEngine(game, 7026).getSnapshot()));
        assertFalse(types(new GameEngine(initial(), 7026).getSnapshot()).contains(PayJailFineCommand.class));
    }

    @Test
    void shouldUseActualDebtorForLiquidationWhenDifferentFromCurrentPlayer() {
        GameState game = owned(1).withCurrentPlayerId("p2");
        game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(5)).withPurchase(5).withCurrentPlayerId("p1");
        Debt debt = new Debt("p2", Optional.of("p1"), 500, Debt.Reason.CARD);
        GameSnapshot snapshot = snapshot(game, TurnPhase.DEBT, Optional.of(debt), Optional.empty(), Map.of(), Optional.empty());
        assertEquals("p2", menu.financialPlayer(snapshot));
        assertEquals(List.of(DeclareBankruptcyCommand.class, MortgageCommand.class), types(snapshot));
        assertEquals(5, commands(snapshot).stream().filter(MortgageCommand.class::isInstance)
                .map(MortgageCommand.class::cast).findFirst().orElseThrow().propertyIndex());
    }

    @Test
    void shouldOfferSalesAndMortgageButNoSpendingInDebt() {
        GameState game = owned(1, 3, 5).withBuilding(1);
        GameSnapshot snapshot = snapshot(game, TurnPhase.DEBT,
                Optional.of(new Debt("p1", Optional.empty(), 2000, Debt.Reason.TAX)), Optional.empty(), Map.of(), Optional.empty());
        assertTrue(types(snapshot).containsAll(List.of(DeclareBankruptcyCommand.class, SellBuildingCommand.class,
                SellAllBuildingsCommand.class, MortgageCommand.class)));
        assertFalse(types(snapshot).contains(BuildCommand.class));
        assertFalse(types(snapshot).contains(RollDiceCommand.class));
        assertFalse(types(snapshot).contains(RedeemMortgageCommand.class));
    }

    @Test
    void shouldOfferOnlyHeadInheritedMortgageAndUseRecipient() {
        GameState game = owned(1, 3).withMortgage(1).withMortgage(3).withCurrentPlayerId("p2");
        GameSnapshot snapshot = snapshot(game, TurnPhase.MORTGAGE_INHERITANCE, Optional.empty(), Optional.empty(), Map.of(),
                Optional.of(new MortgageInheritance("p1", List.of(1, 3))));
        assertEquals("p1", menu.financialPlayer(snapshot));
        assertEquals(List.of(KeepInheritedMortgageCommand.class, RedeemMortgageCommand.class), types(snapshot));
        assertEquals(1, ((RedeemMortgageCommand) commands(snapshot).get(1)).propertyIndex());
    }

    @Test
    void shouldFilterAuctionParticipantsAndLeaderWithdrawal() {
        GameState game = new GameState(List.of(new Player("p1", "А"), new Player("p2", "Б"), new Player("p3", "В").withBalance(9)));
        Auction auction = new Auction(new PendingAuction(1, "p1"), List.of("p1", "p2", "p3"));
        GameSnapshot snapshot = snapshot(game, TurnPhase.AWAITING_AUCTION, Optional.empty(), Optional.of(auction), Map.of(), Optional.empty());
        assertEquals(2, commands(snapshot).stream().filter(RaiseBidCommand.class::isInstance).count());
        assertEquals(3, commands(snapshot).stream().filter(WithdrawFromAuctionCommand.class::isInstance).count());
        auction = auction.withBid("p1", 10, 1500).withoutParticipant("p3");
        snapshot = snapshot(game, TurnPhase.AWAITING_AUCTION, Optional.empty(), Optional.of(auction), Map.of(), Optional.empty());
        assertEquals(List.of("p2"), commands(snapshot).stream().filter(WithdrawFromAuctionCommand.class::isInstance)
                .map(WithdrawFromAuctionCommand.class::cast).map(WithdrawFromAuctionCommand::playerId).toList());
        assertTrue(commands(snapshot).stream().filter(RaiseBidCommand.class::isInstance).map(RaiseBidCommand.class::cast).allMatch(c -> c.amount() == 11));
        assertFalse(types(snapshot).contains(RollDiceCommand.class));
        assertFalse(types(snapshot).contains(MortgageCommand.class));
    }

    @Test
    void shouldNotOverflowMinimumBid() {
        GameState game = initial();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(Integer.MAX_VALUE));
        Auction auction = new Auction(new PendingAuction(1, "p1"), List.of("p1", "p2"))
                .withBid("p1", Integer.MAX_VALUE, Integer.MAX_VALUE);
        GameSnapshot snapshot = snapshot(game, TurnPhase.AWAITING_AUCTION, Optional.empty(), Optional.of(auction), Map.of(), Optional.empty());
        assertEquals(List.of(WithdrawFromAuctionCommand.class), types(snapshot));
    }

    @ParameterizedTest
    @EnumSource(value = TurnPhase.class, names = {"GAME_OVER", "RESOLVING_CELL"})
    void shouldHaveNoCommandsWhenGameOverOrCellResolving(TurnPhase phase) {
        assertTrue(menu.available(snapshot(owned(1, 3), phase, Optional.empty(), Optional.empty(), Map.of(), Optional.empty())).isEmpty());
    }

    private List<GameCommand> commands(GameSnapshot snapshot) {
        return menu.available(snapshot).stream().flatMap(g -> g.choices().stream()).map(ConsoleActions.Choice::command).toList();
    }

    private List<Class<?>> types(GameSnapshot snapshot) {
        return commands(snapshot).stream().<Class<?>>map(Object::getClass).toList();
    }

    private GameState initial() {
        return new GameState(List.of(new Player("p1", "А"), new Player("p2", "Б")));
    }

    private GameState owned(int... indices) {
        GameState game = initial();
        for (int index : indices) {
            game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(index)).withPurchase(index);
        }
        return game.withCurrentPlayer(game.getCurrentPlayer().withPosition(0));
    }

    private GameSnapshot snapshot(GameState game, TurnPhase phase, Optional<Debt> debt, Optional<Auction> auction,
                                  Map<DeckType, String> holders, Optional<MortgageInheritance> inheritance) {
        return new GameSnapshot(game, phase, 0, Optional.empty(), debt, Optional.empty(), auction,
                Map.of(), holders, List.of(), List.of(), inheritance, List.of());
    }
}
