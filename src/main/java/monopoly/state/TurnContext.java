package monopoly.state;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Supplier;
import monopoly.model.ColorGroup;
import monopoly.engine.RentCalculator;
import monopoly.model.Debt;
import monopoly.model.PendingAuction;
import monopoly.model.PropertyCell;
import monopoly.engine.ActionResult;
import monopoly.engine.GameSnapshot;
import monopoly.engine.InvalidCommandException;
import monopoly.event.GameEvent;
import monopoly.model.Board;
import monopoly.model.Cell;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;

/**
 * Рабочие данные состояний. Движок хранит свой экземпляр приватно и возвращает только снимки.
 * Генератор принадлежит этому контексту и наружу не передаётся.
 */
public final class TurnContext {
    private final Random random;
    private final List<GameEvent> events = new ArrayList<>();
    private GameState game;
    private TurnState state = new AwaitingRollState();
    private DiceRoll lastRoll;
    private int consecutiveDoubles;
    private boolean extraRoll;
    private Debt debt;
    private PendingAuction pendingAuction;
    private final long seed;
    private long rollCount;

    public TurnContext(GameState initialState, long seed) {
        this.game = initialState;
        this.seed = seed;
        this.random = new Random(seed);
    }

    public GameState getGame() {
        return game;
    }

    public Player getPlayer() {
        return game.getCurrentPlayer();
    }

    public TurnState getState() {
        return state;
    }

    public Cell getCell() {
        return game.getBoard().getCell(getPlayer().getPosition());
    }

    public void updatePlayer(Player player) {
        game = game.withCurrentPlayer(player);
    }

    public DiceRoll rollDice() {
        lastRoll = new DiceRoll(random.nextInt(6) + 1, random.nextInt(6) + 1);
        rollCount++;
        addEvent(new GameEvent.DiceRolled(getPlayer().getId(), lastRoll));
        return lastRoll;
    }

    public int getConsecutiveDoubles() {
        return consecutiveDoubles;
    }

    public void setConsecutiveDoubles(int count) {
        consecutiveDoubles = count;
    }

    public boolean hasExtraRoll() {
        return extraRoll;
    }

    public void setExtraRoll(boolean extraRoll) {
        this.extraRoll = extraRoll;
    }

    public void transitionTo(TurnState next) {
        addEvent(new GameEvent.PhaseChanged(state.getPhase(), next.getPhase()));
        state = next;
    }

    public void addEvent(GameEvent event) {
        events.add(event);
    }

    public boolean hasDebt() {
        return debt != null;
    }

    public boolean payBank(int amount, Debt.Reason reason) {
        return requestPayment(amount, Optional.empty(), reason);
    }

    private boolean requestPayment(int amount, Optional<String> creditorId, Debt.Reason reason) {
        if (getPlayer().getBalance() < amount) {
            debt = new Debt(getPlayer().getId(), creditorId, amount, reason);
            addEvent(new GameEvent.DebtCreated(debt));
            return false;
        }
        GameState updated = creditorId.isPresent()
                ? game.transferTo(creditorId.orElseThrow(), amount) : game.payBank(amount);
        GameEvent.MoneyReason moneyReason = GameEvent.MoneyReason.valueOf(reason.name());
        game = updated;
        addEvent(new GameEvent.MoneyChanged(getPlayer().getId(), -amount, moneyReason));
        creditorId.ifPresent(id -> addEvent(new GameEvent.MoneyChanged(id, amount, moneyReason)));
        return true;
    }

    public void handleProperty(PropertyCell property) {
        Optional<Player> owner = game.getOwner(property.getIndex());
        if (owner.isEmpty()) {
            addEvent(new GameEvent.PurchaseOffered(getPlayer().getId(), property.getIndex(), property.getPrice()));
            return;
        }
        if (owner.orElseThrow().getId().equals(getPlayer().getId())) {
            return;
        }
        int rent = RentCalculator.calculate(game, property.getIndex(), lastRoll);
        if (rent == 0) {
            return;
        }
        String ownerId = owner.orElseThrow().getId();
        if (requestPayment(rent, Optional.of(ownerId), Debt.Reason.RENT)) {
            addEvent(new GameEvent.RentPaid(getPlayer().getId(), ownerId, property.getIndex(), rent));
        }
    }

