package monopoly.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import monopoly.command.BuildCommand;
import monopoly.command.BuyPropertyCommand;
import monopoly.command.DeclareBankruptcyCommand;
import monopoly.command.DeclinePurchaseCommand;
import monopoly.command.EndTurnCommand;
import monopoly.command.GameCommand;
import monopoly.command.KeepInheritedMortgageCommand;
import monopoly.command.MortgageCommand;
import monopoly.command.RaiseBidCommand;
import monopoly.command.RedeemMortgageCommand;
import monopoly.command.RollDiceCommand;
import monopoly.command.SellAllBuildingsCommand;
import monopoly.command.UseJailCardCommand;
import monopoly.command.WithdrawFromAuctionCommand;
import monopoly.event.GameEvent;
import monopoly.model.Auction;
import monopoly.model.AuctionBid;
import monopoly.model.Cell;
import monopoly.model.ColorGroup;
import monopoly.model.DeckType;
import monopoly.model.GameState;
import monopoly.model.MortgageInheritance;
import monopoly.model.Player;
import monopoly.model.PropertyCell;
import monopoly.model.Street;
import monopoly.state.TurnPhase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FullGameTest {
    @Test
    void shouldFinishCompletePartyWithFixedSeedAndReproduceEveryEvent() {
        List<GameEvent> first = play(7026);
        List<GameEvent> second = play(7026);
        assertEquals(first, second);
        assertTrue(first.stream().anyMatch(GameEvent.PlayerBankrupt.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.CardDrawn.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.PropertyPurchased.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.RentPaid.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.BuildingChanged.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.PropertyMortgaged.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.AuctionStarted.class::isInstance));
        assertEquals(1, first.stream().filter(GameEvent.GameFinished.class::isInstance).count());
    }

    private List<GameEvent> play(long seed) {
        GameEngine engine = new GameEngine(List.of(new Player("p1", "Анна"), new Player("p2", "Борис"),
                new Player("p3", "Виктор")), seed);
        List<GameEvent> transcript = new ArrayList<>();
        for (int action = 0; action < 50000 && engine.getSnapshot().phase() != TurnPhase.GAME_OVER; action++) {
            GameCommand command = choose(engine.getSnapshot());
            transcript.addAll(engine.execute(command).events());
            assertConsistent(engine.getSnapshot());
        }
        assertEquals(TurnPhase.GAME_OVER, engine.getSnapshot().phase(), "Фиксированная партия должна завершиться");
        assertEquals(1, engine.getSnapshot().game().getActivePlayers().size());
        assertTrue(engine.getSnapshot().game().getWinner().isPresent());
        assertTrue(engine.getSnapshot().pendingCards().isEmpty());
        assertTrue(engine.getSnapshot().pendingCardPayments().isEmpty());
        assertTrue(engine.getSnapshot().debt().isEmpty());
        assertTrue(engine.getSnapshot().auction().isEmpty());
        assertTrue(engine.getSnapshot().mortgageInheritance().isEmpty());
        assertTrue(engine.getSnapshot().queuedBankAuctions().isEmpty());
        return transcript;
    }

    // Это последовательность решений для интеграционного теста, каждый выбор зависит только от снимка.
    private GameCommand choose(GameSnapshot snapshot) {
        GameState game = snapshot.game();
        if (snapshot.phase() == TurnPhase.DEBT) {
            return raiseMoneyOrBankrupt(game, snapshot.debt().orElseThrow().debtorId());
        }
        if (snapshot.phase() == TurnPhase.MORTGAGE_INHERITANCE) {
            MortgageInheritance inheritance = snapshot.mortgageInheritance().orElseThrow();
            int index = inheritance.propertyIndices().get(0);
            PropertyCell property = (PropertyCell) game.getBoard().getCell(index);
            return game.getPlayer(inheritance.ownerId()).getBalance() >= property.getRedemptionCost() + 200
                    ? new RedeemMortgageCommand(index) : new KeepInheritedMortgageCommand(index);
        }
        if (snapshot.phase() == TurnPhase.AWAITING_AUCTION) {
            return chooseAuction(snapshot);
        }
        if (snapshot.phase() == TurnPhase.AWAITING_PURCHASE) {
            PropertyCell property = (PropertyCell) game.getBoard().getCell(game.getCurrentPlayer().getPosition());
            return game.getCurrentPlayer().getBalance() >= property.getPrice() + 100
                    ? new BuyPropertyCommand() : new DeclinePurchaseCommand();
        }
        GameCommand management = manage(game);
        if (management != null) {
            return management;
        }
        if (snapshot.phase() == TurnPhase.AWAITING_ROLL) {
            if (game.getCurrentPlayer().isInJail()) {
                for (DeckType type : DeckType.values()) {
                    if (game.getCurrentPlayer().getId().equals(snapshot.jailCardHolders().get(type))) {
                        return new UseJailCardCommand(type);
                    }
                }
            }
            return new RollDiceCommand();
        }
        return new EndTurnCommand();
    }

    private GameCommand chooseAuction(GameSnapshot snapshot) {
        Auction auction = snapshot.auction().orElseThrow();
        String leader = auction.getHighestBid().map(AuctionBid::playerId).orElse("");
        String bidder = auction.getActiveParticipants().stream().filter(id -> !id.equals(leader)).findFirst().orElseThrow();
        int amount = auction.getHighestBid().map(bid -> bid.amount() + 10).orElse(10);
        int price = ((PropertyCell) snapshot.game().getBoard().getCell(auction.getRequest().propertyIndex())).getPrice();
        return amount <= price && snapshot.game().getPlayer(bidder).getBalance() >= amount + 100
                ? new RaiseBidCommand(bidder, amount) : new WithdrawFromAuctionCommand(bidder);
    }

    private GameCommand manage(GameState game) {
        String id = game.getCurrentPlayer().getId();
        for (PropertyCell property : game.getProperties(id)) {
            if (game.isMortgaged(property.getIndex()) && game.getCurrentPlayer().getBalance() >= property.getRedemptionCost() + 300) {
                return new RedeemMortgageCommand(property.getIndex());
            }
        }
        for (ColorGroup color : ColorGroup.values()) {
            if (!game.hasMonopoly(id, color) || game.getStreets(color).stream().anyMatch(street -> game.isMortgaged(street.getIndex()))
                    || game.getCurrentPlayer().getBalance() < color.getBuildingCost() + 200) {
                continue;
            }
            Street street = game.getStreets(color).stream().min(Comparator.comparingInt(cell -> game.getBuildingLevel(cell.getIndex())))
                    .orElseThrow();
            int level = game.getBuildingLevel(street.getIndex());
            if (level < 4 && game.getBank().getAvailableHouses() > 0
                    || level == 4 && game.getBank().getAvailableHotels() > 0) {
                return new BuildCommand(street.getIndex());
            }
        }
        return null;
    }

    private GameCommand raiseMoneyOrBankrupt(GameState game, String id) {
        for (ColorGroup color : ColorGroup.values()) {
            if (game.hasMonopoly(id, color) && game.getStreets(color).stream().anyMatch(street -> game.getBuildingLevel(street.getIndex()) > 0)) {
                return new SellAllBuildingsCommand(color);
            }
        }
        return game.getProperties(id).stream().filter(property -> !game.isMortgaged(property.getIndex()))
                .max(Comparator.comparingInt(PropertyCell::getMortgageValue))
                .<GameCommand>map(property -> new MortgageCommand(property.getIndex())).orElseGet(DeclareBankruptcyCommand::new);
    }

    private void assertConsistent(GameSnapshot snapshot) {
        GameState game = snapshot.game();
        assertTrue(game.getPlayers().stream().allMatch(player -> player.getBalance() >= 0));
        assertFalse(game.isBankrupt(game.getCurrentPlayer().getId()));
        for (Cell cell : game.getBoard().getCells()) {
            game.getOwner(cell.getIndex()).ifPresent(owner -> assertFalse(game.isBankrupt(owner.getId())));
        }
        snapshot.debt().ifPresent(debt -> {
            assertFalse(game.isBankrupt(debt.debtorId()));
            debt.creditorId().ifPresent(id -> assertFalse(game.isBankrupt(id)));
        });
        snapshot.jailCardHolders().values().forEach(id -> assertFalse(game.isBankrupt(id)));
        assertTrue(game.getBank().getAvailableHouses() >= 0);
        assertTrue(game.getBank().getAvailableHotels() >= 0);
        snapshot.auction().ifPresent(auction -> auction.getParticipants().forEach(id -> assertFalse(game.isBankrupt(id))));
    }
}
