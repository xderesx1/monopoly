package monopoly.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import monopoly.command.GameCommand;
import monopoly.command.auction.RaiseBidCommand;
import monopoly.command.auction.WithdrawFromAuctionCommand;
import monopoly.command.finance.MortgageCommand;
import monopoly.command.finance.RedeemMortgageCommand;
import monopoly.command.property.BuildCommand;
import monopoly.command.property.BuyPropertyCommand;
import monopoly.command.property.DeclinePurchaseCommand;
import monopoly.command.property.SellAllBuildingsCommand;
import monopoly.command.property.SellBuildingCommand;
import monopoly.command.turn.EndTurnCommand;
import monopoly.command.turn.RollDiceCommand;
import monopoly.event.GameEvent;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.auction.Auction;
import monopoly.model.auction.AuctionBid;
import monopoly.model.auction.PendingAuction;
import monopoly.model.property.ColorGroup;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;
import monopoly.state.TurnState;
import monopoly.state.decision.AwaitingPurchaseState;
import monopoly.state.decision.DebtState;
import monopoly.state.turn.AwaitingRollState;
import monopoly.state.turn.ResolvingCellState;
import monopoly.state.turn.TurnEndState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class AuctionTest {
    private static final GameCommand ROLL = new RollDiceCommand();
    private static final GameCommand DECLINE = new DeclinePurchaseCommand();
    private static final GameCommand END = new EndTurnCommand();

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 6})
    void shouldStartAuctionWithAllPlayersIncludingDecliner(int count) {
        GameEngine engine = new GameEngine(players(count), 7026);
        engine.execute(ROLL);
        GameSnapshot offered = engine.getSnapshot();
        ActionResult result = engine.execute(DECLINE);
        Auction auction = result.snapshot().auction().orElseThrow();
        List<String> ids = players(count).stream().map(Player::getId).toList();
        assertEquals(ids, auction.getParticipants());
        assertEquals(ids, auction.getActiveParticipants());
        assertEquals(new PendingAuction(3, "p1"), auction.getRequest());
        assertTrue(auction.getBids().isEmpty());
        assertTrue(auction.getHighestBid().isEmpty());
        assertTrue(auction.getWithdrawnParticipants().isEmpty());
        assertFalse(auction.isFinished());
        assertEquals(TurnPhase.AWAITING_AUCTION, result.snapshot().phase());
        assertTrue(result.events().contains(new GameEvent.AuctionStarted(auction.getRequest(), ids)));
        assertTrue(result.snapshot().game().getOwner(3).isEmpty());
        assertEquals(1500, current(engine).getBalance());
        assertTrue(offered.auction().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(ints = {Integer.MIN_VALUE, -1, 0, 1, 9})
    void shouldRejectOpeningBidBelowTen(int amount) {
        assertRejected(startAuction(2), new RaiseBidCommand("p2", amount));
    }

    @ParameterizedTest
    @ValueSource(ints = {10, 11, 60, 1500})
    void shouldAcceptOpeningBidAndChargeOnlyOnCompletion(int amount) {
        GameEngine engine = startAuction(2);
        GameSnapshot before = engine.getSnapshot();
        ActionResult raised = engine.execute(new RaiseBidCommand("p2", amount));
        assertEquals(new AuctionBid("p2", amount), auction(engine).getHighestBid().orElseThrow());
        assertTrue(raised.events().contains(new GameEvent.AuctionBidRaised(3, new AuctionBid("p2", amount))));
        assertEquals(1500, game(engine).getPlayer("p2").getBalance());
        assertTrue(game(engine).getOwner(3).isEmpty());
        assertTrue(before.auction().orElseThrow().getBids().isEmpty());
        ActionResult finished = engine.execute(new WithdrawFromAuctionCommand("p1"));
        assertEquals(1500 - amount, game(engine).getPlayer("p2").getBalance());
        assertEquals(1500, current(engine).getBalance());
        assertEquals("p2", game(engine).getOwner(3).orElseThrow().getId());
        assertTrue(finished.events().contains(new GameEvent.AuctionFinished(3, Optional.of(new AuctionBid("p2", amount)))));
        assertTrue(finished.events().contains(new GameEvent.MoneyChanged("p2", -amount, GameEvent.MoneyReason.AUCTION_PURCHASE)));
        assertTrue(finished.events().contains(new GameEvent.PropertyPurchased("p2", 3, amount)));
        assertFalse(finished.events().stream().anyMatch(GameEvent.RentPaid.class::isInstance));
        assertEquals(TurnPhase.TURN_END, finished.snapshot().phase());
        assertTrue(finished.snapshot().auction().isEmpty());
        assertTrue(finished.snapshot().pendingAuction().isEmpty());
    }

    @Test
    void shouldLetDeclinerWinAfterOutbiddingOtherParticipants() {
        GameEngine engine = startAuction(3);
        engine.execute(new RaiseBidCommand("p3", 10));
        engine.execute(new RaiseBidCommand("p2", 40));
        engine.execute(new RaiseBidCommand("p1", 41));
        assertEquals(List.of(new AuctionBid("p3", 10), new AuctionBid("p2", 40), new AuctionBid("p1", 41)), auction(engine).getBids());
        engine.execute(new WithdrawFromAuctionCommand("p3"));
        engine.execute(new WithdrawFromAuctionCommand("p2"));
        assertEquals("p1", game(engine).getOwner(3).orElseThrow().getId());
        assertEquals(1459, current(engine).getBalance());
        assertEquals(1500, game(engine).getPlayer("p2").getBalance());
        assertEquals(1500, game(engine).getPlayer("p3").getBalance());
    }

    @ParameterizedTest
    @ValueSource(ints = {10, 119, 120})
    void shouldRejectBidNotExceedingCurrentMaximum(int amount) {
        GameEngine engine = startAuction(3);
        engine.execute(new RaiseBidCommand("p2", 120));
        assertRejected(engine, new RaiseBidCommand("p1", amount));
        engine.execute(new RaiseBidCommand("p1", 121));
        assertEquals(new AuctionBid("p1", 121), auction(engine).getHighestBid().orElseThrow());
    }

    @ParameterizedTest
    @CsvSource({"0,10", "9,10", "10,11", "1499,1500"})
    void shouldRejectBidAboveAvailableCash(int balance, int amount) {
        List<Player> players = List.of(new Player("p1", "Анна"), new Player("p2", "Борис").withBalance(balance));
        GameEngine engine = startAuction(players, 0, 7026);
        assertRejected(engine, new RaiseBidCommand("p2", amount));
        assertEquals(balance, game(engine).getPlayer("p2").getBalance());
        assertTrue(engine.getSnapshot().debt().isEmpty());
    }

    @Test
    void shouldNotAllowLeaderToRetractBidButAllowExitAfterBeingOutbid() {
        GameEngine engine = startAuction(3);
        engine.execute(new RaiseBidCommand("p1", 10));
        assertRejected(engine, new WithdrawFromAuctionCommand("p1"));
        engine.execute(new RaiseBidCommand("p2", 11));
        engine.execute(new WithdrawFromAuctionCommand("p1"));
        assertEquals(List.of("p2", "p3"), auction(engine).getActiveParticipants());
        assertEquals(1500, current(engine).getBalance());
    }

    @Test
    void shouldRejectRepeatedWithdrawalAndBidByWithdrawnParticipant() {
        GameEngine engine = startAuction(3);
        ActionResult withdrawn = engine.execute(new WithdrawFromAuctionCommand("p3"));
        assertTrue(withdrawn.events().contains(new GameEvent.AuctionParticipantWithdrawn(3, "p3")));
        assertRejected(engine, new WithdrawFromAuctionCommand("p3"));
        assertRejected(engine, new RaiseBidCommand("p3", 100));
        assertEquals(2, auction(engine).getActiveParticipants().size());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "missing"})
    void shouldRejectUnknownBidderAndWithdrawer(String id) {
        GameEngine engine = startAuction(3);
        assertRejected(engine, new RaiseBidCommand(id, 10));
        assertRejected(engine, new WithdrawFromAuctionCommand(id));
    }

    @Test
    void shouldFinishWithoutSaleWhenEveryoneWithdrawsWithoutBidding() {
        GameEngine engine = startAuction(2);
        engine.execute(new WithdrawFromAuctionCommand("p1"));
        assertEquals(TurnPhase.AWAITING_AUCTION, engine.getSnapshot().phase());
        assertTrue(auction(engine).getBids().isEmpty());
        ActionResult finished = engine.execute(new WithdrawFromAuctionCommand("p2"));
        assertTrue(finished.events().contains(new GameEvent.AuctionFinished(3, Optional.empty())));
        assertFalse(finished.events().stream().anyMatch(GameEvent.MoneyChanged.class::isInstance));
        assertFalse(finished.events().stream().anyMatch(GameEvent.PropertyPurchased.class::isInstance));
        assertTrue(game(engine).getOwner(3).isEmpty());
        assertEquals(1500, current(engine).getBalance());
        assertEquals(1500, game(engine).getPlayer("p2").getBalance());
        assertEquals(TurnPhase.TURN_END, finished.snapshot().phase());
        assertRejected(engine, new BuyPropertyCommand());
        engine.execute(END);
        assertEquals("p2", current(engine).getId());
    }

    @Test
    void shouldAllowLastRemainingParticipantToPlaceFirstBid() {
        GameEngine engine = startAuction(2);
        engine.execute(new WithdrawFromAuctionCommand("p2"));
        assertEquals(TurnPhase.AWAITING_AUCTION, engine.getSnapshot().phase());
        engine.execute(new RaiseBidCommand("p1", 10));
        assertEquals("p1", game(engine).getOwner(3).orElseThrow().getId());
        assertEquals(1490, current(engine).getBalance());
    }

    @Test
    void shouldAllowInsolventParticipantToWithdrawAndPrisonerToBid() {
        GameEngine empty = startAuction(List.of(new Player("p1", "А"), new Player("p2", "Б").withBalance(0)), 0, 7026);
        empty.execute(new WithdrawFromAuctionCommand("p2"));
        empty.execute(new WithdrawFromAuctionCommand("p1"));
        assertTrue(game(empty).getOwner(3).isEmpty());
        GameEngine prisoner = startAuction(List.of(new Player("p1", "А"), new Player("p2", "Б").sentToJail()), 0, 7026);
        prisoner.execute(new RaiseBidCommand("p2", 10));
        prisoner.execute(new WithdrawFromAuctionCommand("p1"));
        assertTrue(game(prisoner).getPlayer("p2").isInJail());
        assertEquals("p2", game(prisoner).getOwner(3).orElseThrow().getId());
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 12})
    void shouldAuctionEveryPropertyType(int index) {
        GameEngine engine = startAuction(players(2), index - 3, 7026);
        engine.execute(new RaiseBidCommand("p2", 10));
        engine.execute(new WithdrawFromAuctionCommand("p1"));
        assertEquals("p2", game(engine).getOwner(index).orElseThrow().getId());
        assertEquals(1490, game(engine).getPlayer("p2").getBalance());
        assertFalse(game(engine).isMortgaged(index));
    }

    @Test
    void shouldResumeOriginalPlayersExtraRollAfterAuction() {
        GameEngine engine = startAuction(players(2), 2, 28398); // 2+2 → улица 6
        engine.execute(new RaiseBidCommand("p2", 10));
        engine.execute(new WithdrawFromAuctionCommand("p1"));
        assertEquals("p1", current(engine).getId());
        assertEquals(6, current(engine).getPosition());
        assertEquals(1500, current(engine).getBalance());
        assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
        assertEquals(1, engine.getSnapshot().consecutiveDoubles());
        assertRejected(engine, END);
        engine.execute(ROLL);
        assertEquals(new DiceRoll(1, 2), engine.getSnapshot().lastRoll().orElseThrow());
        assertEquals(9, current(engine).getPosition());
        assertEquals(0, engine.getSnapshot().consecutiveDoubles());
    }

    @Test
    void shouldPreserveTurnAndRandomSequenceAfterOrdinaryAuction() {
        GameEngine engine = startAuction(2);
        engine.execute(new RaiseBidCommand("p2", 10));
        engine.execute(new RaiseBidCommand("p2", 11));
        engine.execute(new WithdrawFromAuctionCommand("p1"));
        assertEquals("p1", current(engine).getId());
        assertEquals(new DiceRoll(1, 2), engine.getSnapshot().lastRoll().orElseThrow());
        assertRejected(engine, ROLL);
        engine.execute(END);
        assertEquals("p2", current(engine).getId());
        engine.execute(ROLL);
        assertEquals(new DiceRoll(3, 6), engine.getSnapshot().lastRoll().orElseThrow());
    }

    @Test
    void shouldRejectAuctionCommandsOutsideAuctionAndAfterCompletion() {
        GameEngine before = new GameEngine(players(2), 7026);
        assertRejected(before, new RaiseBidCommand("p2", 10));
        assertRejected(before, new WithdrawFromAuctionCommand("p2"));
        before.execute(ROLL);
        assertRejected(before, new RaiseBidCommand("p2", 10));
        assertRejected(before, new WithdrawFromAuctionCommand("p2"));
        before.execute(DECLINE);
        before.execute(new RaiseBidCommand("p2", 10));
        before.execute(new WithdrawFromAuctionCommand("p1"));
        assertRejected(before, new RaiseBidCommand("p2", 11));
        assertRejected(before, new WithdrawFromAuctionCommand("p2"));
    }

    @Test
    void shouldBlockOtherCommandsDuringAuction() {
        GameEngine engine = startAuction(2);
        for (GameCommand command : List.of(ROLL, END, DECLINE, new BuyPropertyCommand(), new BuildCommand(3),
                new SellBuildingCommand(3), new SellAllBuildingsCommand(ColorGroup.BROWN),
                new MortgageCommand(3), new RedeemMortgageCommand(3))) {
            assertRejected(engine, command);
        }
        TurnContext context = new TurnContext(new GameState(players(2)), 7026);
        for (TurnState state : List.of(new AwaitingRollState(), new AwaitingPurchaseState(),
                new TurnEndState(), new DebtState(), new ResolvingCellState())) {
            List<Consumer<TurnContext>> forbidden = List.of(c -> state.raiseBid(c, "p2", 10),
                    c -> state.withdrawFromAuction(c, "p2"));
            for (Consumer<TurnContext> action : forbidden) {
                assertThrows(InvalidCommandException.class, () -> action.accept(context));
            }
        }
    }

    @Test
    void shouldHandleMaximumIntegerBidWithoutOverflow() {
        GameEngine engine = startAuction(List.of(new Player("p1", "А"),
                new Player("p2", "Б").withBalance(Integer.MAX_VALUE)), 0, 7026);
        engine.execute(new RaiseBidCommand("p2", Integer.MAX_VALUE));
        assertRejected(engine, new RaiseBidCommand("p1", Integer.MAX_VALUE));
        assertRejected(engine, new RaiseBidCommand("p1", Integer.MIN_VALUE));
        engine.execute(new WithdrawFromAuctionCommand("p1"));
        assertEquals(0, game(engine).getPlayer("p2").getBalance());
        assertEquals("p2", game(engine).getOwner(3).orElseThrow().getId());
    }

    @Test
    void shouldOpenFreshAuctionForLaterArrivalAfterNoSale() {
        GameEngine engine = startAuction(List.of(new Player("p1", "А"), new Player("p2", "Б").withPosition(34)), 0, 7026);
        engine.execute(new WithdrawFromAuctionCommand("p1"));
        engine.execute(new WithdrawFromAuctionCommand("p2"));
        engine.execute(END);
        engine.execute(ROLL); // 3+6, позиция 34 → 3
        assertEquals(3, current(engine).getPosition());
        engine.execute(DECLINE);
        assertEquals(List.of("p1", "p2"), auction(engine).getActiveParticipants());
        assertTrue(auction(engine).getBids().isEmpty());
        assertEquals("p2", auction(engine).getRequest().declinedByPlayerId());
    }

    @Test
    void shouldPreserveExistingBuildingsMortgagesAndMonopoliesOnSale() {
        GameState game = new GameState(players(2));
        for (int index : new int[]{1, 3, 12}) {
            game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(index)).withPurchase(index);
        }
        game = game.withBuilding(1).withMortgage(12);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(2));
        GameEngine engine = new GameEngine(game, 7026);
        engine.execute(ROLL); // дорога 5
        engine.execute(DECLINE);
        engine.execute(new RaiseBidCommand("p2", 20));
        engine.execute(new WithdrawFromAuctionCommand("p1"));
        assertEquals(1, game(engine).getBuildingLevel(1));
        assertEquals(31, game(engine).getBank().getAvailableHouses());
        assertEquals(12, game(engine).getBank().getAvailableHotels());
        assertTrue(game(engine).isMortgaged(12));
        assertTrue(game(engine).hasMonopoly("p1", ColorGroup.BROWN));
        assertEquals("p2", game(engine).getOwner(5).orElseThrow().getId());
    }

    @Test
    void shouldReproduceAuctionEventsAndOutcomeForSameCommands() {
        GameEngine first = new GameEngine(players(3), 7026);
        GameEngine second = new GameEngine(players(3), 7026);
        List<GameCommand> commands = List.of(ROLL, DECLINE, new RaiseBidCommand("p3", 10),
                new RaiseBidCommand("p1", 11), new WithdrawFromAuctionCommand("p2"),
                new WithdrawFromAuctionCommand("p3"), END, ROLL);
        for (GameCommand command : commands) {
            assertEquals(first.execute(command).events(), second.execute(command).events());
            assertEquals(first.getSnapshot().phase(), second.getSnapshot().phase());
            assertEquals(first.getSnapshot().lastRoll(), second.getSnapshot().lastRoll());
            for (String id : List.of("p1", "p2", "p3")) {
                assertEquals(game(first).getPlayer(id).getBalance(), game(second).getPlayer(id).getBalance());
                assertEquals(game(first).getPlayer(id).getPosition(), game(second).getPlayer(id).getPosition());
            }
        }
        assertEquals("p1", game(first).getOwner(3).orElseThrow().getId());
    }

    @Test
    void shouldProtectAuctionCollectionsAndEarlierSnapshots() {
        List<String> input = new ArrayList<>(List.of("p1", "p2", "p3"));
        Auction original = new Auction(new PendingAuction(3, "p1"), input);
        input.clear();
        Auction raised = original.withBid("p2", 10, 10);
        Auction withdrawn = raised.withoutParticipant("p3");
        assertEquals(3, original.getParticipants().size());
        assertTrue(original.getBids().isEmpty());
        assertTrue(raised.getWithdrawnParticipants().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> withdrawn.getParticipants().clear());
        assertThrows(UnsupportedOperationException.class, () -> withdrawn.getActiveParticipants().clear());
        assertThrows(UnsupportedOperationException.class, () -> withdrawn.getWithdrawnParticipants().clear());
        assertThrows(UnsupportedOperationException.class, () -> withdrawn.getBids().clear());
        Auction finished = withdrawn.withoutParticipant("p1");
        assertEquals(new AuctionBid("p2", 10), finished.getWinningBid().orElseThrow());
        assertThrows(IllegalStateException.class, () -> finished.withBid("p2", 11, 20));
        assertThrows(IllegalStateException.class, () -> finished.withoutParticipant("p2"));
        assertFalse(withdrawn.isFinished());
    }

    @Test
    void shouldSelectHighestBidWithComparatorAndRequireFinishedAuctionForTransfer() {
        Auction auction = new Auction(new PendingAuction(3, "p1"), List.of("p1", "p2", "p3"));
        auction = auction.withBid("p1", 10, 100).withBid("p3", 90, 100).withBid("p2", 91, 100);
        assertEquals(new AuctionBid("p2", 91), auction.getHighestBid().orElseThrow());
        assertTrue(auction.getWinningBid().isEmpty());
        GameState game = new GameState(players(3));
        Auction unfinished = auction;
        assertThrows(IllegalStateException.class, () -> game.withAuctionPurchase(unfinished));
        Auction finished = auction.withoutParticipant("p1").withoutParticipant("p3");
        GameState sold = game.withAuctionPurchase(finished);
        assertEquals(1409, sold.getPlayer("p2").getBalance());
        assertEquals("p1", sold.getCurrentPlayer().getId());
        assertEquals(0, sold.getPlayer("p2").getPosition());
        assertTrue(game.getOwner(3).isEmpty());
        assertThrows(IllegalStateException.class, () -> sold.withAuctionPurchase(finished));
        GameState poor = game.nextPlayer().withCurrentPlayer(game.getPlayer("p2").withBalance(90)).nextPlayer().nextPlayer();
        assertThrows(IllegalStateException.class, () -> poor.withAuctionPurchase(finished));
        assertTrue(poor.getOwner(3).isEmpty());
    }

    @Test
    void shouldValidateAuctionAndBidArguments() {
        PendingAuction request = new PendingAuction(3, "p1");
        List<List<String>> invalid = Arrays.asList(null, List.of(), List.of("p1", "p1"),
                List.of("p2"), List.of("p1", " "), Arrays.asList("p1", null));
        for (List<String> ids : invalid) {
            assertThrows(IllegalArgumentException.class, () -> new Auction(request, ids));
        }
        assertThrows(NullPointerException.class, () -> new Auction(null, List.of("p1")));
        assertThrows(IllegalArgumentException.class, () -> new AuctionBid(" ", 10));
        assertThrows(IllegalArgumentException.class, () -> new AuctionBid("p1", 9));
        Auction auction = new Auction(request, List.of("p1", "p2"));
        assertThrows(IllegalArgumentException.class, () -> auction.withBid("p1", 10, -1));
        assertThrows(IllegalArgumentException.class, () -> auction.withoutParticipant(null));
        Auction noSale = auction.withoutParticipant("p1").withoutParticipant("p2");
        assertTrue(noSale.isFinished());
        assertTrue(noSale.getWinningBid().isEmpty());
        assertThrows(IllegalStateException.class, () -> new GameState(players(2)).withAuctionPurchase(noSale));
    }

    private void assertRejected(GameEngine engine, GameCommand command) {
        GameSnapshot before = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(command));
        assertEquals(before, engine.getSnapshot());
    }

    private List<Player> players(int count) {
        return IntStream.rangeClosed(1, count).mapToObj(index -> new Player("p" + index, "Игрок " + index)).toList();
    }

    private GameEngine startAuction(int count) {
        return startAuction(players(count), 0, 7026);
    }

    private GameEngine startAuction(List<Player> players, int position, long seed) {
        GameState game = new GameState(players);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(position));
        GameEngine engine = new GameEngine(game, seed);
        engine.execute(ROLL);
        engine.execute(DECLINE);
        return engine;
    }

    private GameState game(GameEngine engine) {
        return engine.getSnapshot().game();
    }

    private Player current(GameEngine engine) {
        return game(engine).getCurrentPlayer();
    }

    private Auction auction(GameEngine engine) {
        return engine.getSnapshot().auction().orElseThrow();
    }
}
