package net.apartium.cocoabeans.commands.parsers.source;

import net.apartium.cocoabeans.commands.CommandTestBase;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SourceParserTest extends CommandTestBase {

    @Test
    void invalidFirstElementOfMap() {
        assertThrows(
                IllegalArgumentException.class,
                """
                Invalid return type for net.apartium.cocoabeans.commands.parsers.source.CommandWithInvalidFormOfSourceParser#to
                 Expected:  Map<String, Integer>
                 Actual:    java.util.Map<java.lang.Integer, java.lang.Integer>
                """,
                () -> testCommandManager.addCommand(new CommandWithInvalidFormOfSourceParser())
        );
    }

    private static <T extends Throwable> void assertThrows(Class<T> expectedClass, String executedMessage, Runnable runnable) {
        try {
            runnable.run();
        } catch (Throwable t) {
            if (!expectedClass.isInstance(t))
                Assertions.fail("Expected " + expectedClass.getSimpleName() + " but got " + t.getClass().getSimpleName());

            assertEquals(executedMessage, t.getMessage());
            return;
        }

        Assertions.fail("Expected " + expectedClass.getSimpleName() + " but got none");
    }

}