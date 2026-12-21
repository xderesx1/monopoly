package monopoly;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import monopoly.engine.GameEngine;
import monopoly.model.Player;
import monopoly.model.board.TaxCell;
import monopoly.model.finance.Debt;
import monopoly.model.property.PropertyCell;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

import static org.junit.jupiter.api.Assertions.*;

/** Проверки ограничений задания. Анализируется только производственный исходный код. */
class ArchitectureTest {
    private static final Path SOURCES = Path.of("src/main/java");

    @Test
    void shouldKeepConsoleAndUiDependenciesOutsideMechanics() throws Exception {
        Pattern uiDependencies = Pattern.compile(
                "System\\s*\\.\\s*(in|out|err)\\b|\\bScanner\\b|(?:java\\.(?:io|awt)|javax\\.swing)\\.");
        for (Path path : sources()) {
            String code = Files.readString(path);
            if (!Pattern.compile("(?m)^package monopoly\\.ui;").matcher(code).find()) {
                assertFalse(uiDependencies.matcher(code).find(), path.toString());
                if (!path.getFileName().toString().equals("Main.java")) {
                    assertFalse(code.contains("monopoly.ui"), path.toString());
                }
            }
        }
    }

    @Test
    void shouldUseOnlyOneExplicitRandomCreationAndAlwaysSupplyItToShuffle() throws Exception {
        Pattern creation = Pattern.compile("new\\s+(?:java\\.util\\.)?Random\\s*\\(");
        int generators = 0;
        for (Path path : sources()) {
            String code = Files.readString(path);
            long count = creation.matcher(code).results().count();
            generators += (int) count;
            if (count > 0) {
                assertEquals("TurnContext.java", path.getFileName().toString());
                assertTrue(code.contains("new Random(seed)"));
            }
            assertFalse(code.contains("Math.random("), path.toString());
            assertFalse(code.contains("ThreadLocalRandom"), path.toString());
            assertFalse(code.contains("SecureRandom"), path.toString());
            if (code.contains("Collections.shuffle")) {
                assertTrue(code.contains("Collections.shuffle(updated, random)"), path.toString());
            }
        }
        assertEquals(1, generators);
    }

    @Test
    void shouldStoreMoneyInIntegersAndHaveNoFloatingPointInMechanics() throws Exception {
        assertEquals(int.class, Player.class.getMethod("getBalance").getReturnType());
        assertEquals(int.class, PropertyCell.class.getMethod("getPrice").getReturnType());
        assertEquals(int.class, PropertyCell.class.getMethod("getMortgageValue").getReturnType());
        assertEquals(int.class, PropertyCell.class.getMethod("getRedemptionCost").getReturnType());
        assertEquals(int.class, TaxCell.class.getMethod("getAmount").getReturnType());
        assertEquals(int.class, Debt.class.getMethod("amount").getReturnType());
        Pattern fractional = Pattern.compile("\\b(float|double|BigDecimal)\\b");
        for (Path path : sources()) {
            if (path.toString().contains("/model/") || path.toString().contains("/engine/") || path.toString().contains("/state/")) {
                assertFalse(fractional.matcher(Files.readString(path)).find(), path.toString());
            }
        }
    }

    @Test
    void shouldUseOnlyJdkAndJunit5InTestScope() throws Exception {
        Pattern imports = Pattern.compile("(?m)^import\\s+(?:static\\s+)?([^;]+);");
        for (Path path : sources()) {
            imports.matcher(Files.readString(path)).results().forEach(result -> {
                String imported = result.group(1);
                assertTrue(imported.startsWith("java.") || imported.startsWith("monopoly.")
                        || imported.startsWith("javax.swing."), imported);
            });
        }
        var document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(Path.of("pom.xml").toFile());
        var dependencies = document.getElementsByTagName("dependency");
        assertEquals(1, dependencies.getLength());
        Element dependency = (Element) dependencies.item(0);
        assertEquals("org.junit.jupiter", dependency.getElementsByTagName("groupId").item(0).getTextContent());
        assertEquals("junit-jupiter", dependency.getElementsByTagName("artifactId").item(0).getTextContent());
        assertEquals("test", dependency.getElementsByTagName("scope").item(0).getTextContent());
        assertTrue(dependency.getElementsByTagName("version").item(0).getTextContent().startsWith("5."));
        assertEquals("17", document.getElementsByTagName("maven.compiler.release").item(0).getTextContent());
    }

    @Test
    void shouldNotExposeLiveContextThroughEngine() {
        for (var field : GameEngine.class.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(field.getModifiers()));
            assertTrue(Modifier.isFinal(field.getModifiers()));
        }
        for (var method : GameEngine.class.getMethods()) {
            assertFalse(method.getReturnType().getSimpleName().equals("TurnContext"));
            assertFalse(method.getReturnType().getSimpleName().equals("Random"));
        }
    }

    private List<Path> sources() throws Exception {
        try (var paths = Files.walk(SOURCES)) {
            List<Path> sources = paths.filter(path -> path.toString().endsWith(".java")).sorted().toList();
            assertFalse(sources.isEmpty());
            return sources;
        }
    }
}
