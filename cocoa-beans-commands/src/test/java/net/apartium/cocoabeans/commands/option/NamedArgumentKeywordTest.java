package net.apartium.cocoabeans.commands.option;

import net.apartium.cocoabeans.commands.*;
import net.apartium.cocoabeans.commands.parsers.IncludeInParser;
import net.apartium.cocoabeans.commands.parsers.IntParser;
import net.apartium.cocoabeans.commands.parsers.StringParser;
import net.apartium.cocoabeans.commands.parsers.WithParser;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NamedArgumentKeywordTest extends CommandTestBase {

    static final OptionArgument<Object> VALUE = NamedArgument.option()
            .form("value")
            .usage("Value")
            .parser("thing")
            .build();

    @Command("managed")
    public static class Managed implements CommandNode {

        @IncludeInParser(value = "args", parser = NamedArgumentParser.class)
        static final OptionArgument<Object> FIELD = VALUE;

        @SubCommand("run <args>")
        public void run(Sender sender, CommandContext context) {
            Object value = context.option(VALUE).get().orElseThrow();
            sender.sendMessage(value.getClass().getSimpleName() + ": " + value);
        }

    }

    @Command("local")
    @WithParser(value = StringParser.class, keyword = "thing")
    public static class Local extends Managed {

    }

    @Test
    void keywordFromTheManager() {
        testCommandManager.registerArgumentTypeHandler(new IntParser(0, "thing"));
        testCommandManager.addCommand(new Managed());

        testCommandManager.handle(sender, "managed", "run --value 5".split(" "));

        assertEquals(List.of("Integer: 5"), sender.getMessages());
    }

    @Test
    void sharedOptionIsBoundPerCommand() {
        testCommandManager.registerArgumentTypeHandler(new IntParser(0, "thing"));
        testCommandManager.addCommand(new Managed());
        testCommandManager.addCommand(new Local());

        testCommandManager.handle(sender, "local", "run --value 5".split(" "));
        testCommandManager.handle(sender, "managed", "run --value 5".split(" "));

        assertEquals(List.of("String: 5", "Integer: 5"), sender.getMessages());
    }

    @Test
    void unknownKeywordFailsOnRegistration() {
        Managed command = new Managed();
        assertThrows(IllegalArgumentException.class, () -> testCommandManager.addCommand(command));
    }

    @Test
    void unknownKeywordFailsForManagerParser() {
        NamedArgumentParser parser = new NamedArgumentParser("manager-args", List.of(VALUE));
        assertThrows(IllegalArgumentException.class, () -> testCommandManager.registerArgumentTypeHandler(parser));
    }

    @Test
    void parserOrKeywordIsRequired() {
        OptionArgument.Builder<Object> builder = NamedArgument.option().form("x").usage("x");
        assertThrows(RuntimeException.class, builder::build);
    }

}
