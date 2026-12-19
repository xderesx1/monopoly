package monopoly.model.auction;

/**
 * Неизменяемая принятая ставка аукциона.
 * @param playerId идентификатор участника
 * @param amount сумма в целых денежных единицах
 */
public record AuctionBid(String playerId, int amount) {
    /**
     * Проверяет данные ставки. Сравнение с предыдущими ставками выполняет Auction.
     * @param playerId непустой идентификатор участника
     * @param amount сумма не меньше начального минимума
     * @throws IllegalArgumentException если данные недопустимы
     */
    public AuctionBid {
        if (playerId == null || playerId.isBlank() || amount < Auction.MINIMUM_OPENING_BID) {
            throw new IllegalArgumentException("Недопустимая ставка аукциона");
        }
    }
}
