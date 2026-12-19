package monopoly.model.auction;

import monopoly.model.board.Board;

/**
 * Основание аукциона после отказа от покупки или банкротства перед банком.
 * @param propertyIndex индекс выставленной недвижимости
 * @param declinedByPlayerId идентификатор отказавшегося или обанкротившегося игрока
 * @param reason основание торгов
 */
public record PendingAuction(int propertyIndex, String declinedByPlayerId, Reason reason) {
    /**
     * Проверяет параметры заявки.
     * @param propertyIndex индекс от 0 до 39
     * @param declinedByPlayerId непустой идентификатор игрока
     * @param reason основание торгов
     * @throws IllegalArgumentException если параметры недопустимы
     */
    public PendingAuction {
        if (propertyIndex < 0 || propertyIndex >= Board.SIZE
                || declinedByPlayerId == null || declinedByPlayerId.isBlank() || reason == null) {
            throw new IllegalArgumentException("Недопустимые параметры аукциона");
        }
    }

    /**
     * Создаёт основание торгов после отказа от покупки.
     * @param propertyIndex индекс недвижимости
     * @param declinedByPlayerId отказавшийся игрок
     * @throws IllegalArgumentException если параметры недопустимы
     */
    public PendingAuction(int propertyIndex, String declinedByPlayerId) {
        this(propertyIndex, declinedByPlayerId, Reason.DECLINED_PURCHASE);
    }

    /** Причины открытия торгов. */
    public enum Reason {
        /** Отказ от покупки. */
        DECLINED_PURCHASE,
        /** Имущество вернулось банку после банкротства. */
        BANKRUPTCY
    }
}
