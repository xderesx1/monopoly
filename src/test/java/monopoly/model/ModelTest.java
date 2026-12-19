package monopoly.model;

import monopoly.model.board.Board;
import monopoly.model.board.Cell;
import monopoly.model.board.CellType;
import monopoly.model.board.SpecialCell;
import monopoly.model.board.TaxCell;
import monopoly.model.property.ColorGroup;
import monopoly.model.property.PropertyCell;
import monopoly.model.property.Railroad;
import monopoly.model.property.Street;
import monopoly.model.property.Utility;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class ModelTest {
    private final Board board = Board.createClassic();

    @Test
    void shouldCreateFortyCellsInIndexOrder() {
        assertEquals(40, board.getCells().size());
        for (int index = 0; index < 40; index++) {
            assertEquals(index, board.getCell(index).getIndex());
            assertFalse(board.getCell(index).getName().isBlank());
        }
    }

    @Test
    void shouldHaveClassicCellOrder() {
        String expected = "GO STREET COMMUNITY_CHEST STREET TAX RAILROAD STREET CHANCE STREET STREET "
                + "JAIL STREET UTILITY STREET STREET RAILROAD STREET COMMUNITY_CHEST STREET STREET "
                + "FREE_PARKING STREET CHANCE STREET STREET RAILROAD STREET STREET UTILITY STREET "
                + "GO_TO_JAIL STREET STREET COMMUNITY_CHEST STREET RAILROAD CHANCE STREET TAX STREET";
        assertEquals(Arrays.stream(expected.split(" ")).map(CellType::valueOf).toList(),
                board.getCells().stream().map(Cell::getType).toList());
    }

    @ParameterizedTest
    @CsvSource({"STREET,22", "RAILROAD,4", "UTILITY,2", "TAX,2", "CHANCE,3",
            "COMMUNITY_CHEST,3", "GO,1", "JAIL,1", "GO_TO_JAIL,1", "FREE_PARKING,1"})
    void shouldHaveClassicCellCounts(CellType type, int count) {
        assertEquals(count, board.getCells().stream().filter(cell -> cell.getType() == type).count());
    }

    @ParameterizedTest
    @CsvSource({
            "1,60,BROWN,2,250", "3,60,BROWN,4,450",
            "6,100,LIGHT_BLUE,6,550", "8,100,LIGHT_BLUE,6,550", "9,120,LIGHT_BLUE,8,600",
            "11,140,PINK,10,750", "13,140,PINK,10,750", "14,160,PINK,12,900",
            "16,180,ORANGE,14,950", "18,180,ORANGE,14,950", "19,200,ORANGE,16,1000",
            "21,220,RED,18,1050", "23,220,RED,18,1050", "24,240,RED,20,1100",
            "26,260,YELLOW,22,1150", "27,260,YELLOW,22,1150", "29,280,YELLOW,24,1200",
            "31,300,GREEN,26,1275", "32,300,GREEN,26,1275", "34,320,GREEN,28,1400",
            "37,350,DARK_BLUE,35,1500", "39,400,DARK_BLUE,50,2000"})
    void shouldStoreStreetDeed(int index, int price, ColorGroup color, int baseRent, int hotelRent) {
        Street street = assertInstanceOf(Street.class, board.getCell(index));
        assertEquals(price, street.getPrice());
        assertEquals(price / 2, street.getMortgageValue());
        assertEquals(color, street.getColorGroup());
        assertEquals(6, street.getRentRates().size());
        assertEquals(baseRent, street.getRentRates().get(0));
        assertEquals(hotelRent, street.getRentRates().get(5));
    }

    @Test
    void shouldStoreAllImprovementRates() {
        assertEquals(List.of(2, 10, 30, 90, 160, 250),
                ((Street) board.getCell(1)).getRentRates());
        assertEquals(List.of(50, 200, 600, 1400, 1700, 2000),
                ((Street) board.getCell(39)).getRentRates());
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 15, 25, 35})
    void shouldStoreRailroadDeed(int index) {
        Railroad railroad = assertInstanceOf(Railroad.class, board.getCell(index));
        assertEquals(200, railroad.getPrice());
        assertEquals(100, railroad.getMortgageValue());
        assertEquals(List.of(25, 50, 100, 200), railroad.getRentRates());
    }

    @ParameterizedTest
    @ValueSource(ints = {12, 28})
    void shouldStoreUtilityMultipliers(int index) {
        Utility utility = assertInstanceOf(Utility.class, board.getCell(index));
        assertEquals(150, utility.getPrice());
        assertEquals(75, utility.getMortgageValue());
        assertEquals(List.of(4, 10), utility.getRentRates());
    }

    @ParameterizedTest
    @CsvSource({"4,200", "38,100"})
    void shouldStoreFixedTax(int index, int amount) {
        assertEquals(amount, assertInstanceOf(TaxCell.class, board.getCell(index)).getAmount());
    }

    @Test
    void shouldHaveCompleteColorGroups() {
        for (ColorGroup color : ColorGroup.values()) {
            long count = board.getCells().stream().filter(Street.class::isInstance)
                    .map(Street.class::cast).filter(street -> street.getColorGroup() == color).count();
            assertEquals(color.getStreetCount(), count);
        }
        assertEquals(50, ColorGroup.BROWN.getBuildingCost());
        assertEquals(100, ColorGroup.ORANGE.getBuildingCost());
        assertEquals(150, ColorGroup.YELLOW.getBuildingCost());
        assertEquals(200, ColorGroup.DARK_BLUE.getBuildingCost());
    }

    @Test
    void shouldCreatePlayerOnStartWithInitialBalance() {
        Player player = new Player("p1", "Анна");
        assertEquals("p1", player.getId());
        assertEquals("Анна", player.getName());
        assertEquals(1500, player.getBalance());
        assertEquals(0, player.getPosition());
        assertEquals(CellType.GO, board.getCell(player.getPosition()).getType());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void shouldRejectMissingPlayerId(String id) {
        assertThrows(IllegalArgumentException.class, () -> new Player(id, "Анна"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void shouldRejectMissingPlayerName(String name) {
        assertThrows(IllegalArgumentException.class, () -> new Player("p1", name));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5, 6})
    void shouldCreateInitialGame(int count) {
        List<Player> players = players(count);
        GameState game = new GameState(players);
        assertEquals(players, game.getPlayers());
        assertSame(players.get(0), game.getCurrentPlayer());
        assertEquals(40, game.getBoard().getCells().size());
        for (Player player : game.getPlayers()) {
            assertEquals(1500, player.getBalance());
            assertEquals(0, player.getPosition());
        }
        game.getBoard().getCells().stream().filter(PropertyCell.class::isInstance)
                .map(PropertyCell.class::cast).forEach(property -> assertTrue(game.getOwner(property.getIndex()).isEmpty()));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 7, 8})
    void shouldRejectInvalidPlayerCount(int count) {
        assertThrows(IllegalArgumentException.class, () -> new GameState(players(count)));
    }

    @Test
    void shouldRejectNullPlayersAndDuplicateIds() {
        assertThrows(IllegalArgumentException.class, () -> new GameState(null));
        assertThrows(IllegalArgumentException.class,
                () -> new GameState(Arrays.asList(new Player("p1", "Анна"), null)));
        assertThrows(IllegalArgumentException.class,
                () -> new GameState(List.of(new Player("p1", "Анна"), new Player("p1", "Борис"))));
        Player player = new Player("p1", "Анна");
        assertThrows(IllegalArgumentException.class, () -> new GameState(List.of(player, player)));
    }

    @Test
    void shouldAllowEqualNamesWithDifferentIds() {
        assertEquals(2, new GameState(List.of(new Player("p1", "Анна"),
                new Player("p2", "Анна"))).getPlayers().size());
    }

    @Test
    void shouldProtectPlayersAndCreateIndependentBoards() {
        List<Player> original = new ArrayList<>(players(2));
        GameState game = new GameState(original);
        original.clear();
        assertEquals(2, game.getPlayers().size());
        assertThrows(UnsupportedOperationException.class, () -> game.getPlayers().clear());
        GameState other = new GameState(players(2));
        assertNotSame(game.getBoard(), other.getBoard());
        assertNotSame(game.getBoard().getCell(1), other.getBoard().getCell(1));
    }

    @Test
    void shouldProtectBoardAndRentTables() {
        assertThrows(UnsupportedOperationException.class, () -> board.getCells().clear());
        List<Integer> rates = new ArrayList<>(List.of(2, 10, 30, 90, 160, 250));
        Street street = new Street(1, "Улица", 60, ColorGroup.BROWN, rates);
        rates.set(0, 999);
        assertEquals(2, street.getRentRates().get(0));
        assertThrows(UnsupportedOperationException.class, () -> street.getRentRates().set(0, 999));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 40, Integer.MAX_VALUE})
    void shouldRejectCellOutsideBoard(int index) {
        assertThrows(IndexOutOfBoundsException.class, () -> board.getCell(index));
        assertThrows(IllegalArgumentException.class, () -> new Railroad(index, "Дорога"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" "})
    void shouldRejectMissingCellName(String name) {
        assertThrows(IllegalArgumentException.class, () -> new Railroad(5, name));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void shouldRejectInvalidAmounts(int amount) {
        assertThrows(IllegalArgumentException.class, () -> new TaxCell(4, "Налог", amount));
        assertThrows(IllegalArgumentException.class,
                () -> new Street(1, "Улица", amount, ColorGroup.BROWN, List.of(2, 10, 30, 90, 160, 250)));
    }

    @Test
    void shouldRejectInvalidRentTablesAndColor() {
        List<List<Integer>> invalidTables = Arrays.asList(null, List.of(), List.of(2, 10),
                List.of(0, 10, 30, 90, 160, 250), List.of(-2, 10, 30, 90, 160, 250),
                Arrays.asList(null, 10, 30, 90, 160, 250));
        for (List<Integer> rates : invalidTables) {
            assertThrows(IllegalArgumentException.class,
                    () -> new Street(1, "Улица", 60, ColorGroup.BROWN, rates));
        }
        assertThrows(NullPointerException.class,
                () -> new Street(1, "Улица", 60, null, List.of(2, 10, 30, 90, 160, 250)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"STREET", "RAILROAD", "UTILITY", "TAX"})
    void shouldRejectSpecialCellWithPropertyOrTaxType(String type) {
        assertThrows(IllegalArgumentException.class,
                () -> new SpecialCell(1, "Клетка", CellType.valueOf(type)));
    }

    @Test
    void shouldRejectMissingCellType() {
        assertThrows(NullPointerException.class, () -> new SpecialCell(1, "Клетка", null));
    }

    private List<Player> players(int count) {
        return IntStream.range(0, count).mapToObj(index -> new Player("p" + index, "Игрок " + index)).toList();
    }
}
