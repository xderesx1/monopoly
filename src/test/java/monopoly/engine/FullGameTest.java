package monopoly.engine;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import monopoly.command.GameCommand;
import monopoly.command.auction.RaiseBidCommand;
import monopoly.command.auction.WithdrawFromAuctionCommand;
import monopoly.command.finance.DeclareBankruptcyCommand;
import monopoly.command.finance.KeepInheritedMortgageCommand;
import monopoly.command.finance.MortgageCommand;
import monopoly.command.finance.RedeemMortgageCommand;
import monopoly.command.property.BuildCommand;
import monopoly.command.property.BuyPropertyCommand;
import monopoly.command.property.DeclinePurchaseCommand;
import monopoly.command.property.SellAllBuildingsCommand;
import monopoly.command.turn.EndTurnCommand;
import monopoly.command.turn.RollDiceCommand;
import monopoly.command.turn.UseJailCardCommand;
import monopoly.event.GameEvent;
import monopoly.model.Bank;
import monopoly.model.DiceRoll;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.auction.Auction;
import monopoly.model.auction.AuctionBid;
import monopoly.model.board.Cell;
import monopoly.model.card.Card;
import monopoly.model.card.DeckType;
import monopoly.model.finance.MortgageInheritance;
import monopoly.model.property.ColorGroup;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Street;
import monopoly.state.TurnPhase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import static org.junit.jupiter.api.Assertions.*;

@ResourceLock(Resources.SYSTEM_OUT)
@ResourceLock(Resources.SYSTEM_ERR)
class FullGameTest {
    @Test
    @Timeout(20)
    void shouldFinishCompletePartyWithFixedSeedAndReproduceEveryEvent() throws Exception {
        RunResult firstRun = playSilently(7026);
        RunResult secondRun = playSilently(7026);
        assertEquals(firstRun.finalState(), secondRun.finalState(), "Итоговые данные партий должны совпадать");
        assertEquals(firstRun.actions(), secondRun.actions());
        List<GameEvent> first = firstRun.events();
        assertEquals(first, secondRun.events(), "Должны совпадать все события в исходном порядке");
        assertTrue(first.stream().anyMatch(GameEvent.PlayerBankrupt.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.CardDrawn.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.PropertyPurchased.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.RentPaid.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.BuildingChanged.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.PropertyMortgaged.class::isInstance));
        assertTrue(first.stream().anyMatch(GameEvent.AuctionStarted.class::isInstance));
        assertEquals(1, first.stream().filter(GameEvent.GameFinished.class::isInstance).count());
        Files.writeString(Path.of("target/full-game-summary.txt"),
                "seed=7026\nactions=" + firstRun.actions() + "\nevents=" + first.size()
                        + "\nfinalState=" + firstRun.finalState() + "\n", StandardCharsets.UTF_8);
    }

    private RunResult playSilently(long seed) {
        PrintStream previousOut = System.out;
        PrintStream previousErr = System.err;
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        RunResult result;
        try (PrintStream capturedOut = new PrintStream(stdout, true, StandardCharsets.UTF_8);
             PrintStream capturedErr = new PrintStream(stderr, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOut);
            System.setErr(capturedErr);
            result = play(seed);
        } finally {
            System.setOut(previousOut);
            System.setErr(previousErr);
        }
        assertEquals("", stdout.toString(StandardCharsets.UTF_8), "Механика не должна писать в stdout");
        assertEquals("", stderr.toString(StandardCharsets.UTF_8), "Механика не должна писать в stderr");
        return result;
    }

