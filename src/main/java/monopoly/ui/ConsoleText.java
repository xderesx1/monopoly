package monopoly.ui;

import monopoly.model.GameState;
import monopoly.model.Player;
import monopoly.model.board.Cell;
import monopoly.model.board.TaxCell;
import monopoly.model.card.Card;
import monopoly.model.card.DeckType;
import monopoly.model.finance.Debt;
import monopoly.model.property.ColorGroup;
import monopoly.state.TurnPhase;

/** Русские подписи для данных модели. */
final class ConsoleText {
    private ConsoleText() { }

    static String player(GameState game, String id) {
        Player player = game.getPlayer(id);
        return player.getName() + " (" + id + ")";
    }

    static String cell(Cell cell) {
        return "[" + cell.getIndex() + "] " + cellName(cell);
    }

    static String cellName(Cell cell) {
        return switch (cell.getType()) {
            case STREET, RAILROAD, UTILITY -> cell.getName();
            case GO -> "Старт";
            case TAX -> "Налог " + ((TaxCell) cell).getAmount();
            case CHANCE -> "Шанс";
            case COMMUNITY_CHEST -> "Общественная казна";
            case JAIL -> "Тюрьма / посещение";
            case GO_TO_JAIL -> "Отправление в тюрьму";
            case FREE_PARKING -> "Бесплатная парковка";
        };
    }

    static String color(ColorGroup color) {
        return switch (color) {
            case BROWN -> "коричневая";
            case LIGHT_BLUE -> "голубая";
            case PINK -> "розовая";
            case ORANGE -> "оранжевая";
            case RED -> "красная";
            case YELLOW -> "жёлтая";
            case GREEN -> "зелёная";
            case DARK_BLUE -> "тёмно-синяя";
        };
    }

    static String deck(DeckType type) {
        return type == DeckType.CHANCE ? "Шанс" : "Общественная казна";
    }

    static String phase(TurnPhase phase) {
        return switch (phase) {
            case AWAITING_ROLL -> "Ожидание броска";
            case RESOLVING_CELL -> "Обработка клетки";
            case TURN_END -> "Завершение хода";
            case AWAITING_PURCHASE -> "Решение о покупке";
            case AWAITING_AUCTION -> "Аукцион";
            case DEBT -> "Погашение задолженности";
            case MORTGAGE_INHERITANCE -> "Полученное заложенное имущество";
            case GAME_OVER -> "Партия завершена";
        };
    }

    static String debt(Debt debt, GameState game) {
        return player(game, debt.debtorId()) + " должен " + debt.amount() + ", кредитор — "
                + debt.creditorId().map(id -> player(game, id)).orElse("банк");
    }

    static String level(int level) {
        if (level == 5) {
            return "отель";
        }
        return level == 0 ? "без зданий" : "домов " + level;
    }

    static String card(Card card, GameState game) {
        return deck(card.getDeckType()) + " — " + switch (card.getEffect()) {
            case RECEIVE -> "получить " + card.getValue() + " из банка";
            case PAY_BANK -> "уплатить банку " + card.getValue();
            case ADVANCE -> "перейти на " + cell(game.getBoard().getCell(card.getValue())) + ", выплата за старт по пути";
            case RETREAT -> "вернуться на " + card.getValue() + " клетки назад";
            case JAIL -> "отправиться в тюрьму без выплаты за старт";
            case KEEP_JAIL_CARD -> "сохранить карточку освобождения из тюрьмы";
            case PAY_EACH -> "выплатить каждому другому игроку " + card.getValue();
            case COLLECT_EACH -> "получить от каждого другого игрока " + card.getValue();
            case REPAIRS -> "уплатить за свои здания, " + card.getValue() + " за дом и " + card.getHotelFee() + " за отель";
            case NEAREST_RAILROAD -> "перейти на ближайшую дорогу с удвоенной арендой";
            case NEAREST_UTILITY -> "перейти на ближайшее предприятие, аренда по отдельному броску × 10";
        };
    }
}
