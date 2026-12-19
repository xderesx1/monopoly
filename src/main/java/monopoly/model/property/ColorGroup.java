package monopoly.model.property;

/** Цветовые группы улиц и параметры строительства. */
public enum ColorGroup {
    /** Группа BROWN, улиц 2. */
    BROWN(2, 50),
    /** Группа LIGHT_BLUE, улиц 3. */
    LIGHT_BLUE(3, 50),
    /** Группа PINK, улиц 3. */
    PINK(3, 100),
    /** Группа ORANGE, улиц 3. */
    ORANGE(3, 100),
    /** Группа RED, улиц 3. */
    RED(3, 150),
    /** Группа YELLOW, улиц 3. */
    YELLOW(3, 150),
    /** Группа GREEN, улиц 3. */
    GREEN(3, 200),
    /** Группа DARK_BLUE, улиц 2. */
    DARK_BLUE(2, 200);

    private final int streetCount;
    private final int buildingCost;

    ColorGroup(int streetCount, int buildingCost) {
        this.streetCount = streetCount;
        this.buildingCost = buildingCost;
    }

    /**
     * Возвращает число улиц в полном комплекте.
     * @return число улиц в полном комплекте
     */
    public int getStreetCount() {
        return streetCount;
    }

    /**
     * Возвращает стоимость одного дома или отеля в группе.
     * @return стоимость одного дома или отеля в группе
     */
    public int getBuildingCost() {
        return buildingCost;
    }
}
