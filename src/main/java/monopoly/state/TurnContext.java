package monopoly.state;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Supplier;
import monopoly.engine.ActionResult;
import monopoly.engine.GameSnapshot;
import monopoly.engine.InvalidCommandException;
import monopoly.engine.RentCalculator;
import monopoly.event.GameEvent;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.auction.Auction;
import monopoly.model.auction.AuctionBid;
import monopoly.model.auction.PendingAuction;
import monopoly.model.board.Board;
import monopoly.model.board.Cell;
import monopoly.model.card.Card;
import monopoly.model.card.CardEffect;
import monopoly.model.card.CardEffectTarget;
import monopoly.model.card.Deck;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.model.finance.MortgageInheritance;
import monopoly.model.property.ColorGroup;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Street;
import monopoly.model.property.Utility;
import monopoly.state.decision.AwaitingAuctionState;
import monopoly.state.decision.DebtState;
import monopoly.state.decision.MortgageInheritanceState;
import monopoly.state.turn.AwaitingRollState;
import monopoly.state.turn.GameOverState;
import monopoly.state.turn.ResolvingCellState;
import monopoly.state.turn.TurnEndState;

/**
 * Рабочие данные состояний. Движок хранит свой экземпляр приватно и возвращает только снимки.
 * Генератор принадлежит этому контексту и наружу не передаётся.
 */
public final class TurnContext implements CardEffectTarget {
    private final Random random;
    private final List<GameEvent> events = new ArrayList<>();
    private GameState game;
    private TurnState state = new AwaitingRollState();
    private DiceRoll lastRoll;
    private int consecutiveDoubles;
    private boolean extraRoll;
    private Debt debt;
    private Auction auction;
    private final long seed;
    private long rollCount;
    private Map<DeckType, Deck<Card>> decks;
    private Map<DeckType, String> jailCardHolders = Map.of();
    private List<Card> pendingCards = List.of();
    private List<Debt> pendingCardPayments = List.of();
    private boolean landingPending;
    private int cardRentMultiplier = 1;
    private boolean utilityCardRent;
    private MortgageInheritance mortgageInheritance;
    private List<PendingAuction> queuedBankAuctions = List.of();
    private boolean startNextTurnAfterBankruptcy;

    public TurnContext(GameState initialState, long seed) {
        this.game = initialState;
        this.seed = seed;
        this.random = new Random(seed);
        this.decks = Map.of(DeckType.CHANCE, DeckType.CHANCE.createDeck(random),
                DeckType.COMMUNITY_CHEST, DeckType.COMMUNITY_CHEST.createDeck(random));
        if (game.getWinner().isPresent()) {
            state = new GameOverState();
        }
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
        lastRoll = nextDiceRoll();
        addEvent(new GameEvent.DiceRolled(getPlayer().getId(), lastRoll));
        return lastRoll;
    }

    private DiceRoll nextDiceRoll() {
        DiceRoll roll = new DiceRoll(random.nextInt(6) + 1, random.nextInt(6) + 1);
        rollCount++;
        return roll;
    }

    public int getConsecutiveDoubles() {
        return consecutiveDoubles;
    }

    public void setConsecutiveDoubles(int count) {
        consecutiveDoubles = count;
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
        return requestPayment(new Debt(getPlayer().getId(), creditorId, amount, reason));
    }

    private boolean requestPayment(Debt payment) {
        if (game.getPlayer(payment.debtorId()).getBalance() < payment.amount()) {
            debt = payment;
            addEvent(new GameEvent.DebtCreated(debt));
            return false;
        }
        String turnPlayerId = getPlayer().getId();
        GameState payerState = game.withCurrentPlayerId(payment.debtorId());
        GameState updated = payment.creditorId().isPresent()
                ? payerState.transferTo(payment.creditorId().orElseThrow(), payment.amount())
                : payerState.payBank(payment.amount());
        GameEvent.MoneyReason reason = GameEvent.MoneyReason.valueOf(payment.reason().name());
        game = updated.withCurrentPlayerId(turnPlayerId);
        addEvent(new GameEvent.MoneyChanged(payment.debtorId(), -payment.amount(), reason));
        payment.creditorId().ifPresent(id -> addEvent(new GameEvent.MoneyChanged(id, payment.amount(), reason)));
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
        int rent;
        if (utilityCardRent && property instanceof Utility && !game.isMortgaged(property.getIndex())) {
            DiceRoll utilityRoll = nextDiceRoll();
            addEvent(new GameEvent.UtilityRentRolled(getPlayer().getId(), utilityRoll));
            rent = utilityRoll.total() * 10;
        } else {
            rent = RentCalculator.calculate(game, property.getIndex(), lastRoll) * cardRentMultiplier;
        }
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
        PendingAuction request = new PendingAuction(property.getIndex(), getPlayer().getId());
        openAuction(request);
    }

