package net.apartium.cocoabeans.commands.option;

import net.apartium.cocoabeans.commands.*;
import net.apartium.cocoabeans.commands.parsers.ArgumentParser;
import net.apartium.cocoabeans.commands.parsers.IntParser;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NamedArgumentLookupTest extends CommandTestBase {

    static final ArgumentParser<Integer> PARSER = new IntParser(0);

    static final OptionArgument<Integer> VOLUME = volume();

    /** Equal to {@link #VOLUME}, but never registered */
    static final OptionArgument<Integer> VOLUME_COPY = volume();

    static final OptionArgument<Integer> SPEED = NamedArgument.<Integer>option()
            .form("s")
            .forms("speed")
            .usage("Set speed")
            .parser(PARSER)
            .defaultValue(() -> 3)
            .build();

    private static OptionArgument<Integer> volume() {
        return NamedArgument.<Integer>option()
                .form("v")
                .forms("volume")
                .usage("Set volume")
                .parser(PARSER)
                .build();
    }

    @Command("lookup")
    static class LookupCommand implements CommandNode {

        @SubCommand("run <lookup-args>")
        public void run(Sender sender, CommandContext context) {
            send(sender, "volume", context.option(VOLUME));
            send(sender, "copy", context.option(VOLUME_COPY));
            send(sender, "speed", context.option(SPEED));
        }

        private void send(Sender sender, String name, OptionArgumentValue<Integer> value) {
            sender.sendMessage(name + ": " + value.isSet() + " " + value.orNull() + " " + value.orDefault());
        }
    }

    @Override
    @BeforeEach
    public void before() {
        super.before();
        testCommandManager.registerArgumentTypeHandler(new NamedArgumentParser("lookup-args", List.of(VOLUME, SPEED)));
        testCommandManager.addCommand(new LookupCommand());
    }

    @Test
    void omittedOptionsKeepTheirDefault() {
        testCommandManager.handle(sender, "lookup", "run".split(" "));

        assertEquals(
                List.of("volume: false null null", "copy: false null null", "speed: false null 3"),
                sender.getMessages()
        );
    }

    @Test
    void suppliedValueOverridesTheDefault() {
        testCommandManager.handle(sender, "lookup", "run --speed 9".split(" "));

        assertEquals(
                List.of("volume: false null null", "copy: false null null", "speed: true 9 9"),
                sender.getMessages()
        );
    }

    @Test
    void equalArgumentsCannotShareAParser() {
        NamedArgumentParser parser = new NamedArgumentParser("k", List.of(VOLUME));

        assertThrows(IllegalArgumentException.class, () -> new NamedArgumentParser("k", List.of(VOLUME, VOLUME_COPY)));
        assertThrows(IllegalArgumentException.class, () -> parser.include(VOLUME_COPY));
        assertThrows(IllegalArgumentException.class, () -> parser.union(new NamedArgumentParser("other", List.of(VOLUME_COPY))));
    }

    @Test
    void theSameInstanceCanBeMergedAgain() {
        NamedArgumentParser parser = new NamedArgumentParser("k", List.of(VOLUME));

        assertDoesNotThrow(() -> parser.include(VOLUME));
        assertDoesNotThrow(() -> parser.union(new NamedArgumentParser("other", List.of(VOLUME))));
    }

    @Test
    void optionsAreMatchedByInstance() {
        // the premise: both are equal, so only identity can tell them apart
        assertEquals(VOLUME, VOLUME_COPY);
        assertNotSame(VOLUME, VOLUME_COPY);

        testCommandManager.handle(sender, "lookup", "run -v 7".split(" "));

        assertEquals(
                List.of("volume: true 7 7", "copy: false null null", "speed: false null 3"),
                sender.getMessages()
        );
    }

}
