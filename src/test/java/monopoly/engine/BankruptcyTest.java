package monopoly.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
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
import monopoly.event.GameEvent;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.auction.PendingAuction;
import monopoly.model.card.Card;
import monopoly.model.card.Deck;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.model.property.ColorGroup;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class BankruptcyTest {
    private static final GameCommand ROLL = new RollDiceCommand();
    private static final GameCommand END = new EndTurnCommand();
    private static final GameCommand BANKRUPT = new DeclareBankruptcyCommand();

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void shouldPayJailFineBeforeAnyAttemptAndThenRollNormally(int failedAttempts) {
        GameState game = initial(2);
        Player prisoner = game.getCurrentPlayer().sentToJail();
        for (int attempt = 0; attempt < failedAttempts; attempt++) {
            prisoner = prisoner.afterFailedJailAttempt();
        }
        GameEngine engine = new GameEngine(game.withCurrentPlayer(prisoner), 28398); // 2+2
        ActionResult paid = engine.execute(new PayJailFineCommand());
        assertEquals(1450, current(engine).getBalance());
        assertFalse(current(engine).isInJail());
        assertEquals(0, current(engine).getJailAttempts());
        assertEquals(10, current(engine).getPosition());
        assertEquals(TurnPhase.AWAITING_ROLL, paid.snapshot().phase());
        assertTrue(paid.snapshot().lastRoll().isEmpty());
        engine.execute(ROLL);
        assertEquals(new DiceRoll(2, 2), engine.getSnapshot().lastRoll().orElseThrow());
        assertEquals(14, current(engine).getPosition());
        assertEquals(1, engine.getSnapshot().consecutiveDoubles());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 49})
    void shouldRejectVoluntaryFineWithoutCashAndKeepRollAvailable(int balance) {
        GameState game = initial(2);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(balance).sentToJail());
        GameEngine engine = new GameEngine(game, 28398);
        assertRejected(engine, new PayJailFineCommand());
        assertTrue(engine.getSnapshot().debt().isEmpty());
        engine.execute(ROLL); // дубль освобождает без оплаты
        assertFalse(current(engine).isInJail());
        assertEquals(balance, current(engine).getBalance());
        assertEquals(0, engine.getSnapshot().consecutiveDoubles());
        assertRejected(engine, ROLL);
    }

    @Test
    void shouldAcceptExactJailFineAndRejectFineForVisitor() {
        GameState game = initial(2);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(50).sentToJail());
        GameEngine engine = new GameEngine(game, 7026);
        engine.execute(new PayJailFineCommand());
        assertEquals(0, current(engine).getBalance());
        assertRejected(engine, new PayJailFineCommand());
        GameState visitor = initial(2);
        visitor = visitor.withCurrentPlayer(visitor.getCurrentPlayer().withPosition(7));
        GameEngine visiting = new GameEngine(visitor, 7026);
        visiting.execute(ROLL); // посещение клетки 10
        assertFalse(current(visiting).isInJail());
        assertRejected(visiting, new PayJailFineCommand());
    }

    @Test
    void shouldRecordThirdFailureAndRequireMandatoryPaymentOrBankruptcy() {
        GameState game = initial(2);
        Player prisoner = game.getCurrentPlayer().withBalance(0).sentToJail()
                .afterFailedJailAttempt().afterFailedJailAttempt();
        GameEngine engine = new GameEngine(game.withCurrentPlayer(prisoner), 7026);
        ActionResult failed = engine.execute(ROLL); // третья неудача 1+2
        assertEquals(3, current(engine).getJailAttempts());
        assertTrue(failed.events().contains(new GameEvent.JailAttemptFailed("p1", 3)));
        assertEquals(TurnPhase.DEBT, failed.snapshot().phase());
        assertEquals(50, failed.snapshot().debt().orElseThrow().amount());
        assertRejected(engine, ROLL);
        assertRejected(engine, new PayJailFineCommand());
        engine.execute(BANKRUPT);
        assertEquals(TurnPhase.GAME_OVER, engine.getSnapshot().phase());
    }

    @Test
    void shouldSellBuildingsAndTransferEntireEstateToCreditor() {
        GameState game = own(initial(3), "p1", 1, 3).withBuilding(1).withBuilding(3);
        game = own(game, "p2", 21).withCurrentPlayerId("p1");
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(7).withPosition(18));
        GameEngine engine = new GameEngine(game, 7026);
        engine.execute(ROLL); // долг по аренде 18
        GameSnapshot before = engine.getSnapshot();
        int creditorBalance = before.game().getPlayer("p2").getBalance();
        ActionResult result = engine.execute(BANKRUPT);
        assertEquals(0, game(engine).getPlayer("p1").getBalance());
        assertEquals(creditorBalance + 57, game(engine).getPlayer("p2").getBalance());
        assertEquals(32, game(engine).getBank().getAvailableHouses());
        assertEquals(0, game(engine).getBuildingLevel(1));
        assertEquals("p2", game(engine).getOwner(1).orElseThrow().getId());
        assertEquals("p2", game(engine).getOwner(3).orElseThrow().getId());
        assertTrue(game(engine).getProperties("p1").isEmpty());
        assertEquals(List.of("p2", "p3"), game(engine).getActivePlayers().stream().map(Player::getId).toList());
        assertEquals("p2", current(engine).getId());
        assertEquals(TurnPhase.AWAITING_ROLL, result.snapshot().phase());
        assertTrue(result.events().contains(new GameEvent.PlayerBankrupt(before.debt().orElseThrow(), 57, List.of(1, 3))));
        assertEquals(1, before.game().getBuildingLevel(1));
        assertEquals(30, before.game().getBank().getAvailableHouses());
        assertFalse(before.game().isBankrupt("p1"));
    }

    @Test
    void shouldOfferInheritedMortgageDecisionAndPreserveNextPlayersTurn() {
        GameState game = rentEstate(3, "p3", 12);
        game = game.withCurrentPlayerId("p1").withMortgage(12);
        game = setBalance(game, "p3", 100).withCurrentPlayerId("p1");
        GameEngine engine = rentDebtor(game);
        engine.execute(BANKRUPT);
        assertEquals(TurnPhase.MORTGAGE_INHERITANCE, engine.getSnapshot().phase());
        assertEquals("p3", engine.getSnapshot().mortgageInheritance().orElseThrow().ownerId());
        assertEquals("p2", current(engine).getId());
        assertTrue(game(engine).isMortgaged(12));
        assertRejected(engine, ROLL);
        assertRejected(engine, END);
        assertRejected(engine, new KeepInheritedMortgageCommand(5));
        ActionResult kept = engine.execute(new KeepInheritedMortgageCommand(12));
        assertEquals(92, game(engine).getPlayer("p3").getBalance());
        assertTrue(kept.events().contains(new GameEvent.InheritedMortgageKept("p3", 12, 8)));
        assertEquals(TurnPhase.AWAITING_ROLL, kept.snapshot().phase());
        assertEquals("p2", current(engine).getId());
        assertTrue(kept.snapshot().lastRoll().isEmpty());
        assertTrue(kept.snapshot().mortgageInheritance().isEmpty());
    }

    @Test
    void shouldRedeemInheritedMortgageOrKeepAndPayInterestAgainOnLaterRedemption() {
        GameState game = rentEstate(3, "p2", 12).withCurrentPlayerId("p1").withMortgage(12);
        game = setBalance(game, "p2", 100).withCurrentPlayerId("p1");
        GameEngine immediate = rentDebtor(game);
        immediate.execute(BANKRUPT);
        immediate.execute(new RedeemMortgageCommand(12));
        assertFalse(game(immediate).isMortgaged(12));
        assertEquals(17, game(immediate).getPlayer("p2").getBalance());
        GameEngine kept = rentDebtor(game);
        kept.execute(BANKRUPT);
        kept.execute(new KeepInheritedMortgageCommand(12));
        kept.execute(new RedeemMortgageCommand(12));
        assertFalse(game(kept).isMortgaged(12));
        assertEquals(9, game(kept).getPlayer("p2").getBalance());
    }

    @Test
    void shouldHandleInterestDebtOfCreditorAndContinueOriginalNextPlayer() {
        GameState game = rentEstate(3, "p3", 12).withCurrentPlayerId("p1").withMortgage(12);
        game = setBalance(game, "p3", 0).withCurrentPlayerId("p1");
        GameEngine engine = rentDebtor(game);
        engine.execute(BANKRUPT);
        assertRejected(engine, new RedeemMortgageCommand(12));
        engine.execute(new KeepInheritedMortgageCommand(12));
        Debt interest = engine.getSnapshot().debt().orElseThrow();
        assertEquals("p3", interest.debtorId());
        assertEquals(Debt.Reason.MORTGAGE_INTEREST, interest.reason());
        assertEquals(8, interest.amount());
        engine.execute(new MortgageCommand(3)); // p3 закладывает свою улицу и оплачивает 8
        assertEquals(22, game(engine).getPlayer("p3").getBalance());
        assertTrue(game(engine).isMortgaged(12));
        assertTrue(game(engine).isMortgaged(3));
        assertTrue(engine.getSnapshot().debt().isEmpty());
        assertEquals("p2", current(engine).getId());
        assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
    }

    @Test
    void shouldFinishIfCreditorAlsoDeclaresBankruptcyOnInterest() {
        GameState game = rentEstate(3, "p3", 12).withCurrentPlayerId("p1").withMortgage(12);
        game = setBalance(game, "p3", 0).withCurrentPlayerId("p1");
        GameEngine engine = rentDebtor(game);
        engine.execute(BANKRUPT);
        engine.execute(new KeepInheritedMortgageCommand(12));
        engine.execute(BANKRUPT);
        assertEquals(TurnPhase.GAME_OVER, engine.getSnapshot().phase());
        assertEquals("p2", game(engine).getWinner().orElseThrow().getId());
        assertTrue(game(engine).getOwner(3).isEmpty());
        assertTrue(game(engine).getOwner(12).isEmpty());
        assertFalse(game(engine).isMortgaged(12));
        assertTrue(engine.getSnapshot().mortgageInheritance().isEmpty());
    }

    @Test
    void shouldAuctionAllBankAssetsWithoutMortgagesAndResumeNextTurn() {
        GameState game = own(initial(3), "p1", 5, 12).withMortgage(12);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0).withPosition(1));
        GameEngine engine = new GameEngine(game, 7026);
        engine.execute(ROLL); // налог 200
        engine.execute(BANKRUPT);
        assertEquals(TurnPhase.AWAITING_AUCTION, engine.getSnapshot().phase());
        assertEquals(PendingAuction.Reason.BANKRUPTCY, engine.getSnapshot().auction().orElseThrow().getRequest().reason());
        assertEquals(List.of("p2", "p3"), engine.getSnapshot().auction().orElseThrow().getParticipants());
        assertEquals(5, engine.getSnapshot().auction().orElseThrow().getRequest().propertyIndex());
        assertEquals(1, engine.getSnapshot().queuedBankAuctions().size());
        assertFalse(game(engine).isMortgaged(12));
        assertRejected(engine, new RaiseBidCommand("p1", 10));
        engine.execute(new RaiseBidCommand("p3", 10));
        engine.execute(new WithdrawFromAuctionCommand("p2"));
        assertEquals("p3", game(engine).getOwner(5).orElseThrow().getId());
        assertEquals(12, engine.getSnapshot().auction().orElseThrow().getRequest().propertyIndex());
        engine.execute(new WithdrawFromAuctionCommand("p3"));
        engine.execute(new WithdrawFromAuctionCommand("p2"));
        assertTrue(game(engine).getOwner(12).isEmpty());
        assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
        assertEquals("p2", current(engine).getId());
        assertTrue(engine.getSnapshot().lastRoll().isEmpty());
        assertTrue(engine.getSnapshot().queuedBankAuctions().isEmpty());
    }

    @Test
    void shouldProcessInheritedMortgagesInOrderAndContinueAfterLastDecision() {
        GameState game = rentEstate(3, "p2", 5, 12).withCurrentPlayerId("p1").withMortgage(5).withMortgage(12);
        GameEngine engine = rentDebtor(game);
        engine.execute(BANKRUPT);
        int before = game(engine).getPlayer("p2").getBalance();
        assertEquals(List.of(5, 12), engine.getSnapshot().mortgageInheritance().orElseThrow().propertyIndices());
        assertRejected(engine, new RedeemMortgageCommand(12));
        engine.execute(new RedeemMortgageCommand(5));
        assertEquals(List.of(12), engine.getSnapshot().mortgageInheritance().orElseThrow().propertyIndices());
        engine.execute(new KeepInheritedMortgageCommand(12));
        assertEquals(before - 110 - 8, game(engine).getPlayer("p2").getBalance());
        assertFalse(game(engine).isMortgaged(5));
        assertTrue(game(engine).isMortgaged(12));
        assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
    }

    @Test
    void shouldCompleteBankAuctionsAfterInheritedInterestCausesAnotherBankruptcy() {
        GameState game = rentEstate(4, "p3", 12).withCurrentPlayerId("p1").withMortgage(12);
        game = setBalance(game, "p3", 0).withCurrentPlayerId("p1");
        GameEngine engine = rentDebtor(game);
        engine.execute(BANKRUPT);
        engine.execute(new KeepInheritedMortgageCommand(12));
        engine.execute(BANKRUPT);
        for (int index : List.of(3, 12)) {
            assertEquals(index, engine.getSnapshot().auction().orElseThrow().getRequest().propertyIndex());
            assertEquals(List.of("p2", "p4"), engine.getSnapshot().auction().orElseThrow().getParticipants());
            engine.execute(new WithdrawFromAuctionCommand("p2"));
            engine.execute(new WithdrawFromAuctionCommand("p4"));
        }
        assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
        assertEquals("p2", current(engine).getId());
        assertEquals("p4", game(engine).nextPlayer().getCurrentPlayer().getId());
        assertEquals(2, game(engine).getBankruptPlayerIds().size());
    }

    @Test
    void shouldFinishImmediatelyForLastCreditorEvenWithInheritedMortgage() {
        GameState game = rentEstate(2, "p2", 5).withCurrentPlayerId("p1").withMortgage(5);
        game = setBalance(game, "p2", 0).withCurrentPlayerId("p1");
        GameEngine engine = rentDebtor(game);
        engine.execute(BANKRUPT);
        assertEquals(TurnPhase.GAME_OVER, engine.getSnapshot().phase());
        assertEquals("p2", game(engine).getWinner().orElseThrow().getId());
        assertEquals(0, game(engine).getPlayer("p2").getBalance());
        assertTrue(game(engine).isMortgaged(5));
        assertTrue(engine.getSnapshot().mortgageInheritance().isEmpty());
        assertTrue(engine.getSnapshot().debt().isEmpty());
    }

    @Test
    void shouldSkipBankruptPlayersInEveryFutureTurn() {
        GameEngine engine = rentDebtor(rentEstate(4, "p2"));
        engine.execute(BANKRUPT);
        GameState game = game(engine);
        assertEquals("p2", game.getCurrentPlayer().getId());
        for (String id : List.of("p3", "p4", "p2", "p3", "p4", "p2")) {
            game = game.nextPlayer();
            assertEquals(id, game.getCurrentPlayer().getId());
        }
        assertThrows(IllegalStateException.class, () -> game(engine).withCurrentPlayerId("p1"));
        assertTrue(game(engine).getProperties("p1").isEmpty());
    }

    @Test
    void shouldFinishWithOnePlayerAndRejectEveryCommandIncludingCustomCommand() {
        GameEngine engine = rentDebtor(rentEstate(2, "p2", 5));
        ActionResult ended = engine.execute(BANKRUPT);
        assertEquals(TurnPhase.GAME_OVER, ended.snapshot().phase());
        assertEquals("p2", game(engine).getWinner().orElseThrow().getId());
        assertTrue(ended.events().contains(new GameEvent.GameFinished("p2")));
        assertEquals(1, ended.events().stream().filter(GameEvent.GameFinished.class::isInstance).count());
        for (GameCommand command : List.of(ROLL, END, BANKRUPT, new PayJailFineCommand(), new BuyPropertyCommand(),
                new DeclinePurchaseCommand(), new RaiseBidCommand("p2", 10), new WithdrawFromAuctionCommand("p2"),
                new BuildCommand(3), new SellBuildingCommand(3), new SellAllBuildingsCommand(ColorGroup.BROWN),
                new MortgageCommand(3), new RedeemMortgageCommand(3), new KeepInheritedMortgageCommand(5),
                new UseJailCardCommand(DeckType.CHANCE))) {
            assertRejected(engine, command);
        }
        assertRejected(engine, gameEngine -> new ActionResult(gameEngine.getSnapshot(), List.of()));
        assertThrows(InvalidCommandException.class, engine::rollDice);
        assertThrows(InvalidCommandException.class, engine::payJailFine);
        GameEngine reopened = new GameEngine(game(engine), 1);
        assertEquals(TurnPhase.GAME_OVER, reopened.getSnapshot().phase());
        assertRejected(reopened, ROLL);
    }

    @Test
    void shouldReturnBankPropertyAndEndImmediatelyWhenOnlyOneRemains() {
        GameState game = own(initial(2), "p1", 5).withMortgage(5);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0).withPosition(1));
        GameEngine engine = new GameEngine(game, 7026);
        engine.execute(ROLL);
        ActionResult ended = engine.execute(BANKRUPT);
        assertEquals(TurnPhase.GAME_OVER, ended.snapshot().phase());
        assertTrue(game(engine).getOwner(5).isEmpty());
        assertFalse(game(engine).isMortgaged(5));
        assertTrue(ended.snapshot().queuedBankAuctions().isEmpty());
        assertFalse(ended.events().stream().anyMatch(GameEvent.AuctionStarted.class::isInstance));
    }

    @Test
    void shouldContinueBirthdayAfterAnotherPlayerBecomesBankrupt() {
        GameState game = own(initial(3), "p2", 5);
        game = setBalance(game, "p2", 0).withCurrentPlayerId("p1");
        GameEngine engine = cardEngine(Card.CHEST_BIRTHDAY, game);
        engine.execute(ROLL);
        assertEquals("p2", engine.getSnapshot().debt().orElseThrow().debtorId());
        engine.execute(BANKRUPT);
        assertEquals("p1", current(engine).getId());
        assertEquals(1510, current(engine).getBalance());
        assertEquals(1490, game(engine).getPlayer("p3").getBalance());
        assertEquals("p1", game(engine).getOwner(5).orElseThrow().getId());
        assertTrue(engine.getSnapshot().pendingCardPayments().isEmpty());
        assertTrue(engine.getSnapshot().pendingCards().isEmpty());
        assertEquals(16, engine.getSnapshot().decks().get(DeckType.COMMUNITY_CHEST).getCards().size());
        assertTrue(game(engine).isBankrupt("p2"));
    }

    @Test
    void shouldCancelRemainingChairmanPaymentsWhenDrawerBecomesBankrupt() {
        GameState game = own(initial(3), "p1", 5);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(75));
        GameEngine engine = cardEngine(Card.CHANCE_CHAIRMAN, game);
        engine.execute(ROLL);
        assertEquals(1550, game(engine).getPlayer("p2").getBalance());
        assertEquals(Optional.of("p3"), engine.getSnapshot().debt().orElseThrow().creditorId());
        ActionResult result = engine.execute(BANKRUPT);
        assertEquals(1525, game(engine).getPlayer("p3").getBalance());
        assertEquals("p3", game(engine).getOwner(5).orElseThrow().getId());
        assertEquals("p2", current(engine).getId());
        assertTrue(result.snapshot().pendingCards().isEmpty());
        assertTrue(result.snapshot().pendingCardPayments().isEmpty());
        assertTrue(result.events().contains(new GameEvent.CardCancelled("p1", Card.CHANCE_CHAIRMAN)));
        assertEquals(16, result.snapshot().decks().get(DeckType.CHANCE).getCards().size());
    }

    @ParameterizedTest
    @CsvSource({"CHANCE,true", "CHANCE,false", "COMMUNITY_CHEST,true", "COMMUNITY_CHEST,false"})
    void shouldReturnJailCardToBankOrTransferItToPlayer(DeckType source, boolean bank) {
        GameState game = own(initial(3), "p2", 24).withCurrentPlayerId("p1");
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0));
        long seed = jailCardSeed(source);
        Random reference = preparedRandom(seed);
        int total = reference.nextInt(6) + reference.nextInt(6) + 2;
        int destination = bank ? 4 : 24;
        game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(destination - total));
        TurnContext context = new TurnContext(game, seed);
        context.perform(state -> {
            context.drawCard(source);
            context.completeCards();
        });
        context.perform(state -> state.rollDice(context));
        assertEquals(TurnPhase.DEBT, context.snapshot().phase());
        context.perform(state -> state.declareBankruptcy(context));
        if (bank) {
            assertFalse(context.snapshot().jailCardHolders().containsKey(source));
            assertEquals(16, context.snapshot().decks().get(source).getCards().size());
            assertEquals(source.getJailFreeCard(), context.snapshot().decks().get(source).getCards().get(15));
        } else {
            assertEquals("p2", context.snapshot().jailCardHolders().get(source));
            assertEquals(15, context.snapshot().decks().get(source).getCards().size());
        }
    }

    @Test
    void shouldRollbackBankruptcyIfCreditorCashOverflows() {
        GameState game = rentEstate(3, "p2");
        game = setBalance(game, "p2", Integer.MAX_VALUE).withCurrentPlayerId("p1");
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(1));
        GameEngine engine = rentDebtor(game, 1);
        GameSnapshot before = engine.getSnapshot();
        assertThrows(ArithmeticException.class, () -> engine.execute(BANKRUPT));
        assertEquals(before, engine.getSnapshot());
        assertFalse(game(engine).isBankrupt("p1"));
    }

    @Test
    void shouldRejectBankruptcyWithoutDebtAndValidateModelTransitions() {
        GameEngine engine = new GameEngine(initial(2), 7026);
        assertRejected(engine, BANKRUPT);
        assertRejected(engine, new KeepInheritedMortgageCommand(3));
        GameState game = initial(2);
        Debt payable = new Debt("p1", Optional.empty(), 10, Debt.Reason.TAX);
        assertThrows(IllegalStateException.class, () -> game.withBankruptcy(payable));
        GameState poor = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0));
        GameState finished = poor.withBankruptcy(payable);
        assertThrows(IllegalStateException.class, () -> finished.withBankruptcy(payable));
        assertThrows(UnsupportedOperationException.class, () -> finished.getBankruptPlayerIds().clear());
        assertThrows(UnsupportedOperationException.class, () -> finished.getActivePlayers().clear());
        assertEquals(2, finished.getPlayers().size());
    }

    private void assertRejected(GameEngine engine, GameCommand command) {
        GameSnapshot before = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(command));
        assertEquals(before, engine.getSnapshot());
    }

    private GameState initial(int count) {
        List<Player> players = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            players.add(new Player("p" + i, "Игрок " + i));
        }
        return new GameState(players);
    }

    private GameState own(GameState game, String ownerId, int... indices) {
        game = game.withCurrentPlayerId(ownerId);
        for (int index : indices) {
            game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(index)).withPurchase(index);
        }
        return game;
    }

    private GameState setBalance(GameState game, String id, int balance) {
        String current = game.getCurrentPlayer().getId();
        game = game.withCurrentPlayerId(id);
        return game.withCurrentPlayer(game.getCurrentPlayer().withBalance(balance)).withCurrentPlayerId(current);
    }

    private GameState rentEstate(int count, String creditorId, int... assets) {
        return own(own(initial(count), "p1", assets), creditorId, 3).withCurrentPlayerId("p1");
    }

    private GameEngine rentDebtor(GameState game) {
        return rentDebtor(game, 0);
    }

    private GameEngine rentDebtor(GameState game, int cash) {
        game = game.withCurrentPlayerId("p1");
        GameEngine engine = new GameEngine(game.withCurrentPlayer(game.getCurrentPlayer().withBalance(cash).withPosition(0)), 7026);
        engine.execute(ROLL);
        assertEquals(TurnPhase.DEBT, engine.getSnapshot().phase());
        return engine;
    }

    private GameEngine cardEngine(Card card, GameState game) {
        for (long seed = 0; seed < 10000; seed++) {
            Random random = new Random(seed);
            Deck<Card> chance = DeckType.CHANCE.createDeck(random);
            Deck<Card> chest = DeckType.COMMUNITY_CHEST.createDeck(random);
            if ((card.getDeckType() == DeckType.CHANCE ? chance.top() : chest.top()) != card) {
                continue;
            }
            int total = random.nextInt(6) + random.nextInt(6) + 2;
            int landing = card.getDeckType() == DeckType.CHANCE ? 22 : 17;
            return new GameEngine(game.withCurrentPlayer(game.getCurrentPlayer().withPosition(landing - total)), seed);
        }
        throw new AssertionError("Не найден seed карточки");
    }

    private long jailCardSeed(DeckType source) {
        for (long seed = 0; seed < 10000; seed++) {
            Random random = new Random(seed);
            Deck<Card> chance = DeckType.CHANCE.createDeck(random), chest = DeckType.COMMUNITY_CHEST.createDeck(random);
            int total = random.nextInt(6) + random.nextInt(6) + 2;
            if ((source == DeckType.CHANCE ? chance.top() : chest.top()) == source.getJailFreeCard() && total <= 4) {
                return seed;
            }
        }
        throw new AssertionError("Не найден seed карточки освобождения");
    }

    private Random preparedRandom(long seed) {
        Random random = new Random(seed);
        DeckType.CHANCE.createDeck(random);
        DeckType.COMMUNITY_CHEST.createDeck(random);
        return random;
    }

    private GameState game(GameEngine engine) {
        return engine.getSnapshot().game();
    }

    private Player current(GameEngine engine) {
        return game(engine).getCurrentPlayer();
    }
}