    private void openAuction(PendingAuction request) {
        auction = new Auction(request, game.getActivePlayers().stream().map(Player::getId).toList());
        addEvent(new GameEvent.AuctionRequested(request));
        addEvent(new GameEvent.AuctionStarted(auction.getRequest(), auction.getParticipants()));
        transitionTo(new AwaitingAuctionState());
    }

    /** Принимает ставку по актуальному балансу участника и проверяет завершение торгов. */
    public void raiseBid(String playerId, int amount) {
        try {
            Player bidder = game.getPlayer(playerId);
            auction = auction.withBid(playerId, amount, bidder.getBalance());
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw new InvalidCommandException(exception.getMessage());
        }
        addEvent(new GameEvent.AuctionBidRaised(auction.getRequest().propertyIndex(), auction.getHighestBid().orElseThrow()));
        finishAuctionIfReady();
    }

    /** Фиксирует окончательный выход участника и проверяет завершение торгов. */
    public void withdrawFromAuction(String playerId) {
        try {
            auction = auction.withoutParticipant(playerId);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw new InvalidCommandException(exception.getMessage());
        }
        addEvent(new GameEvent.AuctionParticipantWithdrawn(auction.getRequest().propertyIndex(), playerId));
        finishAuctionIfReady();
    }

    private void finishAuctionIfReady() {
        if (!auction.isFinished()) {
            return;
        }
        PendingAuction request = auction.getRequest();
        int index = request.propertyIndex();
        Optional<AuctionBid> winner = auction.getWinningBid();
        if (winner.isPresent()) {
            AuctionBid bid = winner.orElseThrow();
            game = game.withAuctionPurchase(auction);
            addEvent(new GameEvent.MoneyChanged(bid.playerId(), -bid.amount(), GameEvent.MoneyReason.AUCTION_PURCHASE));
            addEvent(new GameEvent.PropertyPurchased(bid.playerId(), index, bid.amount()));
        }
        addEvent(new GameEvent.AuctionFinished(index, winner));
        auction = null;
        if (request.reason() == PendingAuction.Reason.BANKRUPTCY) {
            resumeAfterBankruptcy();
        } else {
            finishLanding();
        }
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
        addEvent(new GameEvent.PropertyMortgaged(getFinancialPlayerId(), index, amount));
        settleDebtIfPossible();
    }

    public void redeemMortgage(int index) {
        applyPropertyChange(() -> game.withRedeemedMortgage(index), GameEvent.MoneyReason.MORTGAGE_REDEMPTION);
        int cost = ((PropertyCell) game.getBoard().getCell(index)).getRedemptionCost();
        addEvent(new GameEvent.MortgageRedeemed(getFinancialPlayerId(), index, cost));
    }

    private String getFinancialPlayerId() {
        if (debt != null) {
            return debt.debtorId();
        }
        return mortgageInheritance == null ? getPlayer().getId() : mortgageInheritance.ownerId();
    }

    private GameState applyPropertyChange(Supplier<GameState> change, GameEvent.MoneyReason reason) {
        GameState before = game;
        String actorId = getFinancialPlayerId();
        try {
            game = game.withCurrentPlayerId(actorId);
            game = change.get().withCurrentPlayerId(before.getCurrentPlayer().getId());
        } catch (IllegalArgumentException | IllegalStateException | IndexOutOfBoundsException exception) {
            throw new InvalidCommandException(exception.getMessage());
        }
        int amount = game.getPlayer(actorId).getBalance() - before.getPlayer(actorId).getBalance();
        addEvent(new GameEvent.MoneyChanged(actorId, amount, reason));
        return before;
    }

    private void addBuildingEvent(GameState before, int index) {
        addEvent(new GameEvent.BuildingChanged(getFinancialPlayerId(), index,
                before.getBuildingLevel(index), game.getBuildingLevel(index)));
    }