    public void buyProperty() {
        PropertyCell property = requireFreeProperty();
        if (getPlayer().getBalance() < property.getPrice()) {
            throw new InvalidCommandException("Недостаточно денег для покупки, можно отказаться");
        }
        game = game.withPurchase(property.getIndex());
        addEvent(new GameEvent.MoneyChanged(getPlayer().getId(), -property.getPrice(), GameEvent.MoneyReason.PURCHASE));
        addEvent(new GameEvent.PropertyPurchased(getPlayer().getId(), property.getIndex(), property.getPrice()));
        finishLanding();
    }

    public void declinePurchase() {
        PropertyCell property = requireFreeProperty();
        pendingAuction = new PendingAuction(property.getIndex(), getPlayer().getId());
        addEvent(new GameEvent.AuctionRequested(pendingAuction));
        transitionTo(new AwaitingAuctionState());
    }

    private PropertyCell requireFreeProperty() {
        if (!(getCell() instanceof PropertyCell property) || game.getOwner(property.getIndex()).isPresent()) {
            throw new InvalidCommandException("На клетке нет свободной недвижимости");
        }
        return property;
    }

    public void finishLanding() {
        if (extraRoll) {
            transitionTo(new AwaitingRollState());
        } else {
            transitionTo(new TurnEndState());
        }
    }

    public void build(int index) {
        GameState before = applyPropertyChange(() -> game.withBuilding(index), GameEvent.MoneyReason.BUILDING_PURCHASE);
        addBuildingEvent(before, index);
    }

    public void sellBuilding(int index) {
        GameState before = applyPropertyChange(() -> game.withSoldBuilding(index), GameEvent.MoneyReason.BUILDING_SALE);
        addBuildingEvent(before, index);
        settleDebtIfPossible();
    }

    public void sellAllBuildings(ColorGroup color) {
        GameState before = applyPropertyChange(() -> game.withAllBuildingsSold(color), GameEvent.MoneyReason.BUILDING_SALE);
        before.getStreets(color).stream().filter(street -> before.getBuildingLevel(street.getIndex()) > 0)
                .forEach(street -> addBuildingEvent(before, street.getIndex()));
        settleDebtIfPossible();
    }

    public void mortgage(int index) {
        applyPropertyChange(() -> game.withMortgage(index), GameEvent.MoneyReason.MORTGAGE);
        int amount = ((PropertyCell) game.getBoard().getCell(index)).getMortgageValue();
        addEvent(new GameEvent.PropertyMortgaged(getPlayer().getId(), index, amount));
        settleDebtIfPossible();
    }

    public void redeemMortgage(int index) {
        applyPropertyChange(() -> game.withRedeemedMortgage(index), GameEvent.MoneyReason.MORTGAGE_REDEMPTION);
        int cost = ((PropertyCell) game.getBoard().getCell(index)).getRedemptionCost();
        addEvent(new GameEvent.MortgageRedeemed(getPlayer().getId(), index, cost));
    }

    private GameState applyPropertyChange(Supplier<GameState> change, GameEvent.MoneyReason reason) {
        GameState before = game;
        try {
            game = change.get();
        } catch (IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException exception) {
            throw new InvalidCommandException(exception.getMessage());
        }
        int amount = getPlayer().getBalance() - before.getCurrentPlayer().getBalance();
        addEvent(new GameEvent.MoneyChanged(getPlayer().getId(), amount, reason));
        return before;
    }

