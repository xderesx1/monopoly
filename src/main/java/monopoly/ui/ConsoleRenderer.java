package monopoly.ui;

import java.io.PrintStream;
import java.util.List;
import monopoly.engine.GameSnapshot;
import monopoly.event.GameEvent;
import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.card.DeckType;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Street;

/** Отображает снимки и факты игры, не выполняя игровых действий. */
final class ConsoleRenderer {
    private final PrintStream output;
    private final EventText eventText = new EventText();

    ConsoleRenderer(PrintStream output) {
        this.output = output;
    }

    void status(GameSnapshot snapshot) {
        GameState game = snapshot.game();
        Player current = game.getCurrentPlayer();
        output.println("\n=== " + ConsoleText.phase(snapshot.phase()) + " ===");
        output.println("Текущий игрок — " + name(game, current.getId()) + ", баланс " + current.getBalance()
                + ", позиция " + cell(game, current.getPosition()));
        if (current.isInJail()) {
            output.println("В тюрьме, использовано попыток " + current.getJailAttempts() + " из 3. Штраф — 50.");
        }
        snapshot.debt().ifPresent(debt -> output.println("Должник: " + ConsoleText.debt(debt, game)
                + ". Доступно " + game.getPlayer(debt.debtorId()).getBalance()
                + ". Продайте здания или заложите имущество. При достаточной сумме долг погасится автоматически."));
        snapshot.mortgageInheritance().ifPresent(inheritance -> output.println("Решение принимает получатель имущества "
                + name(game, inheritance.ownerId()) + ", баланс " + game.getPlayer(inheritance.ownerId()).getBalance()
                + ". Выберите выкуп или сохранение очередного залога с уплатой процентов."));
        snapshot.auction().ifPresent(auction -> {
            output.println("Торги за " + cell(game, auction.getRequest().propertyIndex()));
            output.println("Участники в торгах: " + auction.getActiveParticipants().stream().map(id -> name(game, id)).toList());
            output.println("Максимальная ставка: " + auction.getHighestBid().map(b -> b.amount() + " от " + name(game, b.playerId())).orElse("нет, начальная ставка от 10"));
        });
        output.println("Банк: домов " + game.getBank().getAvailableHouses() + ", отелей " + game.getBank().getAvailableHotels());
        game.getWinner().ifPresent(winner -> output.println("Победитель — " + name(game, winner.getId()) + "!"));
    }

    void properties(GameSnapshot snapshot) {
        GameState game = snapshot.game();
        output.println("\n=== Игроки и имущество ===");
        for (Player player : game.getPlayers()) {
            String id = player.getId();
            output.println(name(game, id) + ", баланс " + player.getBalance() + ", позиция " + cell(game, player.getPosition())
                    + (game.isBankrupt(id) ? ", БАНКРОТ" : player.isInJail() ? ", в тюрьме" : ""));
            List<PropertyCell> properties = game.getProperties(id);
            if (properties.isEmpty()) {
                output.println("  Недвижимости нет.");
            }
            for (PropertyCell property : properties) {
                String details = property instanceof Street street ? ", " + ConsoleText.color(street.getColorGroup())
                        + ", " + ConsoleText.level(game.getBuildingLevel(property.getIndex())) : "";
                output.println("  " + ConsoleText.cell(property) + details + (game.isMortgaged(property.getIndex()) ? ", В ЗАЛОГЕ" : "")
                        + ", цена " + property.getPrice() + ", залог " + property.getMortgageValue() + ", выкуп " + property.getRedemptionCost());
            }
            for (DeckType source : DeckType.values()) {
                if (id.equals(snapshot.jailCardHolders().get(source))) {
                    output.println("  Карточка освобождения — " + ConsoleText.deck(source));
                }
            }
        }
    }

    void events(List<GameEvent> events, GameState game, boolean journal) {
        if (journal) {
            output.println("\n=== Журнал событий ===");
            if (events.isEmpty()) {
                output.println("Событий пока нет.");
            }
        }
        for (int i = 0; i < events.size(); i++) {
            GameEvent event = events.get(i);
            if (journal || !(event instanceof GameEvent.PhaseChanged || event instanceof GameEvent.CellResolved
                    || event instanceof GameEvent.CardReturned || event instanceof GameEvent.CardApplied || event instanceof GameEvent.AuctionRequested)) {
                output.println((journal ? (i + 1) + ". " : "") + describe(event, game));
            }
        }
    }

    boolean supports(Class<?> eventType) {
        return eventText.supports(eventType);
    }

    String describe(GameEvent event, GameState game) {
        return eventText.describe(event, game);
    }

    private String name(GameState game, String id) {
        return ConsoleText.player(game, id);
    }

    private String cell(GameState game, int index) {
        return ConsoleText.cell(game.getBoard().getCell(index));
    }
}
