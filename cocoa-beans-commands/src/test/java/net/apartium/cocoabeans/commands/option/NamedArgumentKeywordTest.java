package net.apartium.cocoabeans.commands.option;

import net.apartium.cocoabeans.commands.*;
import net.apartium.cocoabeans.commands.parsers.ArgumentParser;
import net.apartium.cocoabeans.commands.parsers.IncludeInParser;
import net.apartium.cocoabeans.commands.parsers.IntParser;
import net.apartium.cocoabeans.commands.parsers.StringParser;
import net.apartium.cocoabeans.commands.parsers.WithParser;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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

    @Command("bulk")
    public static class Bulk implements CommandNode {

        @SubCommand("run <manager-args>")
        public void run(Sender sender, CommandContext context) {
            Object value = context.option(VALUE).get().orElseThrow();
            sender.sendMessage(value.getClass().getSimpleName() + ": " + value);
        }

    }

    @Test
    void bulkRegistrationWithDependentParserFirst() {
        Set<ArgumentParser<?>> parsers = new LinkedHashSet<>();
        parsers.add(new NamedArgumentParser("manager-args", List.of(VALUE)));
        parsers.add(new IntParser(0, "thing"));

        assertBulkRegistrationWorks(parsers);
    }

    @Test
    void bulkRegistrationWithDependencyFirst() {
        Set<ArgumentParser<?>> parsers = new LinkedHashSet<>();
        parsers.add(new IntParser(0, "thing"));
        parsers.add(new NamedArgumentParser("manager-args", List.of(VALUE)));

        assertBulkRegistrationWorks(parsers);
    }

    private void assertBulkRegistrationWorks(Set<ArgumentParser<?>> parsers) {
        assertDoesNotThrow(() -> testCommandManager.registerArgumentTypeHandler(parsers));
        testCommandManager.addCommand(new Bulk());

        testCommandManager.handle(sender, "bulk", "run --value 5".split(" "));

        assertEquals(List.of("Integer: 5"), sender.getMessages());
    }

    @Test
    void bulkRegistrationFailsForUnknownKeyword() {
        Set<ArgumentParser<?>> parsers = new LinkedHashSet<>();
        parsers.add(new NamedArgumentParser("manager-args", List.of(VALUE)));
        parsers.add(new IntParser(0, "other"));

        assertThrows(IllegalArgumentException.class, () -> testCommandManager.registerArgumentTypeHandler(parsers));
    }

    static final OptionArgument<NamedArgumentResult> NESTED_IN_A = NamedArgument.<NamedArgumentResult>option()
            .form("nested")
            .usage("Nested")
            .parser("b")
            .build();

    static final OptionArgument<NamedArgumentResult> NESTED_IN_B = NamedArgument.<NamedArgumentResult>option()
            .form("nested")
            .usage("Nested")
            .parser("a")
            .build();

    private static void sendNested(Sender sender, CommandContext context, OptionArgument<NamedArgumentResult> nested) {
        Object value = context.option(nested).get().orElseThrow().options().get(VALUE).get().orElseThrow();
        sender.sendMessage(value.getClass().getSimpleName() + ": " + value);
    }

    /**
     * Parser "a" depends on parser "b" of the same layer, which depends on a parser of the manager
     */
    @Command("chain-a")
    public static class ChainFromA implements CommandNode {

        @IncludeInParser(value = "a", parser = NamedArgumentParser.class)
        static final OptionArgument<NamedArgumentResult> OUTER = NESTED_IN_A;

        @IncludeInParser(value = "b", parser = NamedArgumentParser.class)
        static final OptionArgument<Object> INNER = VALUE;

        @SubCommand("run <a>")
        public void run(Sender sender, CommandContext context) {
            sendNested(sender, context, NESTED_IN_A);
        }

    }

    /**
     * Same as {@link ChainFromA} with the keywords swapped, so one of them is resolved in the wrong order
     */
    @Command("chain-b")
    public static class ChainFromB implements CommandNode {

        @IncludeInParser(value = "b", parser = NamedArgumentParser.class)
        static final OptionArgument<NamedArgumentResult> OUTER = NESTED_IN_B;

        @IncludeInParser(value = "a", parser = NamedArgumentParser.class)
        static final OptionArgument<Object> INNER = VALUE;

        @SubCommand("run <b>")
        public void run(Sender sender, CommandContext context) {
            sendNested(sender, context, NESTED_IN_B);
        }

    }

    @Command("chain-manager")
    public static class ChainFromManager implements CommandNode {

        @SubCommand("run <a>")
        public void run(Sender sender, CommandContext context) {
            sendNested(sender, context, NESTED_IN_A);
        }

    }

    @Command("circular")
    public static class Circular implements CommandNode {

        @IncludeInParser(value = "a", parser = NamedArgumentParser.class)
        static final OptionArgument<NamedArgumentResult> OUTER = NESTED_IN_A;

        @IncludeInParser(value = "b", parser = NamedArgumentParser.class)
        static final OptionArgument<NamedArgumentResult> INNER = NESTED_IN_B;

        @SubCommand("run <a>")
        public void run(Sender sender, CommandContext context) {
            sender.sendMessage("unreachable");
        }

    }

    @Test
    void dependencyOfTheSameLayerIsResolvedBeforeItIsBound() {
        testCommandManager.registerArgumentTypeHandler(new IntParser(0, "thing"));
        testCommandManager.addCommand(new ChainFromA());
        testCommandManager.addCommand(new ChainFromB());

        testCommandManager.handle(sender, "chain-a", "run --nested --value 5".split(" "));
        testCommandManager.handle(sender, "chain-b", "run --nested --value 5".split(" "));

        assertEquals(List.of("Integer: 5", "Integer: 5"), sender.getMessages());
    }

    @Test
    void bulkRegistrationResolvesDependenciesOfTheSameSet() {
        for (boolean dependentFirst : new boolean[]{true, false}) {
            before();

            NamedArgumentParser dependent = new NamedArgumentParser("a", List.of(NESTED_IN_A));
            NamedArgumentParser dependency = new NamedArgumentParser("b", List.of(VALUE));

            Set<ArgumentParser<?>> parsers = new LinkedHashSet<>();
            parsers.add(dependentFirst ? dependent : dependency);
            parsers.add(dependentFirst ? dependency : dependent);
            parsers.add(new IntParser(0, "thing"));

            testCommandManager.registerArgumentTypeHandler(parsers);
            testCommandManager.addCommand(new ChainFromManager());

            testCommandManager.handle(sender, "chain-manager", "run --nested --value 5".split(" "));

            assertEquals(List.of("Integer: 5"), sender.getMessages());
        }
    }

    @Test
    void parsersThatDependOnEachOtherFailOnRegistration() {
        testCommandManager.registerArgumentTypeHandler(new IntParser(0, "thing"));

        Circular command = new Circular();
        assertThrows(IllegalArgumentException.class, () -> testCommandManager.addCommand(command));
    }

    @Test
    void failedBulkRegistrationRegistersNothing() {
        Set<ArgumentParser<?>> parsers = new LinkedHashSet<>();
        parsers.add(new IntParser(0, "thing"));
        parsers.add(new NamedArgumentParser("a", List.of(NESTED_IN_A)));

        assertThrows(IllegalArgumentException.class, () -> testCommandManager.registerArgumentTypeHandler(parsers));

        // "thing" was part of the failed set, so the parser that needs it still can't be registered
        NamedArgumentParser parser = new NamedArgumentParser("manager-args", List.of(VALUE));
        assertThrows(IllegalArgumentException.class, () -> testCommandManager.registerArgumentTypeHandler(parser));
    }

    @Test
    void parserOrKeywordIsRequired() {
        OptionArgument.Builder<Object> builder = NamedArgument.option().form("x").usage("x");
        assertThrows(RuntimeException.class, builder::build);
    }

}