    private void addBuildingEvent(GameState before, int index) {
        addEvent(new GameEvent.BuildingChanged(getPlayer().getId(), index,
                before.getBuildingLevel(index), game.getBuildingLevel(index)));
    }

    private void settleDebtIfPossible() {
        if (debt == null || getPlayer().getBalance() < debt.amount()) {
            return;
        }
        Debt settled = debt;
        requestPayment(settled.amount(), settled.creditorId(), settled.reason());
        debt = null;
        addEvent(new GameEvent.DebtSettled(settled));
        if (settled.reason() == Debt.Reason.RENT) {
            addEvent(new GameEvent.RentPaid(getPlayer().getId(), settled.creditorId().orElseThrow(),
                    getPlayer().getPosition(), settled.amount()));
        }
        if (settled.reason() == Debt.Reason.JAIL_FINE) {
            releaseFromJail();
            movePlayer(lastRoll.total());
            transitionTo(new ResolvingCellState());
            getState().resolveCell(this);
        } else {
            finishLanding();
        }
    }

    public void movePlayer(int steps) {
        Player player = getPlayer();
        int destination = player.getPosition() + steps;
        updatePlayer(player.withPosition(destination % Board.SIZE));
        addEvent(new GameEvent.PlayerMoved(player.getId(), player.getPosition(), getPlayer().getPosition()));
        if (destination >= Board.SIZE) {
            updatePlayer(getPlayer().withBalance(Math.addExact(getPlayer().getBalance(), 200)));
            addEvent(new GameEvent.MoneyChanged(player.getId(), 200, GameEvent.MoneyReason.PASS_GO));
        }
    }

    public void sendToJail(GameEvent.JailReason reason) {
        Player player = getPlayer();
        updatePlayer(player.sentToJail());
        extraRoll = false;
        addEvent(new GameEvent.PlayerMoved(player.getId(), player.getPosition(), 10));
        addEvent(new GameEvent.SentToJail(player.getId(), reason));
    }

    public void releaseFromJail() {
        updatePlayer(getPlayer().releasedFromJail());
        addEvent(new GameEvent.ReleasedFromJail(getPlayer().getId()));
    }

    public void requireNoDebt() {
        if (debt != null) {
            throw new InvalidCommandException("Сначала необходимо урегулировать долг игрока");
        }
    }

    public void advancePlayer() {
        game = game.nextPlayer();
        consecutiveDoubles = 0;
        extraRoll = false;
        lastRoll = null;
        transitionTo(new AwaitingRollState());
        addEvent(new GameEvent.TurnStarted(getPlayer().getId()));
    }

    /** Выполняет одну операцию с откатом модели, событий и бросков при исключении. */
    public ActionResult perform(Consumer<TurnState> action) {
        GameSnapshot before = snapshot();
        TurnState previousState = state;
        boolean previousExtraRoll = extraRoll;
        long previousRollCount = rollCount;
        events.clear();
        try {
            action.accept(state);
            return result();
        } catch (RuntimeException exception) {
            game = before.game();
            state = previousState;
            lastRoll = before.lastRoll().orElse(null);
            consecutiveDoubles = before.consecutiveDoubles();
            debt = before.debt().orElse(null);
            pendingAuction = before.pendingAuction().orElse(null);
            extraRoll = previousExtraRoll;
            if (rollCount != previousRollCount) {
                // Повторяем использованные броски тем же Random только при откате.
                random.setSeed(seed);
                for (long roll = 0; roll < previousRollCount; roll++) {
                    random.nextInt(6);
                    random.nextInt(6);
                }
                rollCount = previousRollCount;
            }
            events.clear();
            throw exception;
        }
    }

    public GameSnapshot snapshot() {
        return new GameSnapshot(game, state.getPhase(), consecutiveDoubles, Optional.ofNullable(lastRoll),
                Optional.ofNullable(debt), Optional.ofNullable(pendingAuction));
    }

    public ActionResult result() {
        return new ActionResult(snapshot(), events);
    }
}
