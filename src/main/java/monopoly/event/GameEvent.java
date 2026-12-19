package monopoly.event;

import java.util.List;
import java.util.Optional;
import monopoly.model.DiceRoll;
import monopoly.model.auction.AuctionBid;
import monopoly.model.auction.PendingAuction;
import monopoly.model.board.CellType;
import monopoly.model.card.Card;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.state.TurnPhase;

/** Неизменяемые факты, которые интерфейс может отображать после действия. */
public interface GameEvent {
    record DiceRolled(String playerId, DiceRoll roll) implements GameEvent { }
    record PlayerMoved(String playerId, int from, int to) implements GameEvent { }
    record MoneyChanged(String playerId, int amount, MoneyReason reason) implements GameEvent { }
    record CellResolved(String playerId, int position, CellType type) implements GameEvent { }
    record SentToJail(String playerId, JailReason reason) implements GameEvent { }
    record JailAttemptFailed(String playerId, int attempts) implements GameEvent { }
    record ReleasedFromJail(String playerId) implements GameEvent { }
    record TurnStarted(String playerId) implements GameEvent { }
    record PhaseChanged(TurnPhase from, TurnPhase to) implements GameEvent { }

    record PurchaseOffered(String playerId, int propertyIndex, int price) implements GameEvent { }
    record PropertyPurchased(String playerId, int propertyIndex, int price) implements GameEvent { }
    record RentPaid(String payerId, String ownerId, int propertyIndex, int amount) implements GameEvent { }
    record DebtCreated(Debt debt) implements GameEvent { }
    record AuctionRequested(PendingAuction auction) implements GameEvent { }

    /** Открытые торги с основанием аукциона и всеми первоначальными участниками. */
    record AuctionStarted(PendingAuction request, List<String> participants) implements GameEvent {
        public AuctionStarted {
            participants = List.copyOf(participants);
        }
    }
    /** Принятая новая максимальная ставка. Деньги до завершения не списываются. */
    record AuctionBidRaised(int propertyIndex, AuctionBid bid) implements GameEvent { }
    /** Окончательный выход участника из текущих торгов. */
    record AuctionParticipantWithdrawn(int propertyIndex, String playerId) implements GameEvent { }
    /** Итог торгов. Пустая выигравшая ставка обозначает завершение без продажи. */
    record AuctionFinished(int propertyIndex, Optional<AuctionBid> winningBid) implements GameEvent { }

    /** Получение верхней карточки указанным игроком. */
    record CardDrawn(String playerId, Card card) implements GameEvent { }
    /** Завершение эффекта карточки, включая все обязательные платежи. */
    record CardApplied(String playerId, Card card) implements GameEvent { }
    /** Возвращение карточки в низ исходной колоды. */
    record CardReturned(String playerId, Card card) implements GameEvent { }
    /** Отдельный бросок для аренды предприятия по карточке. */
    record UtilityRentRolled(String playerId, DiceRoll roll) implements GameEvent { }
    /** Использование удержанной карточки освобождения. */
    record JailCardUsed(String playerId, DeckType source) implements GameEvent { }

    /** Выбытие должника и передача денег и объектов по непогашенному обязательству. */
    record PlayerBankrupt(Debt obligation, int cashTransferred, List<Integer> properties) implements GameEvent {
        public PlayerBankrupt {
            properties = List.copyOf(properties);
        }
    }
    /** Получатель сохранил залог, выплатив обязательные проценты. */
    record InheritedMortgageKept(String playerId, int propertyIndex, int interest) implements GameEvent { }
    /** Прерванная банкротством или завершением партии цепочка карточек. */
    record CardCancelled(String playerId, Card card) implements GameEvent { }
    /** Завершение партии с единственным активным игроком. */
    record GameFinished(String winnerId) implements GameEvent { }

    record BuildingChanged(String playerId, int streetIndex, int fromLevel, int toLevel) implements GameEvent { }
    record PropertyMortgaged(String playerId, int propertyIndex, int amount) implements GameEvent { }
    record MortgageRedeemed(String playerId, int propertyIndex, int cost) implements GameEvent { }
    record DebtSettled(Debt debt) implements GameEvent { }

    enum MoneyReason { PASS_GO, TAX, JAIL_FINE, PURCHASE, RENT, BUILDING_PURCHASE, BUILDING_SALE, MORTGAGE, MORTGAGE_REDEMPTION, AUCTION_PURCHASE, CARD, MORTGAGE_INTEREST, BANKRUPTCY }
    enum JailReason { THREE_DOUBLES, GO_TO_JAIL_CELL, CARD }
}
