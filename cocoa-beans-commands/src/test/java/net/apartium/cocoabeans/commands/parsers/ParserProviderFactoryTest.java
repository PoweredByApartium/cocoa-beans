package net.apartium.cocoabeans.commands.parsers;

import net.apartium.cocoabeans.commands.Command;
import net.apartium.cocoabeans.commands.CommandNode;
import net.apartium.cocoabeans.commands.ExampleParser;
import net.apartium.cocoabeans.commands.SubCommand;
import net.apartium.cocoabeans.commands.TestCommandManager;
import net.apartium.cocoabeans.commands.TestSender;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ParserProviderFactoryTest {

    @Test
    void typeVariableBoundedByCollectionOfParsers() {
        BoundedProviderCommand<List<ArgumentParser<?>>> command = new BoundedProviderCommand<>(
                List.of(new ExampleParser("person", 0))
        );

        TestCommandManager manager = new TestCommandManager();
        assertDoesNotThrow(() -> manager.addCommand(command));

        assertTrue(manager.handle(new TestSender(), "bounded-provider", new String[]{"kfir", "21"}));
        assertEquals(new ExampleParser.PersonInfo("kfir", 21), command.received);
    }

    @Test
    void typeVariableWithoutCollectionOfParsersBound() {
        UnboundedProviderCommand<List<String>> command = new UnboundedProviderCommand<>(List.of("nope"));

        TestCommandManager manager = new TestCommandManager();
        assertThrows(IllegalArgumentException.class, () -> manager.addCommand(command));
    }

    @Command("bounded-provider")
    public static class BoundedProviderCommand<P extends Collection<ArgumentParser<?>>> implements CommandNode {

        private final P parsers;
        private ExampleParser.PersonInfo received;

        public BoundedProviderCommand(P parsers) {
            this.parsers = parsers;
        }

        @ParserProvider
        public P parsers() {
            return parsers;
        }

        @SubCommand("<person>")
        public void person(ExampleParser.PersonInfo info) {
            this.received = info;
        }

    }

    @Command("unbounded-provider")
    public static class UnboundedProviderCommand<P extends Collection<?>> implements CommandNode {

        private final P values;

        public UnboundedProviderCommand(P values) {
            this.values = values;
        }

        @ParserProvider
        public P values() {
            return values;
        }

        @SubCommand
        public void run() {
            // nothing to do
        }

    }

}
