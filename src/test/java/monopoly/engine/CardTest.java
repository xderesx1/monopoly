package monopoly.engine;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import monopoly.command.GameCommand;
import monopoly.command.finance.MortgageCommand;
import monopoly.command.property.BuyPropertyCommand;
import monopoly.command.turn.EndTurnCommand;
import monopoly.command.turn.RollDiceCommand;
import monopoly.command.turn.UseJailCardCommand;
import monopoly.event.GameEvent;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.card.Card;
import monopoly.model.card.CardEffect;
import monopoly.model.card.Deck;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.model.property.ColorGroup;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;
import monopoly.state.turn.AwaitingRollState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class CardTest {
    @Test
    void shouldCreateTwoFullIndependentDecksBeforeDice() {
        GameEngine first = new GameEngine(players(3, 1500), 123);
        GameEngine second = new GameEngine(players(3, 1500), 123);
        Random reference = new Random(123);
        for (DeckType type : DeckType.values()) {
            List<Card> cards = first.getSnapshot().decks().get(type).getCards();
            assertEquals(16, cards.size());
            assertEquals(16, cards.stream().distinct().count());
            assertTrue(cards.stream().allMatch(card -> card.getDeckType() == type));
            assertEquals(cards, second.getSnapshot().decks().get(type).getCards());
            assertEquals(type.createDeck(reference).getCards(), cards);
        }
        ActionResult result = first.execute(new RollDiceCommand());
        assertEquals(new DiceRoll(reference.nextInt(6) + 1, reference.nextInt(6) + 1), result.snapshot().lastRoll().orElseThrow());
        assertThrows(UnsupportedOperationException.class, () -> first.getSnapshot().decks().clear());
        assertThrows(UnsupportedOperationException.class, () -> first.getSnapshot().jailCardHolders().clear());
    }

    @ParameterizedTest
    @EnumSource(Card.class)
    void shouldDrawAndApplyEveryCardThroughNormalRoll(Card card) {
        Fixture fixture = fixture(card, initial(3, 1000000), defaultLanding(card));
        GameSnapshot before = fixture.engine().getSnapshot();
        ActionResult result = fixture.engine().execute(new RollDiceCommand());
        assertTrue(result.events().contains(new GameEvent.CardDrawn("p1", card)));
        assertTrue(result.events().contains(new GameEvent.CardApplied("p1", card)));
        assertTrue(result.snapshot().debt().isEmpty());
        List<Card> oldCards = before.decks().get(card.getDeckType()).getCards();
        List<Card> expected = new ArrayList<>(oldCards.subList(1, oldCards.size()));
        if (card.getEffect() == CardEffect.KEEP_JAIL_CARD) {
            assertEquals("p1", result.snapshot().jailCardHolders().get(card.getDeckType()));
            assertFalse(result.events().contains(new GameEvent.CardReturned("p1", card)));
        } else {
            expected.add(card);
            assertTrue(result.events().contains(new GameEvent.CardReturned("p1", card)));
            assertTrue(result.events().indexOf(new GameEvent.CardApplied("p1", card))
                    < result.events().indexOf(new GameEvent.CardReturned("p1", card)));
        }
        assertEquals(expected, result.snapshot().decks().get(card.getDeckType()).getCards());
        assertEquals(16, oldCards.size());
    }

    @ParameterizedTest
    @EnumSource(value = Card.class, names = {"CHANCE_DIVIDEND", "CHANCE_LOAN", "CHEST_BANK_ERROR", "CHEST_STOCK",
            "CHEST_HOLIDAY", "CHEST_TAX_REFUND", "CHEST_INSURANCE", "CHEST_CONSULTANCY", "CHEST_BEAUTY", "CHEST_INHERITANCE"})
    void shouldReceivePrintedMoneyAmount(Card card) {
        GameEngine engine = fixture(card, initial(2, 1500), defaultLanding(card)).engine();
        engine.execute(new RollDiceCommand());
        assertEquals(1500 + card.getValue(), current(engine).getBalance());
    }

    @ParameterizedTest
    @EnumSource(value = Card.class, names = {"CHANCE_SPEEDING", "CHEST_DOCTOR", "CHEST_HOSPITAL", "CHEST_SCHOOL"})
    void shouldPayPrintedMoneyAmountAndAllowExactBalance(Card card) {
        GameEngine engine = fixture(card, initial(2, card.getValue()), defaultLanding(card)).engine();
        engine.execute(new RollDiceCommand());
        assertEquals(0, current(engine).getBalance());
        assertTrue(engine.getSnapshot().debt().isEmpty());
    }

    @Test
    void shouldKeepCardPaymentPendingAndCompleteItAfterMortgage() {
        GameState game = buy(initial(2, 1500), 5);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0));
        GameEngine engine = fixture(Card.CHEST_DOCTOR, game, 17).engine();
        ActionResult drawn = engine.execute(new RollDiceCommand());
        assertEquals(TurnPhase.DEBT, drawn.snapshot().phase());
        assertEquals(0, current(engine).getBalance());
        assertEquals(List.of(Card.CHEST_DOCTOR), drawn.snapshot().pendingCards());
        assertEquals(15, drawn.snapshot().decks().get(DeckType.COMMUNITY_CHEST).getCards().size());
        assertEquals(50, drawn.snapshot().debt().orElseThrow().amount());
        assertFalse(drawn.events().stream().anyMatch(GameEvent.CardApplied.class::isInstance));
        ActionResult settled = engine.execute(new MortgageCommand(5));
        assertEquals(50, current(engine).getBalance());
        assertTrue(settled.snapshot().pendingCards().isEmpty());
        assertTrue(settled.snapshot().pendingCardPayments().isEmpty());
        assertTrue(settled.events().contains(new GameEvent.CardApplied("p1", Card.CHEST_DOCTOR)));
        assertTrue(settled.snapshot().debt().isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = Card.class, names = {"CHANCE_GO", "CHEST_GO"})
    void shouldPayForAdvanceToGoExactlyOnce(Card card) {
        GameEngine engine = fixture(card, initial(2, 1500), defaultLanding(card)).engine();
        ActionResult result = engine.execute(new RollDiceCommand());
        assertEquals(0, current(engine).getPosition());
        assertEquals(1700, current(engine).getBalance());
        assertEquals(List.of(new GameEvent.MoneyChanged("p1", 200, GameEvent.MoneyReason.PASS_GO)),
                result.events().stream().filter(GameEvent.MoneyChanged.class::isInstance).toList());
    }

    @Test
    void shouldAdvancePastGoAndOfferNewProperty() {
        GameEngine engine = fixture(Card.CHANCE_ILLINOIS, initial(2, 1500), 36).engine();
        engine.execute(new RollDiceCommand());
        assertEquals(24, current(engine).getPosition());
        assertEquals(1700, current(engine).getBalance());
        assertEquals(TurnPhase.AWAITING_PURCHASE, engine.getSnapshot().phase());
        engine.execute(new BuyPropertyCommand());
        assertEquals("p1", engine.getSnapshot().game().getOwner(24).orElseThrow().getId());
    }

    @Test
    void shouldPayRentOnPropertyReachedByCard() {
        GameState game = buy(initial(2, 1500).nextPlayer(), 24).nextPlayer();
        GameEngine engine = fixture(Card.CHANCE_ILLINOIS, game, 22).engine();
        ActionResult result = engine.execute(new RollDiceCommand());
        assertEquals(24, current(engine).getPosition());
        assertEquals(1480, current(engine).getBalance());
        assertTrue(result.events().contains(new GameEvent.RentPaid("p1", "p2", 24, 20)));
    }

    @Test
    void shouldProcessTaxAfterGoingBackThree() {
        GameEngine engine = fixture(Card.CHANCE_BACK_THREE, initial(2, 1500), 7).engine();
        engine.execute(new RollDiceCommand());
        assertEquals(4, current(engine).getPosition());
        // В этом сценарии начальная позиция выбирается так, чтобы обычный бросок не проходил старт.
        assertEquals(1300, current(engine).getBalance());
    }

    @Test
    void shouldDrawCommunityChestAfterChanceMovesBackToThirtyThree() {
        Fixture fixture = fixture(Card.CHANCE_BACK_THREE, Card.CHEST_GO, initial(2, 1500), 36);
        ActionResult result = fixture.engine().execute(new RollDiceCommand());
        assertEquals(List.of(Card.CHANCE_BACK_THREE, Card.CHEST_GO), result.events().stream()
                .filter(GameEvent.CardDrawn.class::isInstance).map(GameEvent.CardDrawn.class::cast)
                .map(GameEvent.CardDrawn::card).toList());
        assertEquals(0, current(fixture.engine()).getPosition());
        assertEquals(1700, current(fixture.engine()).getBalance());
        assertEquals(3, result.events().stream().filter(GameEvent.CellResolved.class::isInstance).count());
    }

    @ParameterizedTest
    @EnumSource(value = Card.class, names = {"CHANCE_JAIL", "CHEST_JAIL"})
    void shouldSendToJailWithoutGoPaymentOrExtraRoll(Card card) {
        GameEngine engine = fixture(card, initial(2, 1500), defaultLanding(card)).engine();
        ActionResult result = engine.execute(new RollDiceCommand());
        assertTrue(current(engine).isInJail());
        assertEquals(10, current(engine).getPosition());
        assertEquals(1500, current(engine).getBalance());
        assertEquals(TurnPhase.TURN_END, result.snapshot().phase());
        assertTrue(result.events().contains(new GameEvent.SentToJail("p1", GameEvent.JailReason.CARD)));
        assertThrows(InvalidCommandException.class, () -> engine.execute(new RollDiceCommand()));
    }

    @Test
    void shouldPayEachPlayerInPartyOrderAndResumeAfterDebtWithoutRepeatingPayments() {
        GameState game = buy(initial(3, 1500), 5);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(75));
        GameEngine engine = fixture(Card.CHANCE_CHAIRMAN, game, 22).engine();
        engine.execute(new RollDiceCommand());
        assertEquals(25, current(engine).getBalance());
        assertEquals(1550, engine.getSnapshot().game().getPlayer("p2").getBalance());
        assertEquals(1500, engine.getSnapshot().game().getPlayer("p3").getBalance());
        assertEquals(Optional.of("p3"), engine.getSnapshot().debt().orElseThrow().creditorId());
        assertEquals(1, engine.getSnapshot().pendingCardPayments().size());
        engine.execute(new MortgageCommand(5));
        assertEquals(75, current(engine).getBalance());
        assertEquals(1550, engine.getSnapshot().game().getPlayer("p2").getBalance());
        assertEquals(1550, engine.getSnapshot().game().getPlayer("p3").getBalance());
        assertTrue(engine.getSnapshot().debt().isEmpty());
    }

    @Test
    void shouldCollectBirthdayPaymentsAndLetActualDebtorMortgageOwnProperty() {
        GameState game = initial(3, 1500).nextPlayer();
        game = buy(game, 5).withCurrentPlayer(game.getCurrentPlayer().withBalance(0)).nextPlayer();
        game = buy(game, 12).withCurrentPlayer(game.getCurrentPlayer().withBalance(0)).nextPlayer();
        GameEngine engine = fixture(Card.CHEST_BIRTHDAY, game, 17).engine();
        engine.execute(new RollDiceCommand());
        assertEquals("p1", current(engine).getId());
        assertEquals("p2", engine.getSnapshot().debt().orElseThrow().debtorId());
        engine.execute(new MortgageCommand(5));
        assertEquals(1510, current(engine).getBalance());
        assertEquals(90, engine.getSnapshot().game().getPlayer("p2").getBalance());
        assertEquals("p3", engine.getSnapshot().debt().orElseThrow().debtorId());
        ActionResult finalPayment = engine.execute(new MortgageCommand(12));
        assertEquals(1520, current(engine).getBalance());
        assertEquals(65, engine.getSnapshot().game().getPlayer("p3").getBalance());
        assertTrue(finalPayment.snapshot().debt().isEmpty());
        assertTrue(finalPayment.events().contains(new GameEvent.CardApplied("p1", Card.CHEST_BIRTHDAY)));
        assertTrue(finalPayment.events().contains(new GameEvent.PropertyMortgaged("p3", 12, 75)));
        assertEquals(17, current(engine).getPosition());
    }

    @ParameterizedTest
    @EnumSource(value = Card.class, names = {"CHANCE_REPAIRS", "CHEST_REPAIRS"})
    void shouldChargeOnlyOwnedPhysicalHousesAndHotels(Card card) {
        GameState game = buy(buy(buy(buy(initial(2, 100000), 1), 3), 6), 8);
        game = buy(game, 9);
        for (int level = 0; level < 4; level++) {
            game = game.withBuilding(1).withBuilding(3);
        }
        game = game.withBuilding(1); // отель на 1, четыре дома на 3
        int balance = game.getCurrentPlayer().getBalance();
        GameEngine engine = fixture(card, game, defaultLanding(card)).engine();
        engine.execute(new RollDiceCommand());
        assertEquals(balance - 4 * card.getValue() - card.getHotelFee(), current(engine).getBalance());
    }

    @ParameterizedTest
    @EnumSource(value = Card.class, names = {"CHANCE_RAILROAD_1", "CHANCE_RAILROAD_2"})
    void shouldPayDoubleNormalRailroadRentIncludingPassingGo(Card card) {
        GameState game = buy(buy(initial(2, 1500).nextPlayer(), 5), 15).nextPlayer();
        GameEngine engine = fixture(card, game, 36).engine();
        ActionResult result = engine.execute(new RollDiceCommand());
        assertEquals(5, current(engine).getPosition());
        assertEquals(1600, current(engine).getBalance()); // +200 за старт, -100 аренда двух дорог
        assertTrue(result.events().contains(new GameEvent.RentPaid("p1", "p2", 5, 100)));
    }

    @Test
    void shouldUseFreshUtilityDiceWithoutChangingMovementDiceOrDoubleCounter() {
        GameState game = buy(initial(2, 1500).nextPlayer(), 28).nextPlayer();
        Fixture fixture = fixture(Card.CHANCE_UTILITY, game, 22);
        ActionResult result = fixture.engine().execute(new RollDiceCommand());
        Random reference = preparedRandom(fixture.seed());
        DiceRoll movement = new DiceRoll(reference.nextInt(6) + 1, reference.nextInt(6) + 1);
        DiceRoll utility = new DiceRoll(reference.nextInt(6) + 1, reference.nextInt(6) + 1);
        assertEquals(movement, result.snapshot().lastRoll().orElseThrow());
        assertEquals(movement.isDouble() ? 1 : 0, result.snapshot().consecutiveDoubles());
        assertEquals(1500 - utility.total() * 10, current(fixture.engine()).getBalance());
        assertTrue(result.events().contains(new GameEvent.UtilityRentRolled("p1", utility)));
    }

    @Test
    void shouldNotRollUtilityRentDiceForFreeOwnOrMortgagedUtility() {
        List<GameState> cases = List.of(initial(2, 1500), buy(initial(2, 1500), 28),
                buy(initial(2, 1500).nextPlayer(), 28).withMortgage(28).nextPlayer());
        for (GameState game : cases) {
            ActionResult result = fixture(Card.CHANCE_UTILITY, game, 22).engine().execute(new RollDiceCommand());
            assertFalse(result.events().stream().anyMatch(GameEvent.UtilityRentRolled.class::isInstance));
        }
    }

    @ParameterizedTest
    @EnumSource(DeckType.class)
    void shouldHoldJailFreeCardUntilUseAndReturnItToOriginalDeck(DeckType source) {
        Fixture fixture = fixture(source.getJailFreeCard(), initial(2, 1500), defaultLanding(source.getJailFreeCard()));
        TurnContext context = new TurnContext(fixture.engine().getSnapshot().game(), fixture.seed());
        context.perform(state -> {
            context.drawCard(source);
            context.completeCards();
        });
        assertEquals(15, context.snapshot().decks().get(source).getCards().size());
        assertEquals("p1", context.snapshot().jailCardHolders().get(source));
        context.updatePlayer(context.getPlayer().sentToJail());
        context.transitionTo(new AwaitingRollState());
        ActionResult used = context.perform(state -> state.useJailCard(context, source));
        assertFalse(context.getPlayer().isInJail());
        assertEquals(1500, context.getPlayer().getBalance());
        assertEquals(TurnPhase.AWAITING_ROLL, used.snapshot().phase());
        assertFalse(used.snapshot().jailCardHolders().containsKey(source));
        List<Card> cards = used.snapshot().decks().get(source).getCards();
        assertEquals(16, cards.size());
        assertEquals(source.getJailFreeCard(), cards.get(15));
        assertTrue(used.events().contains(new GameEvent.JailCardUsed("p1", source)));
        assertThrows(InvalidCommandException.class, () -> context.perform(state -> state.useJailCard(context, source)));
    }

    @Test
    void shouldUseHeldJailCardThroughEngineAfterReachingJail() {
        Fixture fixture = fixture(Card.CHANCE_JAIL_FREE, initial(2, 1000000), 22);
        GameEngine engine = fixture.engine();
        engine.execute(new RollDiceCommand());
        for (int action = 0; action < 2000; action++) {
            if (current(engine).getId().equals("p1") && current(engine).isInJail()
                    && engine.getSnapshot().phase() == TurnPhase.AWAITING_ROLL) {
                ActionResult result = engine.execute(new UseJailCardCommand(DeckType.CHANCE));
                assertFalse(current(engine).isInJail());
                assertTrue(result.events().contains(new GameEvent.JailCardUsed("p1", DeckType.CHANCE)));
                return;
            }
            engine.execute(nextCommand(engine.getSnapshot()));
        }
        fail("Фиксированная партия должна привести владельца карточки в тюрьму");
    }

    @Test
    void shouldRejectJailCardUseWithoutOwnershipOrInWrongPhase() {
        GameEngine free = new GameEngine(players(2, 1500), 10);
        assertThrows(InvalidCommandException.class, () -> free.execute(new UseJailCardCommand(DeckType.CHANCE)));
        GameState game = initial(2, 1500);
        GameEngine prisoner = new GameEngine(game.withCurrentPlayer(game.getCurrentPlayer().sentToJail()), 10);
        assertThrows(InvalidCommandException.class, () -> prisoner.execute(new UseJailCardCommand(DeckType.CHANCE)));
        assertThrows(InvalidCommandException.class, () -> prisoner.execute(new UseJailCardCommand(null)));
        Fixture fixture = fixture(Card.CHANCE_JAIL_FREE, initial(2, 1500), 22);
        TurnContext context = new TurnContext(fixture.engine().getSnapshot().game(), fixture.seed());
        context.perform(state -> {
            context.drawCard(DeckType.CHANCE);
            context.completeCards();
        });
        context.updatePlayer(context.getPlayer().sentToJail());
        context.advancePlayer();
        context.updatePlayer(context.getPlayer().sentToJail());
        assertThrows(InvalidCommandException.class,
                () -> context.perform(state -> state.useJailCard(context, DeckType.CHANCE)));
    }

    @Test
    void shouldRepeatDeckOrderAfterCycleWhileJailCardsRemainHeld() {
        GameEngine engine = new GameEngine(players(3, 1000000), 1234);
        Map<DeckType, List<Card>> initial = new EnumMap<>(DeckType.class);
        Map<DeckType, List<Card>> drawn = new EnumMap<>(DeckType.class);
        for (DeckType type : DeckType.values()) {
            initial.put(type, engine.getSnapshot().decks().get(type).getCards());
            drawn.put(type, new ArrayList<>());
        }
        for (int action = 0; action < 5000 && drawn.values().stream().anyMatch(cards -> cards.size() < 31); action++) {
            ActionResult result = engine.execute(nextCommand(engine.getSnapshot()));
            result.events().stream().filter(GameEvent.CardDrawn.class::isInstance).map(GameEvent.CardDrawn.class::cast)
                    .forEach(event -> drawn.get(event.card().getDeckType()).add(event.card()));
        }
        for (DeckType type : DeckType.values()) {
            assertTrue(drawn.get(type).size() >= 31);
            assertEquals(initial.get(type), drawn.get(type).subList(0, 16));
            assertEquals(initial.get(type).stream().filter(card -> card.getEffect() != CardEffect.KEEP_JAIL_CARD).toList(),
                    drawn.get(type).subList(16, 31));
        }
    }

    @Test
    void shouldRollbackCardDeckAndRandomSequenceOnMoneyOverflow() {
        GameEngine engine = fixture(Card.CHEST_BANK_ERROR, initial(2, Integer.MAX_VALUE), 17).engine();
        GameSnapshot before = engine.getSnapshot();
        assertThrows(ArithmeticException.class, () -> engine.execute(new RollDiceCommand()));
        assertEquals(before, engine.getSnapshot());
        assertThrows(ArithmeticException.class, () -> engine.execute(new RollDiceCommand()));
        assertEquals(before, engine.getSnapshot());
    }

    @Test
    void shouldRollbackEarlierCardPaymentsIfLaterTransferOverflows() {
        GameState game = initial(3, 1500).nextPlayer().nextPlayer();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(Integer.MAX_VALUE)).nextPlayer();
        GameEngine engine = fixture(Card.CHANCE_CHAIRMAN, game, 22).engine();
        GameSnapshot before = engine.getSnapshot();
        assertThrows(ArithmeticException.class, () -> engine.execute(new RollDiceCommand()));
        assertEquals(before, engine.getSnapshot());
        assertEquals(1500, engine.getSnapshot().game().getPlayer("p2").getBalance());
    }

    @Test
    void shouldReturnBothCardsOnlyAfterChainedDebtIsPaid() {
        GameState game = buy(initial(2, 1500), 5);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0));
        GameEngine engine = fixture(Card.CHANCE_BACK_THREE, Card.CHEST_DOCTOR, game, 36).engine();
        engine.execute(new RollDiceCommand());
        assertEquals(List.of(Card.CHANCE_BACK_THREE, Card.CHEST_DOCTOR), engine.getSnapshot().pendingCards());
        for (DeckType type : DeckType.values()) {
            assertEquals(15, engine.getSnapshot().decks().get(type).getCards().size());
        }
        ActionResult settled = engine.execute(new MortgageCommand(5));
        assertEquals(50, current(engine).getBalance());
        assertEquals(33, current(engine).getPosition());
        assertEquals(List.of(Card.CHEST_DOCTOR, Card.CHANCE_BACK_THREE), settled.events().stream()
                .filter(GameEvent.CardApplied.class::isInstance).map(GameEvent.CardApplied.class::cast)
                .map(GameEvent.CardApplied::card).toList());
        assertTrue(settled.snapshot().pendingCards().isEmpty());
        for (DeckType type : DeckType.values()) {
            assertEquals(16, settled.snapshot().decks().get(type).getCards().size());
        }
    }

    @Test
    void shouldCompleteMovingCardAfterTaxDebtIsPaid() {
        GameState game = buy(buy(initial(2, 1500), 37), 12);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(0));
        GameEngine engine = fixture(Card.CHANCE_BACK_THREE, game, 7).engine();
        engine.execute(new RollDiceCommand());
        assertEquals(Debt.Reason.TAX, engine.getSnapshot().debt().orElseThrow().reason());
        assertEquals(List.of(Card.CHANCE_BACK_THREE), engine.getSnapshot().pendingCards());
        engine.execute(new MortgageCommand(37));
        assertEquals(175, current(engine).getBalance());
        ActionResult settled = engine.execute(new MortgageCommand(12));
        assertEquals(50, current(engine).getBalance());
        assertTrue(settled.events().contains(new GameEvent.CardApplied("p1", Card.CHANCE_BACK_THREE)));
        assertTrue(settled.snapshot().pendingCards().isEmpty());
    }

    @Test
    void shouldRollbackExtraUtilityDiceAndCardRemovalOnOverflow() {
        GameState game = buy(initial(2, 1500).nextPlayer(), 28);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(Integer.MAX_VALUE)).nextPlayer();
        GameEngine engine = fixture(Card.CHANCE_UTILITY, game, 22).engine();
        GameSnapshot before = engine.getSnapshot();
        assertThrows(ArithmeticException.class, () -> engine.execute(new RollDiceCommand()));
        assertEquals(before, engine.getSnapshot());
        assertThrows(ArithmeticException.class, () -> engine.execute(new RollDiceCommand()));
        assertEquals(before, engine.getSnapshot());
    }

    @Test
    void shouldRollbackForeignDebtorsMortgageWhenCardCreditorOverflows() {
        GameState game = initial(2, Integer.MAX_VALUE).nextPlayer();
        game = buy(game, 5).withCurrentPlayer(game.getCurrentPlayer().withBalance(0)).nextPlayer();
        GameEngine engine = fixture(Card.CHEST_BIRTHDAY, game, 17).engine();
        engine.execute(new RollDiceCommand());
        GameSnapshot before = engine.getSnapshot();
        assertEquals("p2", before.debt().orElseThrow().debtorId());
        assertThrows(ArithmeticException.class, () -> engine.execute(new MortgageCommand(5)));
        assertEquals(before, engine.getSnapshot());
        assertEquals("p1", current(engine).getId());
        assertFalse(engine.getSnapshot().game().isMortgaged(5));
        assertEquals(0, engine.getSnapshot().game().getPlayer("p2").getBalance());
    }

    private GameCommand nextCommand(GameSnapshot snapshot) {
        if (snapshot.phase() == TurnPhase.AWAITING_PURCHASE) {
            return new BuyPropertyCommand();
        }
        if (snapshot.phase() == TurnPhase.AWAITING_ROLL) {
            return new RollDiceCommand();
        }
        return new EndTurnCommand();
    }

    private int defaultLanding(Card card) {
        return card.getDeckType() == DeckType.CHANCE ? 22 : 17;
    }

    private Fixture fixture(Card card, GameState game, int landing) {
        return fixture(card, null, game, landing);
    }

    private Fixture fixture(Card card, Card otherTop, GameState game, int landing) {
        for (long seed = 0; seed < 100000; seed++) {
            Random random = new Random(seed);
            Deck<Card> chance = DeckType.CHANCE.createDeck(random);
            Deck<Card> chest = DeckType.COMMUNITY_CHEST.createDeck(random);
            Card top = card.getDeckType() == DeckType.CHANCE ? chance.top() : chest.top();
            Card other = card.getDeckType() == DeckType.CHANCE ? chest.top() : chance.top();
            if (top != card || (otherTop != null && other != otherTop)) {
                continue;
            }
            DiceRoll roll = new DiceRoll(random.nextInt(6) + 1, random.nextInt(6) + 1);
            if (landing - roll.total() < 0) {
                continue;
            }
            GameState positioned = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(landing - roll.total()));
            return new Fixture(new GameEngine(positioned, seed), seed);
        }
        throw new AssertionError("Не найден seed для карточки " + card);
    }

    private Random preparedRandom(long seed) {
        Random random = new Random(seed);
        DeckType.CHANCE.createDeck(random);
        DeckType.COMMUNITY_CHEST.createDeck(random);
        return random;
    }

    private GameState initial(int count, int balance) {
        return new GameState(players(count, balance));
    }

    private List<Player> players(int count, int balance) {
        List<Player> result = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            result.add(new Player("p" + i, "Игрок " + i).withBalance(balance));
        }
        return result;
    }

    private GameState buy(GameState game, int index) {
        return game.withCurrentPlayer(game.getCurrentPlayer().withPosition(index)).withPurchase(index);
    }

    private Player current(GameEngine engine) {
        return engine.getSnapshot().game().getCurrentPlayer();
    }

    private record Fixture(GameEngine engine, long seed) { }
}
