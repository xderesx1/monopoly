package monopoly.ui;

import java.io.PrintStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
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
    private final Map<Class<?>, BiFunction<GameEvent, GameState, String>> descriptions = new HashMap<>();

    ConsoleRenderer(PrintStream output) {
        this.output = output;
        register(GameEvent.DiceRolled.class, (e, g) -> name(g, e.playerId()) + " бросает " + e.roll().first() + " + " + e.roll().second() + " = " + e.roll().total() + (e.roll().isDouble() ? ", дубль" : ""));
        register(GameEvent.PlayerMoved.class, (e, g) -> name(g, e.playerId()) + " переходит с [" + e.from() + "] на " + cell(g, e.to()));
        register(GameEvent.MoneyChanged.class, (e, g) -> name(g, e.playerId()) + ": " + (e.amount() >= 0 ? "+" : "") + e.amount() + " (" + moneyReason(e.reason()) + ")");
        register(GameEvent.CellResolved.class, (e, g) -> "Обработана клетка " + cell(g, e.position()) + " для " + name(g, e.playerId()));
        register(GameEvent.SentToJail.class, (e, g) -> name(g, e.playerId()) + " отправлен в тюрьму — " + switch (e.reason()) {
            case THREE_DOUBLES -> "три дубля подряд";
            case GO_TO_JAIL_CELL -> "специальная клетка";
            case CARD -> "карточка";
        });
        register(GameEvent.JailAttemptFailed.class, (e, g) -> name(g, e.playerId()) + ": дубль не выпал, попытка " + e.attempts() + " из 3");
        register(GameEvent.ReleasedFromJail.class, (e, g) -> name(g, e.playerId()) + " освобождён из тюрьмы");
        register(GameEvent.TurnStarted.class, (e, g) -> "Начался ход " + name(g, e.playerId()));
        register(GameEvent.PhaseChanged.class, (e, g) -> ConsoleText.phase(e.from()) + " → " + ConsoleText.phase(e.to()));
        register(GameEvent.PurchaseOffered.class, (e, g) -> "Предлагается покупка " + cell(g, e.propertyIndex()) + " за " + e.price());
        register(GameEvent.PropertyPurchased.class, (e, g) -> name(g, e.playerId()) + " покупает " + cell(g, e.propertyIndex()) + " за " + e.price());
        register(GameEvent.RentPaid.class, (e, g) -> name(g, e.payerId()) + " платит аренду " + e.amount() + " игроку " + name(g, e.ownerId()) + " за " + cell(g, e.propertyIndex()));
        register(GameEvent.DebtCreated.class, (e, g) -> "Задолженность: " + ConsoleText.debt(e.debt(), g));
        register(GameEvent.DebtSettled.class, (e, g) -> "Погашена задолженность: " + ConsoleText.debt(e.debt(), g));
        register(GameEvent.AuctionRequested.class, (e, g) -> "Назначен аукцион " + cell(g, e.auction().propertyIndex()));
        register(GameEvent.AuctionStarted.class, (e, g) -> "Начался аукцион " + cell(g, e.request().propertyIndex()) + ", участники: " + e.participants().stream().map(id -> name(g, id)).toList());
        register(GameEvent.AuctionBidRaised.class, (e, g) -> "Ставка " + e.bid().amount() + " от " + name(g, e.bid().playerId()));
        register(GameEvent.AuctionParticipantWithdrawn.class, (e, g) -> name(g, e.playerId()) + " вышел из аукциона");
        register(GameEvent.AuctionFinished.class, (e, g) -> "Аукцион " + cell(g, e.propertyIndex()) + " завершён: " + e.winningBid().map(b -> "победил " + name(g, b.playerId()) + ", цена " + b.amount()).orElse("без продажи"));
        register(GameEvent.CardDrawn.class, (e, g) -> name(g, e.playerId()) + " вытягивает карточку: " + ConsoleText.card(e.card(), g));
        register(GameEvent.CardApplied.class, (e, g) -> "Применена карточка для " + name(g, e.playerId()) + ": " + ConsoleText.card(e.card(), g));
        register(GameEvent.CardReturned.class, (e, g) -> "Карточка возвращена в колоду: " + ConsoleText.card(e.card(), g));
        register(GameEvent.UtilityRentRolled.class, (e, g) -> "Бросок для аренды предприятия: " + e.roll().first() + " + " + e.roll().second());
        register(GameEvent.JailCardUsed.class, (e, g) -> name(g, e.playerId()) + " использует карточку освобождения — " + ConsoleText.deck(e.source()));
        register(GameEvent.PlayerBankrupt.class, (e, g) -> "Банкротство: " + name(g, e.obligation().debtorId()) + ", получатель — " + e.obligation().creditorId().map(id -> name(g, id)).orElse("банк") + ", передано денег " + e.cashTransferred() + ", объектов " + e.properties().size());
        register(GameEvent.InheritedMortgageKept.class, (e, g) -> name(g, e.playerId()) + " сохраняет залог " + cell(g, e.propertyIndex()) + ", проценты " + e.interest());
        register(GameEvent.CardCancelled.class, (e, g) -> "Действие карточки прекращено для " + name(g, e.playerId()) + ": " + ConsoleText.card(e.card(), g));
        register(GameEvent.GameFinished.class, (e, g) -> "Победитель — " + name(g, e.winnerId()) + "!");
        register(GameEvent.BuildingChanged.class, (e, g) -> cell(g, e.streetIndex()) + ": " + ConsoleText.level(e.fromLevel()) + " → " + ConsoleText.level(e.toLevel()));
        register(GameEvent.PropertyMortgaged.class, (e, g) -> name(g, e.playerId()) + " закладывает " + cell(g, e.propertyIndex()) + ", получает " + e.amount());
        register(GameEvent.MortgageRedeemed.class, (e, g) -> name(g, e.playerId()) + " выкупает " + cell(g, e.propertyIndex()) + " за " + e.cost());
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
        return descriptions.containsKey(eventType);
    }

    String describe(GameEvent event, GameState game) {
        BiFunction<GameEvent, GameState, String> formatter = descriptions.get(event.getClass());
        if (formatter == null) {
            throw new IllegalArgumentException("Неизвестный тип события " + event.getClass().getSimpleName());
        }
        return formatter.apply(event, game);
    }

    private <T extends GameEvent> void register(Class<T> type, BiFunction<T, GameState, String> formatter) {
        descriptions.put(type, (event, game) -> formatter.apply(type.cast(event), game));
    }

    private String name(GameState game, String id) {
        return ConsoleText.player(game, id);
    }

    private String cell(GameState game, int index) {
        return ConsoleText.cell(game.getBoard().getCell(index));
    }

    private String moneyReason(GameEvent.MoneyReason reason) {
        return switch (reason) {
            case PASS_GO -> "прохождение старта";
            case TAX -> "налог";
            case JAIL_FINE -> "штраф за освобождение";
            case PURCHASE -> "покупка недвижимости";
            case RENT -> "аренда";
            case BUILDING_PURCHASE -> "строительство";
            case BUILDING_SALE -> "продажа зданий";
            case MORTGAGE -> "залог";
            case MORTGAGE_REDEMPTION -> "выкуп залога";
            case AUCTION_PURCHASE -> "покупка на аукционе";
            case CARD -> "карточка";
            case MORTGAGE_INTEREST -> "проценты по залогу";
            case BANKRUPTCY -> "банкротство";
        };
    }
}
