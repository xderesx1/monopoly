package monopoly.ui;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConsoleUiTest {
    @Test
    void shouldPrintWelcomeMessage() {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            new ConsoleUi().run(output);
        }

        assertEquals("Монополия — учебный проект" + System.lineSeparator(),
                buffer.toString(StandardCharsets.UTF_8));
    }
}
