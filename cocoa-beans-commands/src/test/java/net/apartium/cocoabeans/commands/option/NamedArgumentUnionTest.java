package net.apartium.cocoabeans.commands.option;

import net.apartium.cocoabeans.commands.*;
import net.apartium.cocoabeans.commands.parsers.IntParser;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NamedArgumentUnionTest extends CommandTestBase {

    static final FlagArgument LOUD = NamedArgument.flag("l", "loud");
    static final FlagArgument FAST = NamedArgument.flag("f", "fast");
    static final OptionArgument<Integer> VOLUME = NamedArgument.<Integer>option()
            .form("v")
            .forms("volume")
            .usage("Set volume")
            .parser(new IntParser(0))
            .build();

    @Command("union")
    static class UnionCommand implements CommandNode {

        @SubCommand("run <combined>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("loud: " + context.flag(LOUD));
            sender.sendMessage("fast: " + context.flag(FAST));
            sender.sendMessage("volume: " + context.option(VOLUME).orNull());
        }
    }

    private final NamedArgumentParser flags = new NamedArgumentParser("combined", 5, List.of(LOUD));

    @BeforeEach
    @Override
    public void before() {
        super.before();
    }

    private void register(NamedArgumentParser parser) {
        testCommandManager.registerArgumentTypeHandler(parser);
        testCommandManager.addCommand(new UnionCommand());
    }

    @Test
    void unionContainsArgumentsOfAllParsers() {
        register((NamedArgumentParser) flags.union(
                new NamedArgumentParser("other", List.of(FAST)),
                new NamedArgumentParser("another", List.of(VOLUME))
        ));

        testCommandManager.handle(sender, "union", "run -l -f -v 7".split(" "));

        assertEquals(List.of("loud: true", "fast: true", "volume: 7"), sender.getMessages());
    }

    @Test
    void unionKeepsKeywordAndPriorityOfTheFirstParser() {
        NamedArgumentParser union = (NamedArgumentParser) flags.union(new NamedArgumentParser("other", 99, List.of(FAST)));

        assertEquals("combined", union.getKeyword());
        assertEquals(5, union.getPriority());
    }

    @Test
    void unionDoesNotChangeTheOriginalParsers() {
        flags.union(new NamedArgumentParser("other", List.of(FAST)));
        register(flags);

        testCommandManager.handle(sender, "union", "run -f".split(" "));

        // fast isn't known to the original parser, so the command never runs with it
        assertFalse(sender.getMessages().contains("fast: true"));
    }

    @Test
    void unionOfTheSameArgumentIsFine() {
        register((NamedArgumentParser) flags.union(new NamedArgumentParser("other", List.of(LOUD, FAST))));

        testCommandManager.handle(sender, "union", "run -l -f".split(" "));

        assertEquals(List.of("loud: true", "fast: true", "volume: null"), sender.getMessages());
    }

    @Test
    void unionWithAConflictingFormFails() {
        FlagArgument otherLoud = NamedArgument.flag("l", "louder");

        assertThrows(IllegalArgumentException.class, () -> flags.union(new NamedArgumentParser("other", List.of(otherLoud))));
    }

    @Test
    void unionWithAnotherKindOfParserFails() {
        assertThrows(IllegalArgumentException.class, () -> flags.union(new IntParser(0)));
    }

    @Test
    void includeIsAUnionOfOneArgument() {
        NamedArgumentParser included = (NamedArgumentParser) flags.include(FAST);
        NamedArgumentParser unioned = (NamedArgumentParser) flags.union(new NamedArgumentParser("other", List.of(FAST)));

        for (NamedArgumentParser parser : List.of(included, unioned)) {
            sender.getMessages().clear();
            testCommandManager = new TestCommandManager();
            testCommandManager.registerArgumentTypeHandler(net.apartium.cocoabeans.commands.CommandManager.COMMON_PARSERS);
            register(parser);

            testCommandManager.handle(sender, "union", "run -l -f".split(" "));
            assertEquals(List.of("loud: true", "fast: true", "volume: null"), sender.getMessages());
        }
    }

}