    private void settleDebtIfPossible() {
        if (debt == null || game.getPlayer(debt.debtorId()).getBalance() < debt.amount()) {
            return;
        }
        Debt settled = debt;
        requestPayment(settled);
        debt = null;
        addEvent(new GameEvent.DebtSettled(settled));
        if (settled.reason() == Debt.Reason.MORTGAGE_INTEREST) {
            int index = mortgageInheritance.propertyIndices().get(0);
            addEvent(new GameEvent.InheritedMortgageKept(settled.debtorId(), index, settled.amount()));
            advanceInheritance();
            return;
        }
        if (settled.reason() == Debt.Reason.CARD) {
            pendingCardPayments = List.copyOf(pendingCardPayments.subList(1, pendingCardPayments.size()));
            processCardPayments();
            if (!hasDebt()) {
                completeCards();
                finishLanding();
            }
            return;
        }
        if (settled.reason() == Debt.Reason.RENT) {
            addEvent(new GameEvent.RentPaid(settled.debtorId(), settled.creditorId().orElseThrow(),
                    getPlayer().getPosition(), settled.amount()));
        }
        if (settled.reason() == Debt.Reason.JAIL_FINE) {
            releaseFromJail();
            movePlayer(lastRoll.total());
            transitionTo(new ResolvingCellState());
            getState().resolveCell(this);
        } else {
            completeCards();
            finishLanding();
        }
    }

