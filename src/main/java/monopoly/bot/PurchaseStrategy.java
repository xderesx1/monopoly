package monopoly.bot;

import java.util.Optional;
import monopoly.command.GameCommand;
import monopoly.command.auction.RaiseBidCommand;
import monopoly.command.auction.WithdrawFromAuctionCommand;
import monopoly.command.property.BuyPropertyCommand;
import monopoly.command.property.DeclinePurchaseCommand;
import monopoly.engine.GameSnapshot;
import monopoly.model.Player;
import monopoly.model.auction.Auction;
import monopoly.model.auction.AuctionBid;
import monopoly.model.property.PropertyCell;

/** Стратегии, которые различаются резервом денег и пределом ставки. */
public enum PurchaseStrategy implements BotStrategy {
    /** Сохраняет 300 и торгуется до 70% цены объекта. */
    CAUTIOUS(300, 70),
    /** Сохраняет 100 и торгуется до полной цены объекта. */
    AGGRESSIVE(100, 100);

    private final int cashReserve;
    private final int bidPricePercent;

    PurchaseStrategy(int cashReserve, int bidPricePercent) {
        this.cashReserve = cashReserve;
        this.bidPricePercent = bidPricePercent;
    }

    /** {@inheritDoc} */
    @Override
    public GameCommand chooseCommand(GameSnapshot snapshot, String playerId) {
        return switch (snapshot.phase()) {
            case AWAITING_PURCHASE -> choosePurchase(snapshot, playerId);
            case AWAITING_AUCTION -> chooseBid(snapshot, playerId);
            default -> CommonBotDecisions.chooseCommand(snapshot, playerId);
        };
    }

    private GameCommand choosePurchase(GameSnapshot snapshot, String playerId) {
        Player player = snapshot.game().getCurrentPlayer();
        CommonBotDecisions.requireActor(playerId, player.getId());
        PropertyCell property = propertyAt(snapshot, player.getPosition());
        return player.getBalance() - cashReserve >= property.getPrice()
                ? new BuyPropertyCommand() : new DeclinePurchaseCommand();
    }

    private GameCommand chooseBid(GameSnapshot snapshot, String playerId) {
        Auction auction = snapshot.auction().orElseThrow();
        Optional<AuctionBid> leadingBid = auction.getHighestBid();
        // Лидер ждёт решения соперника. Он не перебивает собственную ставку.
        if (!auction.getActiveParticipants().contains(playerId)
                || leadingBid.map(AuctionBid::playerId).filter(playerId::equals).isPresent()) {
            throw new IllegalArgumentException("Для решения нужен активный участник без лидирующей ставки");
        }
        int balance = snapshot.game().getPlayer(playerId).getBalance();
        PropertyCell property = propertyAt(snapshot, auction.getRequest().propertyIndex());
        long minimum = leadingBid.map(bid -> (long) bid.amount() + 1).orElse((long) Auction.MINIMUM_OPENING_BID);
        long priceLimit = (long) property.getPrice() * bidPricePercent / 100;
        long affordableLimit = Math.min(balance - cashReserve, priceLimit);
        return minimum <= affordableLimit
                ? new RaiseBidCommand(playerId, (int) minimum) : new WithdrawFromAuctionCommand(playerId);
    }

    private PropertyCell propertyAt(GameSnapshot snapshot, int index) {
        return (PropertyCell) snapshot.game().getBoard().getCell(index);
    }
}
