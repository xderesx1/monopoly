package monopoly.engine;

import java.util.List;
import java.util.function.Consumer;
import monopoly.command.GameCommand;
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
import monopoly.model.board.Cell;
import monopoly.model.finance.Debt;
import monopoly.model.property.ColorGroup;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Street;
import monopoly.state.TurnContext;
import monopoly.state.TurnPhase;
import monopoly.state.turn.ResolvingCellState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class DevelopmentTest {
    private static final GameCommand ROLL = new RollDiceCommand();
    private static final GameCommand END = new EndTurnCommand();

    @Test
    void shouldStartWithThirtyTwoHousesAndTwelveHotels() {
        GameState game = owned(1, 3);
        assertEquals(32, game.getBank().getAvailableHouses());
        assertEquals(12, game.getBank().getAvailableHotels());
        assertEquals(0, game.getHouseCount(1));
        assertFalse(game.hasHotel(1));
    }

    @Test
    void shouldBuildHouseAndPreserveOldSnapshot() {
        GameState original = owned(1, 3);
        GameEngine engine = new GameEngine(original, 7026);
        ActionResult result = engine.execute(new BuildCommand(1));
        GameState after = result.snapshot().game();
        assertEquals(1, after.getHouseCount(1));
        assertEquals(31, after.getBank().getAvailableHouses());
        assertEquals(original.getCurrentPlayer().getBalance() - 50, after.getCurrentPlayer().getBalance());
        assertEquals(0, original.getBuildingLevel(1));
        assertEquals(32, original.getBank().getAvailableHouses());
        assertTrue(result.events().contains(new GameEvent.BuildingChanged("p1", 1, 0, 1)));
        assertTrue(result.events().contains(new GameEvent.MoneyChanged("p1", -50, GameEvent.MoneyReason.BUILDING_PURCHASE)));
        assertEquals(TurnPhase.AWAITING_ROLL, result.snapshot().phase());
    }

    @Test
    void shouldRejectBuildingWithoutMonopolyOrOnNonStreet() {
        assertRejected(new GameEngine(owned(1), 7026), new BuildCommand(1));
        assertRejected(new GameEngine(owned(5), 7026), new BuildCommand(5));
        assertRejected(new GameEngine(owned(1, 3), 7026), new BuildCommand(0));
    }

    @Test
    void shouldBuildEvenlyAndRejectSecondHouseOnLeadingStreet() {
        GameEngine engine = new GameEngine(owned(1, 3), 7026);
        engine.execute(new BuildCommand(1));
        assertRejected(engine, new BuildCommand(1));
        engine.execute(new BuildCommand(3));
        engine.execute(new BuildCommand(1));
        assertEquals(2, game(engine).getBuildingLevel(1));
        assertEquals(1, game(engine).getBuildingLevel(3));
    }

    @Test
    void shouldRequireFourHousesAcrossGroupBeforeHotel() {
        GameState game = buildGroup(owned(1, 3), ColorGroup.BROWN, 3).withBuilding(1);
        GameEngine engine = new GameEngine(game, 7026);
        assertRejected(engine, new BuildCommand(1));
        engine.execute(new BuildCommand(3));
        int balance = player(engine).getBalance();
        engine.execute(new BuildCommand(1));
        assertTrue(game(engine).hasHotel(1));
        assertEquals(0, game(engine).getHouseCount(1));
        assertEquals(4, game(engine).getHouseCount(3));
        assertEquals(balance - 50, player(engine).getBalance());
        assertEquals(28, game(engine).getBank().getAvailableHouses());
        assertEquals(11, game(engine).getBank().getAvailableHotels());
        assertRejected(engine, new BuildCommand(1));
    }

    @Test
    void shouldRejectUnaffordableBuildingAndAllowExactBalance() {
        GameState game = owned(1, 3);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(49));
        assertRejected(new GameEngine(game, 7026), new BuildCommand(1));
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(50));
        GameEngine engine = new GameEngine(game, 7026);
        engine.execute(new BuildCommand(1));
        assertEquals(0, player(engine).getBalance());
    }

    @Test
    void shouldEnforceGlobalHouseSupplyAndReturnFourHousesForHotel() {
        GameState game = buildGroup(allOwned(), ColorGroup.BROWN, 4);
        game = buildGroup(game, ColorGroup.LIGHT_BLUE, 4);
        game = buildGroup(game, ColorGroup.PINK, 4);
        GameEngine engine = new GameEngine(game, 7026);
        assertEquals(0, game.getBank().getAvailableHouses());
        assertRejected(engine, new BuildCommand(16));
        engine.execute(new BuildCommand(1));
        assertEquals(4, game(engine).getBank().getAvailableHouses());
        engine.execute(new BuildCommand(16));
        assertEquals(3, game(engine).getBank().getAvailableHouses());
    }

    @Test
    void shouldEnforceTwelveHotelSupplyAndReturnHotelAfterSale() {
        GameState game = allOwned();
        for (ColorGroup color : List.of(ColorGroup.LIGHT_BLUE, ColorGroup.PINK, ColorGroup.ORANGE, ColorGroup.RED)) {
            game = buildGroup(game, color, 5);
        }
        game = buildGroup(game, ColorGroup.BROWN, 4);
        GameEngine engine = new GameEngine(game, 7026);
        assertEquals(0, game.getBank().getAvailableHotels());
        assertRejected(engine, new BuildCommand(1));
        engine.execute(new SellBuildingCommand(6));
        assertEquals(1, game(engine).getBank().getAvailableHotels());
        engine.execute(new BuildCommand(1));
        assertEquals(0, game(engine).getBank().getAvailableHotels());
        assertTrue(game(engine).hasHotel(1));
    }

    @ParameterizedTest
    @CsvSource({"0,8", "1,20", "2,60", "3,180", "4,320", "5,450"})
    void shouldUseRentTableWithoutDoublingImprovedRent(int level, int rent) {
        GameState game = buildGroup(owned(1, 3), ColorGroup.BROWN, level).nextPlayer();
        assertEquals(rent, RentCalculator.calculate(game, 3, new DiceRoll(1, 2)));
        GameEngine engine = new GameEngine(game, 7026);
        ActionResult result = engine.execute(ROLL); // p2 с позиции 0 на улицу 3
        assertEquals(1500 - rent, player(engine).getBalance());
        assertEquals(level, game(engine).getBuildingLevel(3));
        assertTrue(result.events().contains(new GameEvent.RentPaid("p2", "p1", 3, rent)));
    }

    @Test
    void shouldSellHousesEvenlyForHalfPrice() {
        GameState original = buildGroup(owned(1, 3), ColorGroup.BROWN, 1).withBuilding(1);
        GameEngine engine = new GameEngine(original, 7026);
        assertRejected(engine, new SellBuildingCommand(3));
        ActionResult result = engine.execute(new SellBuildingCommand(1));
        assertEquals(original.getCurrentPlayer().getBalance() + 25, player(engine).getBalance());
        assertEquals(1, game(engine).getBuildingLevel(1));
        assertEquals(30, game(engine).getBank().getAvailableHouses());
        assertTrue(result.events().contains(new GameEvent.BuildingChanged("p1", 1, 2, 1)));
        engine.execute(new SellBuildingCommand(3));
        assertRejected(engine, new SellBuildingCommand(3));
    }

    @Test
    void shouldExchangeHotelForFourHousesAndHalfHotelUpgradePrice() {
        GameState original = buildGroup(owned(1, 3), ColorGroup.BROWN, 5);
        GameEngine engine = new GameEngine(original, 7026);
        engine.execute(new SellBuildingCommand(1));
        assertEquals(4, game(engine).getHouseCount(1));
        assertFalse(game(engine).hasHotel(1));
        assertEquals(28, game(engine).getBank().getAvailableHouses());
        assertEquals(11, game(engine).getBank().getAvailableHotels());
        assertEquals(original.getCurrentPlayer().getBalance() + 25, player(engine).getBalance());
        assertRejected(engine, new SellBuildingCommand(1)); // сначала соседний отель
        engine.execute(new SellBuildingCommand(3));
        engine.execute(new SellBuildingCommand(1));
        assertEquals(3, game(engine).getHouseCount(1));
    }

    @Test
    void shouldSellEntireGroupWhenNoHousesRemainForHotelDowngrade() {
        GameState game = buildGroup(allOwned(), ColorGroup.BROWN, 5);
        game = buildGroup(game, ColorGroup.LIGHT_BLUE, 4);
        game = buildGroup(game, ColorGroup.PINK, 4);
        game = buildGroup(game, ColorGroup.ORANGE, 2).withBuilding(16).withBuilding(18);
        GameEngine engine = new GameEngine(game, 7026);
        assertEquals(0, game.getBank().getAvailableHouses());
        assertRejected(engine, new SellBuildingCommand(1));
        int before = player(engine).getBalance();
        engine.execute(new SellAllBuildingsCommand(ColorGroup.BROWN));
        assertEquals(before + 250, player(engine).getBalance());
        assertEquals(0, game(engine).getBuildingLevel(1));
        assertEquals(0, game(engine).getBuildingLevel(3));
        assertEquals(0, game(engine).getBank().getAvailableHouses());
        assertEquals(12, game(engine).getBank().getAvailableHotels());
    }

    @Test
    void shouldRejectSaleOfEmptyOrForeignGroup() {
        assertRejected(new GameEngine(owned(1, 3), 7026), new SellBuildingCommand(1));
        assertRejected(new GameEngine(owned(1, 3), 7026), new SellAllBuildingsCommand(ColorGroup.BROWN));
        assertRejected(new GameEngine(owned(1), 7026), new SellAllBuildingsCommand(ColorGroup.BROWN));
    }

    @ParameterizedTest
    @CsvSource({"3,30,33", "5,100,110", "12,75,83", "37,175,193"})
    void shouldMortgageAndRedeemWithIntegerInterestRounding(int index, int principal, int redemption) {
        GameState original = owned(index);
        GameEngine engine = new GameEngine(original, 7026);
        int balance = player(engine).getBalance();
        ActionResult mortgaged = engine.execute(new MortgageCommand(index));
        assertTrue(game(engine).isMortgaged(index));
        assertEquals(balance + principal, player(engine).getBalance());
        assertEquals("p1", game(engine).getOwner(index).orElseThrow().getId());
        assertTrue(mortgaged.events().contains(new GameEvent.PropertyMortgaged("p1", index, principal)));
        assertFalse(original.isMortgaged(index));
        assertRejected(engine, new MortgageCommand(index));
        ActionResult redeemed = engine.execute(new RedeemMortgageCommand(index));
        assertFalse(game(engine).isMortgaged(index));
        assertEquals(balance + principal - redemption, player(engine).getBalance());
        assertTrue(redeemed.events().contains(new GameEvent.MortgageRedeemed("p1", index, redemption)));
        assertRejected(engine, new RedeemMortgageCommand(index));
    }

    @Test
    void shouldRejectUnaffordableRedemptionAndAllowExactBalance() {
        GameState game = owned(12).withMortgage(12);
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(82));
        assertRejected(new GameEngine(game, 7026), new RedeemMortgageCommand(12));
        game = game.withCurrentPlayer(game.getCurrentPlayer().withBalance(83));
        GameEngine engine = new GameEngine(game, 7026);
        engine.execute(new RedeemMortgageCommand(12));
        assertEquals(0, player(engine).getBalance());
        assertFalse(game(engine).isMortgaged(12));
    }

    @Test
    void shouldRejectMortgageIfAnyStreetOfGroupHasBuilding() {
        GameEngine engine = new GameEngine(owned(1, 3).withBuilding(1), 7026);
        assertRejected(engine, new MortgageCommand(1));
        assertRejected(engine, new MortgageCommand(3));
        engine.execute(new SellBuildingCommand(1));
        engine.execute(new MortgageCommand(3));
        assertTrue(game(engine).isMortgaged(3));
    }

    @Test
    void shouldRequireRedemptionOfWholeGroupBeforeConstruction() {
        GameEngine engine = new GameEngine(owned(1, 3).withMortgage(3), 7026);
        assertRejected(engine, new BuildCommand(1));
        assertRejected(engine, new BuildCommand(3));
        engine.execute(new RedeemMortgageCommand(3));
        engine.execute(new BuildCommand(1));
    }

    @ParameterizedTest
    @ValueSource(ints = {3, 5, 12})
    void shouldChargeNoRentForMortgagedProperty(int index) {
        GameState game = owned(index).withMortgage(index).nextPlayer();
        game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(index - 3));
        GameEngine engine = new GameEngine(game, 7026);
        int ownerBalance = game.getPlayer("p1").getBalance();
        ActionResult result = engine.execute(ROLL);
        assertEquals(1500, player(engine).getBalance());
        assertEquals(ownerBalance, game(engine).getPlayer("p1").getBalance());
        assertTrue(result.snapshot().debt().isEmpty());
        assertFalse(result.events().stream().anyMatch(GameEvent.MoneyChanged.class::isInstance));
        assertFalse(result.events().stream().anyMatch(GameEvent.RentPaid.class::isInstance));
        assertEquals(TurnPhase.TURN_END, result.snapshot().phase());
    }

    @Test
    void shouldKeepMonopolyAndCountMortgagedSiblingsForOtherPropertyRent() {
        GameState brown = owned(1, 3).withMortgage(1).nextPlayer();
        assertTrue(brown.hasMonopoly("p1", ColorGroup.BROWN));
        assertEquals(8, RentCalculator.calculate(brown, 3, new DiceRoll(1, 2)));
        GameState railroads = owned(5, 15).withMortgage(15).nextPlayer();
        assertEquals(50, RentCalculator.calculate(railroads, 5, new DiceRoll(1, 2)));
        GameState utilities = owned(12, 28).withMortgage(28).nextPlayer();
        assertEquals(30, RentCalculator.calculate(utilities, 12, new DiceRoll(1, 2)));
    }

    @Test
    void shouldAllowManagementInStableTurnPhasesWithoutConsumingDice() {
        GameState initial = owned(1, 3);
        initial = initial.withCurrentPlayer(initial.getCurrentPlayer().withPosition(2));
        GameEngine engine = new GameEngine(initial, 7026);
        engine.execute(new BuildCommand(1)); // до броска
        engine.execute(ROLL); // 1+2 → свободная дорога 5
        assertEquals(TurnPhase.AWAITING_PURCHASE, engine.getSnapshot().phase());
        engine.execute(new SellBuildingCommand(1));
        engine.execute(new BuyPropertyCommand());
        assertEquals(TurnPhase.TURN_END, engine.getSnapshot().phase());
        engine.execute(new MortgageCommand(5));
        engine.execute(new RedeemMortgageCommand(5));
        engine.execute(END);
        engine.execute(ROLL);
        assertEquals(new DiceRoll(3, 6), engine.getSnapshot().lastRoll().orElseThrow());

        GameState card = owned(1, 3);
        card = card.withCurrentPlayer(card.getCurrentPlayer().withPosition(4));
        GameEngine decision = new GameEngine(card, 7026);
        decision.execute(ROLL); // шанс
        assertEquals(TurnPhase.TURN_END, decision.getSnapshot().phase());
        decision.execute(new BuildCommand(1));
    }

    @Test
    void shouldRejectAllManagementDuringAuctionOrResolving() {
        GameState initial = owned(1, 3);
        initial = initial.withCurrentPlayer(initial.getCurrentPlayer().withPosition(2));
        GameEngine engine = new GameEngine(initial, 7026);
        engine.execute(ROLL);
        engine.execute(new DeclinePurchaseCommand());
        for (GameCommand command : managementCommands()) {
            assertRejected(engine, command);
        }
        TurnContext context = new TurnContext(initial, 7026);
        ResolvingCellState resolving = new ResolvingCellState();
        List<Consumer<TurnContext>> actions = List.of(c -> resolving.build(c, 1),
                c -> resolving.sellBuilding(c, 1), c -> resolving.sellAllBuildings(c, ColorGroup.BROWN),
                c -> resolving.mortgage(c, 1), c -> resolving.redeemMortgage(c, 1));
        for (Consumer<TurnContext> action : actions) {
            assertThrows(InvalidCommandException.class, () -> action.accept(context));
        }
    }

    @Test
    void shouldRestrictEveryManagementOperationToOwner() {
        GameState foreign = buildGroup(owned(1, 3), ColorGroup.BROWN, 1).nextPlayer();
        GameEngine engine = new GameEngine(foreign, 7026);
        for (GameCommand command : managementCommands()) {
            assertRejected(engine, command);
        }
        GameEngine mortgaged = new GameEngine(owned(1, 3).withMortgage(1).nextPlayer(), 7026);
        assertRejected(mortgaged, new RedeemMortgageCommand(1));
    }

    @Test
    void shouldRaiseCashByMortgageAndSettleFullRentDebt() {
        GameState state = owned(3).nextPlayer();
        state = state.withCurrentPlayer(state.getCurrentPlayer().withPosition(5)).withPurchase(5);
        state = state.withCurrentPlayer(state.getCurrentPlayer().withBalance(0).withPosition(0));
        GameEngine engine = new GameEngine(state, 7026);
        engine.execute(ROLL); // аренда 4 за улицу 3
        GameSnapshot indebted = engine.getSnapshot();
        int creditorBalance = game(engine).getPlayer("p1").getBalance();
        assertEquals(TurnPhase.DEBT, indebted.phase());
        assertRejected(engine, new BuildCommand(5));
        assertRejected(engine, new RedeemMortgageCommand(5));
        ActionResult result = engine.execute(new MortgageCommand(5));
        assertEquals(96, player(engine).getBalance());
        assertEquals(creditorBalance + 4, game(engine).getPlayer("p1").getBalance());
        assertTrue(result.snapshot().debt().isEmpty());
        assertEquals(TurnPhase.TURN_END, result.snapshot().phase());
        assertTrue(result.events().contains(new GameEvent.DebtSettled(indebted.debt().orElseThrow())));
        assertTrue(result.events().contains(new GameEvent.RentPaid("p2", "p1", 3, 4)));
        assertFalse(indebted.game().isMortgaged(5));
        assertEquals(0, indebted.game().getCurrentPlayer().getBalance());
    }

    @Test
    void shouldAccumulateCashWithoutPartialTaxPaymentsAndResumeExtraRoll() {
        GameState state = owned(37, 12);
        state = state.withCurrentPlayer(state.getCurrentPlayer().withBalance(0).withPosition(0));
        GameEngine engine = new GameEngine(state, 28398); // 2+2 → налог 200
        engine.execute(ROLL);
        Debt debt = engine.getSnapshot().debt().orElseThrow();
        engine.execute(new MortgageCommand(37));
        assertEquals(175, player(engine).getBalance());
        assertEquals(debt, engine.getSnapshot().debt().orElseThrow());
        assertEquals(TurnPhase.DEBT, engine.getSnapshot().phase());
        engine.execute(new MortgageCommand(12));
        assertEquals(50, player(engine).getBalance());
        assertTrue(engine.getSnapshot().debt().isEmpty());
        assertEquals(TurnPhase.AWAITING_ROLL, engine.getSnapshot().phase());
        engine.execute(ROLL);
        assertEquals(new DiceRoll(1, 2), engine.getSnapshot().lastRoll().orElseThrow());
    }

    @Test
    void shouldSellHouseToSettleRentDebt() {
        GameState state = owned(6).nextPlayer();
        for (int index : new int[]{1, 3}) {
            state = state.withCurrentPlayer(state.getCurrentPlayer().withPosition(index)).withPurchase(index);
        }
        state = buildGroup(state, ColorGroup.BROWN, 1);
        state = state.withCurrentPlayer(state.getCurrentPlayer().withBalance(0).withPosition(3));
        GameEngine engine = new GameEngine(state, 7026); // аренда 6 за улицу 6
        engine.execute(ROLL);
        engine.execute(new SellBuildingCommand(1));
        assertEquals(19, player(engine).getBalance());
        assertEquals(0, game(engine).getBuildingLevel(1));
        assertEquals(1, game(engine).getBuildingLevel(3));
        assertEquals(31, game(engine).getBank().getAvailableHouses());
        assertEquals(TurnPhase.TURN_END, engine.getSnapshot().phase());
    }

    @Test
    void shouldContinueJailReleaseAfterMortgagePaysMandatoryFine() {
        GameState state = owned(5);
        Player prisoner = state.getCurrentPlayer().withBalance(0).sentToJail()
                .afterFailedJailAttempt().afterFailedJailAttempt();
        GameEngine engine = new GameEngine(state.withCurrentPlayer(prisoner), 7026);
        engine.execute(ROLL);
        assertEquals(TurnPhase.DEBT, engine.getSnapshot().phase());
        engine.execute(new MortgageCommand(5));
        assertFalse(player(engine).isInJail());
        assertEquals(13, player(engine).getPosition());
        assertEquals(50, player(engine).getBalance());
        assertEquals(TurnPhase.AWAITING_PURCHASE, engine.getSnapshot().phase());
        assertEquals(new DiceRoll(1, 2), engine.getSnapshot().lastRoll().orElseThrow());
    }

    @Test
    void shouldCreateNewRentDebtAfterMandatoryJailFineIsSettled() {
        GameState state = buildGroup(owned(11, 13, 14), ColorGroup.PINK, 2).nextPlayer();
        state = state.withCurrentPlayer(state.getCurrentPlayer().withPosition(5)).withPurchase(5);
        Player prisoner = state.getCurrentPlayer().withBalance(0).sentToJail()
                .afterFailedJailAttempt().afterFailedJailAttempt();
        GameEngine engine = new GameEngine(state.withCurrentPlayer(prisoner), 7026);
        engine.execute(ROLL); // третья неудачная попытка, долг 50 банку
        engine.execute(new MortgageCommand(5)); // 100, оплата 50, затем движение на улицу 13
        assertFalse(player(engine).isInJail());
        assertEquals(13, player(engine).getPosition());
        assertEquals(50, player(engine).getBalance());
        Debt newDebt = engine.getSnapshot().debt().orElseThrow();
        assertEquals(Debt.Reason.RENT, newDebt.reason());
        assertEquals(150, newDebt.amount());
        assertEquals(TurnPhase.DEBT, engine.getSnapshot().phase());
    }

    @Test
    void shouldRollbackMortgageIfSettlingDebtOverflowsCreditorBalance() {
        GameState state = owned(3);
        state = state.withCurrentPlayer(state.getCurrentPlayer().withBalance(Integer.MAX_VALUE)).nextPlayer();
        state = state.withCurrentPlayer(state.getCurrentPlayer().withPosition(5)).withPurchase(5);
        state = state.withCurrentPlayer(state.getCurrentPlayer().withBalance(0).withPosition(0));
        GameEngine engine = new GameEngine(state, 7026);
        engine.execute(ROLL);
        GameSnapshot before = engine.getSnapshot();
        assertThrows(ArithmeticException.class, () -> engine.execute(new MortgageCommand(5)));
        assertEquals(before, engine.getSnapshot());
        assertFalse(game(engine).isMortgaged(5));
        assertEquals(0, player(engine).getBalance());
        assertEquals(4, engine.getSnapshot().debt().orElseThrow().amount());
    }

    @Test
    void shouldRollbackBuildingAndMortgageOnBalanceOverflow() {
        GameState improved = buildGroup(owned(1, 3), ColorGroup.BROWN, 1);
        improved = improved.withCurrentPlayer(improved.getCurrentPlayer().withBalance(Integer.MAX_VALUE));
        GameEngine seller = new GameEngine(improved, 7026);
        GameSnapshot before = seller.getSnapshot();
        assertThrows(ArithmeticException.class, () -> seller.execute(new SellBuildingCommand(1)));
        assertEquals(before, seller.getSnapshot());
        assertThrows(ArithmeticException.class, () -> seller.execute(new SellAllBuildingsCommand(ColorGroup.BROWN)));
        assertEquals(before, seller.getSnapshot());
        GameState empty = owned(5);
        empty = empty.withCurrentPlayer(empty.getCurrentPlayer().withBalance(Integer.MAX_VALUE));
        GameEngine pledger = new GameEngine(empty, 7026);
        GameSnapshot previous = pledger.getSnapshot();
        assertThrows(ArithmeticException.class, () -> pledger.execute(new MortgageCommand(5)));
        assertEquals(previous, pledger.getSnapshot());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 40, 0})
    void shouldRejectInvalidPropertyIndicesWithoutChanges(int index) {
        GameEngine engine = new GameEngine(owned(1, 3), 7026);
        for (GameCommand command : List.of(new BuildCommand(index), new SellBuildingCommand(index),
                new MortgageCommand(index), new RedeemMortgageCommand(index))) {
            assertRejected(engine, command);
        }
    }

    private List<GameCommand> managementCommands() {
        return List.of(new BuildCommand(1), new SellBuildingCommand(1),
                new SellAllBuildingsCommand(ColorGroup.BROWN), new MortgageCommand(1), new RedeemMortgageCommand(1));
    }

    private void assertRejected(GameEngine engine, GameCommand command) {
        GameSnapshot before = engine.getSnapshot();
        assertThrows(InvalidCommandException.class, () -> engine.execute(command));
        assertEquals(before, engine.getSnapshot());
    }

    private GameState owned(int... indices) {
        GameState game = new GameState(List.of(new Player("p1", "Анна").withBalance(1000000), new Player("p2", "Борис")));
        for (int index : indices) {
            game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(index)).withPurchase(index);
        }
        return game;
    }

    private GameState allOwned() {
        GameState game = owned();
        for (Cell cell : game.getBoard().getCells()) {
            if (cell instanceof PropertyCell) {
                game = game.withCurrentPlayer(game.getCurrentPlayer().withPosition(cell.getIndex())).withPurchase(cell.getIndex());
            }
        }
        return game;
    }

    private GameState buildGroup(GameState game, ColorGroup color, int targetLevel) {
        for (int level = 1; level <= targetLevel; level++) {
            for (Street street : game.getStreets(color)) {
                if (game.getBuildingLevel(street.getIndex()) < level) {
                    game = game.withBuilding(street.getIndex());
                }
            }
        }
        return game;
    }

    private GameState game(GameEngine engine) {
        return engine.getSnapshot().game();
    }

    private Player player(GameEngine engine) {
        return game(engine).getCurrentPlayer();
    }
}
