package monopoly.model.auction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** Неизменяемый аукцион с историей ставок и окончательным выходом участников. */
public final class Auction {
    /** Минимальная первая ставка выбранного классического издания. */
    public static final int MINIMUM_OPENING_BID = 10;
    private static final Comparator<AuctionBid> BY_AMOUNT = Comparator.comparingInt(AuctionBid::amount);

    private final PendingAuction request;
    private final List<String> participants;
    private final Set<String> withdrawnParticipants;
    private final List<AuctionBid> bids;

    /**
     * Открывает аукцион без ставок. Очередность ставок свободная.
     * @param request недвижимость и игрок, отказавшийся от покупки
     * @param participants непустой список уникальных ID, включающий отказавшегося игрока для торгов после отказа от покупки
     * @throws NullPointerException если заявка отсутствует
     * @throws IllegalArgumentException если список или идентификаторы недопустимы
     */
    public Auction(PendingAuction request, List<String> participants) {
        this.request = Objects.requireNonNull(request, "Основание аукциона обязательно");
        if (participants == null || participants.isEmpty()
                || participants.stream().anyMatch(id -> id == null || id.isBlank())
                || new HashSet<>(participants).size() != participants.size()
                || (request.reason() == PendingAuction.Reason.DECLINED_PURCHASE
                    && !participants.contains(request.declinedByPlayerId()))) {
            throw new IllegalArgumentException("Нужны уникальные участники, включая отказавшегося игрока");
        }
        this.participants = List.copyOf(participants);
        this.withdrawnParticipants = Set.of();
        this.bids = List.of();
    }

    private Auction(PendingAuction request, List<String> participants, Set<String> withdrawnParticipants,
                    List<AuctionBid> bids) {
        this.request = request;
        this.participants = List.copyOf(participants);
        this.withdrawnParticipants = Set.copyOf(withdrawnParticipants);
        this.bids = List.copyOf(bids);
    }

    /**
     * Возвращает основание аукциона.
     * @return недвижимость и отказавшийся игрок
     */
    public PendingAuction getRequest() {
        return request;
    }

    /**
     * Возвращает всех первоначальных участников.
     * @return неизменяемый список ID в порядке игроков партии
     */
    public List<String> getParticipants() {
        return participants;
    }

    /**
     * Возвращает участников, которые ещё могут повышать ставку.
     * @return неизменяемый список активных ID в первоначальном порядке
     */
    public List<String> getActiveParticipants() {
        return participants.stream().filter(id -> !withdrawnParticipants.contains(id)).toList();
    }

    /**
     * Возвращает выбывших участников.
     * @return неизменяемое множество ID
     */
    public Set<String> getWithdrawnParticipants() {
        return withdrawnParticipants;
    }

    /**
     * Возвращает историю принятых ставок.
     * @return неизменяемый список в порядке повышения
     */
    public List<AuctionBid> getBids() {
        return bids;
    }

    /**
     * Находит максимальную принятую ставку через Comparator по сумме.
     * @return максимальная ставка или пустой Optional до первой ставки
     */
    public Optional<AuctionBid> getHighestBid() {
        return bids.stream().max(BY_AMOUNT);
    }

    /**
     * Проверяет завершение торгов.
     * @return true, если все вышли без ставок или остался один участник с максимальной ставкой
     */
    public boolean isFinished() {
        int activeCount = getActiveParticipants().size();
        return activeCount == 0 || (activeCount == 1 && !bids.isEmpty());
    }

    /**
     * Возвращает результат завершённых торгов.
     * @return выигравшая ставка, пустой Optional для незавершённых торгов или отсутствия продажи
     */
    public Optional<AuctionBid> getWinningBid() {
        return isFinished() ? getHighestBid() : Optional.empty();
    }

    /**
     * Создаёт аукцион с новой ставкой без списания денег.
     * @param playerId ID активного участника
     * @param amount полная сумма новой ставки, строго выше максимума и не меньше 10
     * @param availableBalance доступный баланс участника из текущего снимка партии
     * @return новый аукцион с добавленной ставкой
     * @throws IllegalArgumentException если ID, сумма или баланс недопустимы
     * @throws IllegalStateException если торги завершены или участник вышел
     */
    public Auction withBid(String playerId, int amount, int availableBalance) {
        requireActiveParticipant(playerId);
        if (availableBalance < 0 || amount < MINIMUM_OPENING_BID || amount > availableBalance
                || getHighestBid().filter(bid -> amount <= bid.amount()).isPresent()) {
            throw new IllegalArgumentException("Ставка должна превышать максимум и покрываться балансом");
        }
        List<AuctionBid> updated = new ArrayList<>(bids);
        updated.add(new AuctionBid(playerId, amount));
        return new Auction(request, participants, withdrawnParticipants, updated);
    }

    /**
     * Создаёт аукцион после окончательного выхода участника.
     * @param playerId ID активного участника, который не владеет максимальной ставкой
     * @return новый аукцион с выбывшим участником
     * @throws IllegalArgumentException если ID не принадлежит участнику
     * @throws IllegalStateException если торги завершены, игрок уже вышел или его ставка лидирует
     */
    public Auction withoutParticipant(String playerId) {
        requireActiveParticipant(playerId);
        if (getHighestBid().filter(bid -> bid.playerId().equals(playerId)).isPresent()) {
            throw new IllegalStateException("Максимальная ставка обязательна, сначала её должен перебить другой игрок");
        }
        Set<String> updated = new HashSet<>(withdrawnParticipants);
        updated.add(playerId);
        return new Auction(request, participants, updated, bids);
    }

    private void requireActiveParticipant(String playerId) {
        if (playerId == null || playerId.isBlank() || !participants.contains(playerId)) {
            throw new IllegalArgumentException("Игрок не участвует в аукционе");
        }
        if (isFinished() || withdrawnParticipants.contains(playerId)) {
            throw new IllegalStateException("Аукцион завершён или участник уже вышел");
        }
    }
}
