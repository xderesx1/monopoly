package monopoly.simulation;

import monopoly.engine.GameSnapshot;
import monopoly.model.auction.Auction;
import monopoly.model.auction.AuctionBid;

/** Определяет очередь решений в партиях с участием ботов. */
public final class DecisionOrder {
    private DecisionOrder() {
    }

    /**
     * Возвращает ID участника, который принимает решение в текущей фазе.
     * @param snapshot снимок активной партии
     * @return ID текущего участника, должника, наследника или очередного участника торгов
     * @throws IllegalStateException если фаза не требует решения
     */
    public static String actor(GameSnapshot snapshot) {
        return switch (snapshot.phase()) {
            case AWAITING_AUCTION -> nextBidder(snapshot.auction().orElseThrow());
            case DEBT -> snapshot.debt().orElseThrow().debtorId();
            case MORTGAGE_INHERITANCE -> snapshot.mortgageInheritance().orElseThrow().ownerId();
            case AWAITING_ROLL, AWAITING_PURCHASE, TURN_END -> snapshot.game().getCurrentPlayer().getId();
            case RESOLVING_CELL, GAME_OVER -> throw new IllegalStateException("Нет решения в фазе " + snapshot.phase());
        };
    }

    private static String nextBidder(Auction auction) {
        String leader = auction.getHighestBid().map(AuctionBid::playerId).orElse(null);
        return auction.getActiveParticipants().stream()
                .filter(id -> !id.equals(leader))
                .findFirst().orElseThrow(() -> new IllegalStateException("Нет участника для решения на аукционе"));
    }
}
