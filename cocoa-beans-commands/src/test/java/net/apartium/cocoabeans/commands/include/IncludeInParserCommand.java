package net.apartium.cocoabeans.commands.include;

import net.apartium.cocoabeans.commands.*;
import net.apartium.cocoabeans.commands.option.FlagArgument;
import net.apartium.cocoabeans.commands.option.NamedArgument;
import net.apartium.cocoabeans.commands.option.OptionArgument;
import net.apartium.cocoabeans.commands.parsers.FloatParser;
import net.apartium.cocoabeans.commands.parsers.IncludeInParser;
import net.apartium.cocoabeans.commands.parsers.IntParser;
import net.apartium.cocoabeans.commands.parsers.StringParser;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;

/* package-private */ interface IncludeInParserCommand {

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

        static final FlagArgument LOUD = NamedArgument.flag("l", "loud");

        // private instance field
        @IncludeInParser("sound-args")
        private final FlagArgument loud = LOUD;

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
            sender.sendMessage("loud: " + context.flag(LOUD));
        }
    }

    /**
     * Extends a parser the manager already has
     */
    @Command("inherit")
    class Inherit implements CommandNode {

        static final FlagArgument BASE = NamedArgument.flag("b", "base");

        static final FlagArgument EXTRA = NamedArgument.flag("e", "extra");

        @IncludeInParser(value = "manager-args", parser = NamedArgumentParser.class)
        static final FlagArgument EXTRA_FIELD = EXTRA;

        @SubCommand("run <manager-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("extra: " + context.flag(EXTRA));
            sender.sendMessage("base: " + context.flag(BASE));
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

    @Command("variant")
    class TwoVariant implements CommandNode {

        @IncludeInParser(value = "first", parser = NamedArgumentParser.class)
        static final FlagArgument ALPHA = NamedArgument.flag("alpha");

        @IncludeInParser(value = "second", parser = NamedArgumentParser.class)
        static final FlagArgument BETA = NamedArgument.flag("beta");

        @SubCommand("<first> run <second>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("alpha: " + context.flag(ALPHA));
            sender.sendMessage("beta: " + context.flag(BETA));
        }

    }

    @Command("optionVariant")
    class OptionVariant implements CommandNode {

        @IncludeInParser(value = "first", parser = NamedArgumentParser.class)
        static final OptionArgument<String> FIRST_SHARED = NamedArgument.<String>option()
                .form("shared")
                .parser(new StringParser(0))
                .usage("Shared option")
                .build();

        @IncludeInParser(value = "second", parser = NamedArgumentParser.class)
        static final OptionArgument<String> SECOND_SHARED = NamedArgument.<String>option()
                .form("shared")
                .parser(new StringParser(0))
                .usage("Shared option")
                .build();

        @IncludeInParser(value = "first", parser = NamedArgumentParser.class)
        static final FlagArgument ALPHA = NamedArgument.flag("alpha");

        @SubCommand("<first> run <second>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("alpha: " + context.flag(ALPHA));
            sender.sendMessage("first: " + context.option(FIRST_SHARED).get().orElse("none"));
            sender.sendMessage("second: " + context.option(SECOND_SHARED).get().orElse("none"));
        }
    }

    @Command("parent")
    class Parent implements CommandNode {

        static final FlagArgument BASE = NamedArgument.flag("b", "base");

        static final FlagArgument OTHER = NamedArgument.flag("o", "other");

        @IncludeInParser(value = "family-args", parser = NamedArgumentParser.class)
        static final FlagArgument BASE_FIELD = BASE;

        @IncludeInParser("family-args")
        static final FlagArgument OTHER_FIELD = OTHER;

        @SubCommand("run <family-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("base: " + context.flag(BASE));
            sender.sendMessage("other: " + context.flag(OTHER));
        }
    }

    /**
     * Starts a fresh group instead of the super class one, and reuses one of its forms
     */
    @Command("freshchild")
    class FreshChild extends Parent {

        static final FlagArgument BACKUP = NamedArgument.flag("b", "backup");

        static final FlagArgument EXTRA = NamedArgument.flag("e", "extra");

        @IncludeInParser(value = "family-args", inherit = false)
        static final FlagArgument BACKUP_FIELD = BACKUP;

        @IncludeInParser(value = "family-args", inherit = false)
        static final FlagArgument EXTRA_FIELD = EXTRA;

        @Override
        @SubCommand("run <family-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("backup: " + context.flag(BACKUP));
            sender.sendMessage("extra: " + context.flag(EXTRA));
        }
    }

}