    private RunResult play(long seed) {
        GameEngine engine = new GameEngine(List.of(new Player("p1", "Анна"), new Player("p2", "Борис"),
                new Player("p3", "Виктор")), seed);
        List<GameEvent> transcript = new ArrayList<>();
        int actions = 0;
        // Предел только прерывает зависший тест. Победителя определяет исключительно движок.
        for (; actions < 50000 && engine.getSnapshot().phase() != TurnPhase.GAME_OVER; actions++) {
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
        return new RunResult(finalState(engine.getSnapshot()), List.copyOf(transcript), actions);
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
        int houses = 0;
        int hotels = 0;
        for (Cell cell : game.getBoard().getCells()) {
            if (cell instanceof Street) {
                houses += game.getHouseCount(cell.getIndex());
                hotels += game.hasHotel(cell.getIndex()) ? 1 : 0;
                if (game.getBuildingLevel(cell.getIndex()) > 0) {
                    assertTrue(game.getOwner(cell.getIndex()).isPresent());
                    assertFalse(game.isMortgaged(cell.getIndex()));
                }
            }
        }
        assertEquals(Bank.TOTAL_HOUSES, houses + game.getBank().getAvailableHouses());
        assertEquals(Bank.TOTAL_HOTELS, hotels + game.getBank().getAvailableHotels());
        assertTrue(game.getBank().getAvailableHouses() >= 0);
        assertTrue(game.getBank().getAvailableHotels() >= 0);
        List<Card> cards = new ArrayList<>();
        snapshot.decks().values().forEach(deck -> cards.addAll(deck.getCards()));
        cards.addAll(snapshot.pendingCards());
        snapshot.jailCardHolders().keySet().forEach(type -> cards.add(type.getJailFreeCard()));
        assertEquals(Card.values().length, cards.size(), "Карточки не должны теряться или дублироваться");
        assertEquals(Set.of(Card.values()), new HashSet<>(cards));
        for (Player player : game.getPlayers()) {
            assertTrue(player.getPosition() >= 0 && player.getPosition() < game.getBoard().getCells().size());
            if (player.isInJail()) {
                assertEquals(10, player.getPosition());
            }
            if (game.isBankrupt(player.getId())) {
                assertEquals(0, player.getBalance());
                assertTrue(game.getProperties(player.getId()).isEmpty());
            }
        }
        snapshot.auction().ifPresent(auction -> auction.getParticipants().forEach(id -> assertFalse(game.isBankrupt(id))));
    }

    // Сравниваем значения, а не идентичность объектов Player и GameState двух движков.
    private FinalState finalState(GameSnapshot snapshot) {
        GameState game = snapshot.game();
        List<PlayerData> players = game.getPlayers().stream().map(player -> new PlayerData(player.getId(),
                player.getName(), player.getBalance(), player.getPosition(), player.isInJail(), player.getJailAttempts())).toList();
        Map<Integer, String> owners = new HashMap<>();
        Map<Integer, Integer> buildings = new HashMap<>();
        Set<Integer> mortgages = new HashSet<>();
        for (Cell cell : game.getBoard().getCells()) {
            int index = cell.getIndex();
            game.getOwner(index).ifPresent(owner -> owners.put(index, owner.getId()));
            if (cell instanceof PropertyCell && game.isMortgaged(index)) {
                mortgages.add(index);
            }
            if (cell instanceof Street) {
                buildings.put(index, game.getBuildingLevel(index));
            }
        }
        Map<DeckType, List<Card>> decks = new EnumMap<>(DeckType.class);
        snapshot.decks().forEach((type, deck) -> decks.put(type, deck.getCards()));
        return new FinalState(players, game.getCurrentPlayer().getId(), Map.copyOf(owners), Map.copyOf(buildings),
                Set.copyOf(mortgages), game.getBankruptPlayerIds(), Map.copyOf(decks), snapshot.jailCardHolders(),
                snapshot.phase(), snapshot.consecutiveDoubles(), snapshot.lastRoll());
    }

    private record RunResult(FinalState finalState, List<GameEvent> events, int actions) { }

    private record PlayerData(String id, String name, int balance, int position, boolean inJail, int jailAttempts) { }

    private record FinalState(List<PlayerData> players, String currentPlayerId, Map<Integer, String> owners,
                              Map<Integer, Integer> buildings, Set<Integer> mortgages, Set<String> bankruptPlayers,
                              Map<DeckType, List<Card>> decks, Map<DeckType, String> jailCardHolders,
                              TurnPhase phase, int consecutiveDoubles, Optional<DiceRoll> lastRoll) { }
}
