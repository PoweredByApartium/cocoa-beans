package net.apartium.cocoabeans.commands.include;

import net.apartium.cocoabeans.commands.*;
import net.apartium.cocoabeans.commands.option.FlagArgument;
import net.apartium.cocoabeans.commands.option.NamedArgument;
import net.apartium.cocoabeans.commands.option.OptionArgument;
import net.apartium.cocoabeans.commands.parsers.FloatParser;
import net.apartium.cocoabeans.commands.parsers.IncludeInParser;
import net.apartium.cocoabeans.commands.parsers.IntParser;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;

/* package-private */ interface IncludeInParserCommandTest {

    /**
     * The declaration of the group is on the LAST field, on purpose
     */
    @Command("include")
    class Basic implements CommandNode {

        // package-private static
        @IncludeInParser("sound-args")
        static final OptionArgument<Integer> VOLUME = NamedArgument.<Integer>option()
                .form("v")
                .forms("volume")
                .usage("Set volume")
                .parser(new IntParser(0))
                .build();

        // private instance field
        @IncludeInParser("sound-args")
        private final FlagArgument loud = NamedArgument.flag("l", "loud");

        @IncludeInParser(value = "sound-args", parser = NamedArgumentParser.class)
        static final OptionArgument<Float> PITCH = NamedArgument.<Float>option()
                .form("p")
                .forms("pitch")
                .usage("Set pitch")
                .parser(new FloatParser(0))
                .build();

        @SubCommand("sound <sound-args>")
        public void sound(Sender sender, CommandContext context) {
            sender.sendMessage("volume: " + context.option(VOLUME).orNull());
            sender.sendMessage("pitch: " + context.option(PITCH).orNull());
            sender.sendMessage("loud: " + context.flag(loud));
        }
    }

    /**
     * Adds a field to the group that the super class already has
     */
    @Command("included")
    class Extended extends Basic {

        static final FlagArgument QUIET = NamedArgument.flag("q", "quiet");

        @IncludeInParser("sound-args")
        static final FlagArgument QUIET_FIELD = QUIET;

        @SubCommand("quiet <sound-args>")
        public void quiet(Sender sender, CommandContext context) {
            sender.sendMessage("quiet: " + context.flag(QUIET));
            sender.sendMessage("loud: " + context.flag("loud"));
        }
    }

    /**
     * Extends a parser the manager already has
     */
    @Command("inherit")
    class Inherit implements CommandNode {

        static final FlagArgument EXTRA = NamedArgument.flag("e", "extra");

        @IncludeInParser(value = "manager-args", parser = NamedArgumentParser.class)
        static final FlagArgument EXTRA_FIELD = EXTRA;

        @SubCommand("run <manager-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("extra: " + context.flag(EXTRA));
            sender.sendMessage("base: " + context.flag("base"));
        }
    }

    /**
     * Same as inherit, but starts a fresh parser instead
     */
    @Command("fresh")
    class Fresh implements CommandNode {

        static final FlagArgument EXTRA = NamedArgument.flag("e", "extra");

        @IncludeInParser(value = "manager-args", parser = NamedArgumentParser.class, inherit = false)
        static final FlagArgument EXTRA_FIELD = EXTRA;

        @SubCommand("run <manager-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("extra: " + context.flag(EXTRA));
        }
    }

}
