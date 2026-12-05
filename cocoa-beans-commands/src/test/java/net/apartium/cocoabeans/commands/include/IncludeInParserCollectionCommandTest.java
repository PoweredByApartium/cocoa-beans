package net.apartium.cocoabeans.commands.include;

import net.apartium.cocoabeans.commands.*;
import net.apartium.cocoabeans.commands.option.FlagArgument;
import net.apartium.cocoabeans.commands.option.NamedArgument;
import net.apartium.cocoabeans.commands.parsers.IncludeInParser;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;

import java.util.*;

/* package-private */ interface IncludeInParserCollectionCommandTest {

    @Command("coll")
    class ListField implements CommandNode {

        static final FlagArgument A = NamedArgument.flag("a", "alpha");
        static final FlagArgument B = NamedArgument.flag("b", "beta");

        @IncludeInParser(value = "list-args", parser = NamedArgumentParser.class)
        static final List<NamedArgument> ARGS = List.of(A, B);

        @SubCommand("run <list-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("a: " + context.flag(A));
            sender.sendMessage("b: " + context.flag(B));
        }
    }

    @Command("collset")
    class SetField implements CommandNode {

        static final FlagArgument A = NamedArgument.flag("a", "alpha");
        static final FlagArgument B = NamedArgument.flag("b", "beta");

        @IncludeInParser(value = "set-args", parser = NamedArgumentParser.class)
        private final Set<FlagArgument> args = new LinkedHashSet<>(List.of(A, B));

        @SubCommand("run <set-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("a: " + context.flag(A));
            sender.sendMessage("b: " + context.flag(B));
        }
    }

    @Command("collmethod")
    class MethodSource implements CommandNode {

        static final FlagArgument SINGLE = NamedArgument.flag("s", "single");
        static final FlagArgument X = NamedArgument.flag("x", "ex");
        static final FlagArgument Y = NamedArgument.flag("y", "why");

        @IncludeInParser(value = "method-args", parser = NamedArgumentParser.class)
        static FlagArgument single() {
            return SINGLE;
        }

        @IncludeInParser("method-args")
        private Collection<NamedArgument> many() {
            return List.of(X, Y);
        }

        @SubCommand("run <method-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("s: " + context.flag(SINGLE));
            sender.sendMessage("x: " + context.flag(X));
            sender.sendMessage("y: " + context.flag(Y));
        }
    }

    @Command("collmixed")
    class Mixed implements CommandNode {

        static final FlagArgument A = NamedArgument.flag("a", "alpha");
        static final FlagArgument B = NamedArgument.flag("b", "beta");
        static final FlagArgument C = NamedArgument.flag("c", "gamma");

        @IncludeInParser(value = "mixed-args", parser = NamedArgumentParser.class)
        static final FlagArgument SINGLE = C;

        @IncludeInParser("mixed-args")
        static final List<FlagArgument> MORE = List.of(A, B);

        @SubCommand("run <mixed-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage(context.flag(A) + " " + context.flag(B) + " " + context.flag(C));
        }
    }

    @Command("collempty")
    class EmptyCollection implements CommandNode {

        static final FlagArgument A = NamedArgument.flag("a", "alpha");

        @IncludeInParser(value = "empty-args", parser = NamedArgumentParser.class)
        static final List<NamedArgument> NOTHING = List.of();

        @IncludeInParser("empty-args")
        static final FlagArgument ONE = A;

        @SubCommand("run <empty-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("a: " + context.flag(A));
        }
    }

    @Command("collnull")
    class NullCollection implements CommandNode {

        @IncludeInParser(value = "null-args", parser = NamedArgumentParser.class)
        static final List<NamedArgument> NULL = null;
    }

    @Command("collnullmethod")
    class NullMethod implements CommandNode {

        @IncludeInParser(value = "nullm-args", parser = NamedArgumentParser.class)
        public static List<NamedArgument> nothing() {
            return null;
        }
    }

    @Command("collwrongtype")
    class WrongElementType implements CommandNode {

        @IncludeInParser(value = "wrong-args", parser = NamedArgumentParser.class)
        static final List<String> STRINGS = List.of("nope");
    }

    @Command("collwrongmethod")
    class WrongMethodType implements CommandNode {

        @IncludeInParser(value = "wrongm-args", parser = NamedArgumentParser.class)
        public static String nope() {
            return "nope";
        }
    }

    @Command("collparams")
    class MethodWithParameters implements CommandNode {

        @IncludeInParser(value = "params-args", parser = NamedArgumentParser.class)
        public static NamedArgument withParam(String s) {
            return NamedArgument.flag("p");
        }
    }

    @Command("collobject")
    class ObjectTyped implements CommandNode {

        static final FlagArgument A = NamedArgument.flag("a", "alpha");

        @IncludeInParser(value = "object-args", parser = NamedArgumentParser.class)
        static final Object WIDE = A;

        static final FlagArgument B = NamedArgument.flag("b", "beta");

        @IncludeInParser("object-args")
        static final Collection<?> WIDE_COLLECTION = List.of(B);

        @SubCommand("run <object-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage(context.flag(A) + " " + context.flag(B));
        }
    }

    @Command("collnullelement")
    class NullElement implements CommandNode {

        @IncludeInParser(value = "nullel-args", parser = NamedArgumentParser.class)
        static final List<NamedArgument> ARGS = Arrays.asList(NamedArgument.flag("a"), null);
    }

    @Command("collmixedtypes")
    class MixedElementTypes implements CommandNode {

        @IncludeInParser(value = "mixedtypes-args", parser = NamedArgumentParser.class)
        static final List<Object> ARGS = List.of(NamedArgument.flag("a"), "nope");
    }

    @Command("collbase")
    class Base implements CommandNode {

        static final FlagArgument A = NamedArgument.flag("a", "alpha");

        static final FlagArgument BETA = NamedArgument.flag("b", "beta");
        static final FlagArgument GAMMA = NamedArgument.flag("g", "gamma");

        @IncludeInParser(value = "shared-args", parser = NamedArgumentParser.class)
        static final List<NamedArgument> BASE_ARGS = List.of(A);

        @SubCommand("run <shared-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage(context.flag(A) + " " + context.flag(BETA) + " " + context.flag(GAMMA));
        }
    }

    /**
     * Adds a collection field and a method to the group that the super class already has
     */
    @Command("collchild")
    class Child extends Base {

        @IncludeInParser("shared-args")
        static final Set<NamedArgument> CHILD_ARGS = Set.of(BETA);

        @IncludeInParser("shared-args")
        List<NamedArgument> fromMethod() {
            return List.of(GAMMA);
        }
    }

    @Command("collduplicate")
    class DuplicateForms implements CommandNode {

        @IncludeInParser(value = "dup-args", parser = NamedArgumentParser.class)
        static final List<NamedArgument> ARGS = List.of(NamedArgument.flag("a", "alpha"), NamedArgument.flag("a", "again"));
    }

    @Command("collinherit")
    class InheritCollection implements CommandNode {

        static final FlagArgument BASE = NamedArgument.flag("b", "base");
        static final FlagArgument E = NamedArgument.flag("e", "extra");
        static final FlagArgument F = NamedArgument.flag("f", "fast");

        @IncludeInParser(value = "manager-coll-args", parser = NamedArgumentParser.class)
        static final List<NamedArgument> EXTRA = List.of(E, F);

        @SubCommand("run <manager-coll-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage(context.flag(BASE) + " " + context.flag(E) + " " + context.flag(F));
        }
    }

    @Command("collonlyempty")
    class OnlyEmpty implements CommandNode {

        @IncludeInParser(value = "onlyempty-args", parser = NamedArgumentParser.class)
        static final List<NamedArgument> NOTHING = List.of();

        @SubCommand("run <onlyempty-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("ran");
        }
    }

    @Command("collwildcard")
    class WildcardCollection implements CommandNode {

        static final FlagArgument W = NamedArgument.flag("w");

        @IncludeInParser(value = "wild-args", parser = NamedArgumentParser.class)
        static final List<? extends NamedArgument> WILD = List.of(W);

        @SubCommand("run <wild-args>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("w: " + context.flag(W));
        }
    }

}