    public void movePlayer(int steps) {
        Player player = getPlayer();
        int destination = player.getPosition() + steps;
        updatePlayer(player.withPosition(destination % Board.SIZE));
        addEvent(new GameEvent.PlayerMoved(player.getId(), player.getPosition(), getPlayer().getPosition()));
        if (destination >= Board.SIZE) {
            receiveGoMoney();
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

    /** Вытягивает карточку и применяет полиморфный эффект. */
    public void drawCard(DeckType type) {
        Card card = decks.get(type).top();
        setDeck(type, decks.get(type).withoutTop());
        addEvent(new GameEvent.CardDrawn(getPlayer().getId(), card));
        List<Card> updated = new ArrayList<>(pendingCards);
        updated.add(card);
        pendingCards = List.copyOf(updated);
        card.getEffect().apply(this, card);
    }

    /** Завершает эффекты цепочки и возвращает использованные обычные карточки вниз своих колод. */
    public void completeCards() {
        if (hasDebt()) {
            return;
        }
        for (int index = pendingCards.size() - 1; index >= 0; index--) {
            Card card = pendingCards.get(index);
            addEvent(new GameEvent.CardApplied(getPlayer().getId(), card));
            if (card.getEffect() != CardEffect.KEEP_JAIL_CARD) {
                returnCard(card);
            }
        }
        pendingCards = List.of();
    }

    private void setDeck(DeckType type, Deck<Card> deck) {
        Map<DeckType, Deck<Card>> updated = new EnumMap<>(DeckType.class);
        updated.putAll(decks);
        updated.put(type, deck);
        decks = Map.copyOf(updated);
    }

    private void returnCard(Card card) {
        returnCard(card, getPlayer().getId());
    }

    private void returnCard(Card card, String playerId) {
        setDeck(card.getDeckType(), decks.get(card.getDeckType()).withBottom(card));
        addEvent(new GameEvent.CardReturned(playerId, card));
    }

    @Override
    public void receiveCardMoney(int amount) {
        updatePlayer(getPlayer().withBalance(Math.addExact(getPlayer().getBalance(), amount)));
        addEvent(new GameEvent.MoneyChanged(getPlayer().getId(), amount, GameEvent.MoneyReason.CARD));
    }

    @Override
    public void payCardMoney(int amount) {
        pendingCardPayments = amount == 0 ? List.of()
                : List.of(new Debt(getPlayer().getId(), Optional.empty(), amount, Debt.Reason.CARD));
        processCardPayments();
    }

    @Override
    public void payEachByCard(int amount) {
        String payerId = getPlayer().getId();
        pendingCardPayments = game.getActivePlayers().stream().filter(player -> !player.getId().equals(payerId))
                .map(player -> new Debt(payerId, Optional.of(player.getId()), amount, Debt.Reason.CARD)).toList();
        processCardPayments();
    }

    @Override
    public void collectEachByCard(int amount) {
        String receiverId = getPlayer().getId();
        pendingCardPayments = game.getActivePlayers().stream().filter(player -> !player.getId().equals(receiverId))
                .map(player -> new Debt(player.getId(), Optional.of(receiverId), amount, Debt.Reason.CARD)).toList();
        processCardPayments();
    }

    private void processCardPayments() {
        while (!pendingCardPayments.isEmpty()) {
            if (!requestPayment(pendingCardPayments.get(0))) {
                return;
            }
            pendingCardPayments = List.copyOf(pendingCardPayments.subList(1, pendingCardPayments.size()));
        }
    }

    @Override
    public void repairByCard(int houseFee, int hotelFee) {
        int amount = game.getProperties(getPlayer().getId()).stream().filter(Street.class::isInstance)
                .mapToInt(property -> game.getHouseCount(property.getIndex()) * houseFee
                        + (game.hasHotel(property.getIndex()) ? hotelFee : 0)).sum();
        payCardMoney(amount);
    }

    @Override
    public void advanceByCard(int index) {
        Player player = getPlayer();
        updatePlayer(player.withPosition(index));
        addEvent(new GameEvent.PlayerMoved(player.getId(), player.getPosition(), index));
        if (index <= player.getPosition()) {
            receiveGoMoney();
        }
        landingPending = true;
    }

    private void receiveGoMoney() {
        updatePlayer(getPlayer().withBalance(Math.addExact(getPlayer().getBalance(), 200)));
        addEvent(new GameEvent.MoneyChanged(getPlayer().getId(), 200, GameEvent.MoneyReason.PASS_GO));
    }

    @Override
    public void retreatByCard(int steps) {
        Player player = getPlayer();
        int destination = Math.floorMod(player.getPosition() - steps, Board.SIZE);
        updatePlayer(player.withPosition(destination));
        addEvent(new GameEvent.PlayerMoved(player.getId(), player.getPosition(), destination));
        landingPending = true;
    }

    @Override
    public void jailByCard() {
        sendToJail(GameEvent.JailReason.CARD);
    }

    @Override
    public void nearestRailroadByCard() {
        cardRentMultiplier = 2;
        advanceByCard(nearestIndex(new int[]{5, 15, 25, 35}));
    }

    @Override
    public void nearestUtilityByCard() {
        utilityCardRent = true;
        advanceByCard(nearestIndex(new int[]{12, 28}));
    }

    private int nearestIndex(int[] indices) {
        for (int index : indices) {
            if (index > getPlayer().getPosition()) {
                return index;
            }
        }
        return indices[0];
    }

    @Override
    public void keepJailCard(Card card) {
        Map<DeckType, String> updated = new EnumMap<>(DeckType.class);
        updated.putAll(jailCardHolders);
        updated.put(card.getDeckType(), getPlayer().getId());
        jailCardHolders = Map.copyOf(updated);
    }

    /** Применяет удержанную карточку до броска заключённого. */
    public void useJailCard(DeckType source) {
        if (source == null || !getPlayer().isInJail() || !getPlayer().getId().equals(jailCardHolders.get(source))) {
            throw new InvalidCommandException("Нужна своя карточка освобождения и нахождение в тюрьме");
        }
        Map<DeckType, String> updated = new EnumMap<>(DeckType.class);
        updated.putAll(jailCardHolders);
        updated.remove(source);
        jailCardHolders = Map.copyOf(updated);
        returnCard(source.getJailFreeCard());
        releaseFromJail();
        addEvent(new GameEvent.JailCardUsed(getPlayer().getId(), source));
    }

    /** Начинает очередную обработку клетки в цепочке перемещений. */
    public void beginCellResolution() {
        landingPending = false;
    }

    /** Возвращает необходимость обработать клетку после перемещения карточкой. */
    public boolean hasPendingLanding() {
        return landingPending;
    }

    /** Завершает временные модификаторы аренды карточек. */
    public void clearCardRent() {
        cardRentMultiplier = 1;
        utilityCardRent = false;
    }

    /** Добровольно оплачивает освобождение до броска. Недостаток наличных допускает другие способы выхода. */
    public void payJailFine() {
        if (!getPlayer().isInJail() || getPlayer().getBalance() < Player.JAIL_FINE) {
            throw new InvalidCommandException("Нужно находиться в тюрьме и иметь 50 для добровольной выплаты");
        }
        payBank(Player.JAIL_FINE, Debt.Reason.JAIL_FINE);
        releaseFromJail();
    }

    /** Оформляет банкротство должника, сохраняя или завершая прерванный ход. */
    public void declareBankruptcy() {
        if (debt == null) {
            throw new InvalidCommandException("Банкротство требует непогашенного обязательства");
        }
        Debt obligation = debt;
        String debtorId = obligation.debtorId();
        String turnPlayerId = getPlayer().getId();
        List<PropertyCell> properties = game.getProperties(debtorId);
        int cash = game.getBankruptcyCash(debtorId);
        GameState before = game;
        game = game.withBankruptcy(obligation);
        for (PropertyCell property : properties) {
            if (property instanceof Street && before.getBuildingLevel(property.getIndex()) > 0) {
                addEvent(new GameEvent.BuildingChanged(debtorId, property.getIndex(), before.getBuildingLevel(property.getIndex()), 0));
            }
        }
        int buildingsValue = cash - before.getPlayer(debtorId).getBalance();
        if (buildingsValue > 0) {
            addEvent(new GameEvent.MoneyChanged(debtorId, buildingsValue, GameEvent.MoneyReason.BUILDING_SALE));
        }
        if (cash > 0) {
            addEvent(new GameEvent.MoneyChanged(debtorId, -cash, GameEvent.MoneyReason.BANKRUPTCY));
            obligation.creditorId().ifPresent(id -> addEvent(new GameEvent.MoneyChanged(id, cash, GameEvent.MoneyReason.BANKRUPTCY)));
        }
        addEvent(new GameEvent.PlayerBankrupt(obligation, cash, properties.stream().map(Cell::getIndex).toList()));
        transferJailCards(debtorId, obligation.creditorId());
        debt = null;
        if (mortgageInheritance != null && mortgageInheritance.ownerId().equals(debtorId)) {
            mortgageInheritance = null;
        }
        if (debtorId.equals(turnPlayerId)) {
            startNextTurnAfterBankruptcy = true;
            resetTurnData();
            cancelPendingCards(turnPlayerId);
            pendingCardPayments = List.of();
        } else {
            pendingCardPayments = pendingCardPayments.stream()
                    .filter(payment -> !game.isBankrupt(payment.debtorId()))
                    .filter(payment -> payment.creditorId().filter(game::isBankrupt).isEmpty()).toList();
        }
        if (obligation.creditorId().isPresent()) {
            List<Integer> pledged = properties.stream().map(Cell::getIndex).filter(game::isMortgaged).toList();
            if (!pledged.isEmpty()) {
                mortgageInheritance = new MortgageInheritance(obligation.creditorId().orElseThrow(), pledged);
            }
        } else {
            List<PendingAuction> updated = new ArrayList<>(queuedBankAuctions);
            properties.forEach(property -> updated.add(new PendingAuction(property.getIndex(), debtorId, PendingAuction.Reason.BANKRUPTCY)));
            queuedBankAuctions = List.copyOf(updated);
        }
        resumeAfterBankruptcy();
    }

    private void transferJailCards(String debtorId, Optional<String> creditorId) {
        Map<DeckType, String> updated = new EnumMap<>(DeckType.class);
        updated.putAll(jailCardHolders);
        for (DeckType type : DeckType.values()) {
            if (debtorId.equals(jailCardHolders.get(type))) {
                if (creditorId.isPresent()) {
                    updated.put(type, creditorId.orElseThrow());
                } else {
                    updated.remove(type);
                    returnCard(type.getJailFreeCard(), debtorId);
                }
            }
        }
        jailCardHolders = Map.copyOf(updated);
    }

    private void cancelPendingCards(String playerId) {
        for (int index = pendingCards.size() - 1; index >= 0; index--) {
            Card card = pendingCards.get(index);
            addEvent(new GameEvent.CardCancelled(playerId, card));
            if (card.getEffect() != CardEffect.KEEP_JAIL_CARD) {
                returnCard(card, playerId);
            }
        }
        pendingCards = List.of();
    }

    /** Сохраняет полученный залог с немедленной выплатой процентов. */
    public void keepInheritedMortgage(int index) {
        requireInheritedProperty(index);
        String ownerId = mortgageInheritance.ownerId();
        int interest = ((PropertyCell) game.getBoard().getCell(index)).getMortgageInterest();
        if (requestPayment(new Debt(ownerId, Optional.empty(), interest, Debt.Reason.MORTGAGE_INTEREST))) {
            addEvent(new GameEvent.InheritedMortgageKept(ownerId, index, interest));
            advanceInheritance();
        } else {
            transitionTo(new DebtState());
        }
    }

    /** Выкупает полученный залог сразу по полной цене выкупа. */
    public void redeemInheritedMortgage(int index) {
        requireInheritedProperty(index);
        redeemMortgage(index);
        advanceInheritance();
    }

    private void requireInheritedProperty(int index) {
        if (mortgageInheritance == null || mortgageInheritance.propertyIndices().get(0) != index) {
            throw new InvalidCommandException("Нужно принять решение по первому ожидающему объекту залога");
        }
    }

    private void advanceInheritance() {
        List<Integer> remaining = mortgageInheritance.propertyIndices().subList(1, mortgageInheritance.propertyIndices().size());
        mortgageInheritance = remaining.isEmpty() ? null : new MortgageInheritance(mortgageInheritance.ownerId(), remaining);
        resumeAfterBankruptcy();
    }

    private void resumeAfterBankruptcy() {
        if (game.getWinner().isPresent()) {
            debt = null;
            auction = null;
            mortgageInheritance = null;
            queuedBankAuctions = List.of();
            pendingCardPayments = List.of();
            cancelPendingCards(getPlayer().getId());
            startNextTurnAfterBankruptcy = false;
            resetTurnData();
            transitionTo(new GameOverState());
            addEvent(new GameEvent.GameFinished(game.getWinner().orElseThrow().getId()));
            return;
        }
        if (mortgageInheritance != null) {
            transitionTo(new MortgageInheritanceState());
            return;
        }
        if (!queuedBankAuctions.isEmpty()) {
            PendingAuction request = queuedBankAuctions.get(0);
            queuedBankAuctions = List.copyOf(queuedBankAuctions.subList(1, queuedBankAuctions.size()));
            openAuction(request);
            return;
        }
        if (startNextTurnAfterBankruptcy) {
            startNextTurnAfterBankruptcy = false;
            startSelectedTurn();
            return;
        }
        processCardPayments();
        if (hasDebt()) {
            transitionTo(new DebtState());
        } else {
            completeCards();
            finishLanding();
        }
    }

    public void requireNoDebt() {
        if (debt != null) {
            throw new InvalidCommandException("Сначала необходимо урегулировать долг игрока");
        }
    }

    public void advancePlayer() {
        game = game.nextPlayer();
        startSelectedTurn();
    }

    private void resetTurnData() {
        consecutiveDoubles = 0;
        extraRoll = false;
        lastRoll = null;
    }

    private void startSelectedTurn() {
        resetTurnData();
        transitionTo(new AwaitingRollState());
        addEvent(new GameEvent.TurnStarted(getPlayer().getId()));
    }

    /** Выполняет одну операцию с откатом модели, событий и бросков при исключении. */
    public ActionResult perform(Consumer<TurnState> action) {
        GameSnapshot before = snapshot();
        TurnState previousState = state;
        boolean previousExtraRoll = extraRoll;
        long previousRollCount = rollCount;
        boolean previousLandingPending = landingPending;
        int previousRentMultiplier = cardRentMultiplier;
        boolean previousUtilityRent = utilityCardRent;
        boolean previousStartNextTurn = startNextTurnAfterBankruptcy;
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
            auction = before.auction().orElse(null);
            extraRoll = previousExtraRoll;
            decks = before.decks();
            jailCardHolders = before.jailCardHolders();
            pendingCards = before.pendingCards();
            pendingCardPayments = before.pendingCardPayments();
            landingPending = previousLandingPending;
            cardRentMultiplier = previousRentMultiplier;
            utilityCardRent = previousUtilityRent;
            mortgageInheritance = before.mortgageInheritance().orElse(null);
            queuedBankAuctions = before.queuedBankAuctions();
            startNextTurnAfterBankruptcy = previousStartNextTurn;
            if (rollCount != previousRollCount) {
                // Повторяем использованные броски тем же Random только при откате.
                random.setSeed(seed);
                DeckType.CHANCE.createDeck(random);
                DeckType.COMMUNITY_CHEST.createDeck(random);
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
                Optional.ofNullable(debt), Optional.ofNullable(auction).map(Auction::getRequest), Optional.ofNullable(auction), decks, jailCardHolders, pendingCards, pendingCardPayments, Optional.ofNullable(mortgageInheritance), queuedBankAuctions);
    }

    public ActionResult result() {
        return new ActionResult(snapshot(), events);
    }
}
