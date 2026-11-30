package monopoly.model;

/**
 * Заявка на будущий аукцион после отказа от покупки.
 * @param propertyIndex индекс выставленной недвижимости
 * @param declinedByPlayerId идентификатор отказавшегося игрока
 */
public record PendingAuction(int propertyIndex, String declinedByPlayerId) {
    /**
     * Проверяет параметры заявки.
     * @param propertyIndex индекс от 0 до 39
     * @param declinedByPlayerId непустой идентификатор игрока
     * @throws IllegalArgumentException если параметры недопустимы
     */
    public PendingAuction {
        if (propertyIndex < 0 || propertyIndex >= Board.SIZE
                || declinedByPlayerId == null || declinedByPlayerId.isBlank()) {
            throw new IllegalArgumentException("Недопустимые параметры аукциона");
        }
    }
}
