package net.apartium.cocoabeans.commands.include;

import net.apartium.cocoabeans.commands.CommandTestBase;
import net.apartium.cocoabeans.commands.option.NamedArgument;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class IncludeInParserTest extends CommandTestBase {

    @Test
    void allFieldKindsAreIncluded() {
        testCommandManager.addCommand(new IncludeInParserCommand.Basic());

        testCommandManager.handle(sender, "include", "sound -v 10 -l -p 1.5".split(" "));

        assertEquals(List.of("volume: 10", "pitch: 1.5", "loud: true"), sender.getMessages());
    }

    @Test
    void groupDeclarationCanBeOnAnyField() {
        testCommandManager.addCommand(new IncludeInParserCommand.Basic());

        // VOLUME and loud don't declare the parser, PITCH (declared last) does
        testCommandManager.handle(sender, "include", "sound --volume 3".split(" "));

        assertEquals(List.of("volume: 3", "pitch: null", "loud: false"), sender.getMessages());
    }

    @Test
    void subClassExtendsSuperClassGroup() {
        testCommandManager.addCommand(new IncludeInParserCommand.Extended());

        // loud comes from the super class, quiet from the sub class
        testCommandManager.handle(sender, "included", "quiet -q -l".split(" "));

        assertEquals(List.of("quiet: true", "loud: true"), sender.getMessages());
    }

    @Test
    void inheritExtendsParserFromTheManager() {
        testCommandManager.registerArgumentTypeHandler(new NamedArgumentParser(
                "manager-args",
                List.of(IncludeInParserCommand.Inherit.BASE)
        ));
        testCommandManager.addCommand(new IncludeInParserCommand.Inherit());

        testCommandManager.handle(sender, "inherit", "run -b -e".split(" "));

        assertEquals(List.of("extra: true", "base: true"), sender.getMessages());
    }

    @Test
    void noInheritStartsFresh() {
        testCommandManager.registerArgumentTypeHandler(new NamedArgumentParser(
                "manager-args",
                List.of(NamedArgument.flag("b", "base"))
        ));
        testCommandManager.addCommand(new IncludeInParserCommand.Fresh());

        testCommandManager.handle(sender, "fresh", "run -e".split(" "));

        assertEquals(List.of("extra: true"), sender.getMessages());
    }

    @Test
    void noInheritStartsFreshFromSuperClass() {
        testCommandManager.addCommand(new IncludeInParserCommand.FreshChild());

        testCommandManager.handle(sender, "freshchild", "run -b -e".split(" "));

        assertEquals(List.of("backup: true", "extra: true"), sender.getMessages());

        sender.getMessages().clear();

        testCommandManager.handle(sender, "freshchild", "run -o".split(" "));

        assertFalse(sender.getMessages().contains("backup: false"), () -> "Got " + sender.getMessages());
    }

    @Test
    void superClassGroupIsNotAffectedBySubClass() {
        testCommandManager.addCommand(new IncludeInParserCommand.FreshChild());
        testCommandManager.addCommand(new IncludeInParserCommand.Parent());

        testCommandManager.handle(sender, "parent", "run -b -o".split(" "));

        assertEquals(List.of("base: true", "other: true"), sender.getMessages());
    }

    @Test
    void alphaBetaTest() {
        testCommandManager.addCommand(new IncludeInParserCommand.TwoVariant());

        testCommandManager.handle(sender, "variant", "--alpha run --beta".split(" "));
        assertEquals(List.of("alpha: true", "beta: true"), sender.getMessages());

        sender.getMessages().clear();

        testCommandManager.handle(sender, "variant", "run --beta".split(" "));
        assertEquals(List.of("alpha: false", "beta: true"), sender.getMessages());

        sender.getMessages().clear();

        testCommandManager.handle(sender, "variant", "--alpha run".split(" "));
        assertEquals(List.of("alpha: true", "beta: false"), sender.getMessages());

        sender.getMessages().clear();

        testCommandManager.handle(sender, "variant", "run".split(" "));
        assertEquals(List.of("alpha: false", "beta: false"), sender.getMessages());
    }

    @Test
    void optionMergeAndIdentityTest() {
        testCommandManager.addCommand(new IncludeInParserCommand.OptionVariant());

        testCommandManager.handle(sender, "optionVariant", "--alpha --shared one run --shared two".split(" "));
        assertEquals(List.of("alpha: true", "first: one", "second: two"), sender.getMessages());

        sender.getMessages().clear();

        testCommandManager.handle(sender, "optionVariant", "--shared one run".split(" "));
        assertEquals(List.of("alpha: false", "first: one", "second: none"), sender.getMessages());

        sender.getMessages().clear();

        testCommandManager.handle(sender, "optionVariant", "run --shared two".split(" "));
        assertEquals(List.of("alpha: false", "first: none", "second: two"), sender.getMessages());

        sender.getMessages().clear();

        testCommandManager.handle(sender, "optionVariant", "run".split(" "));
        assertEquals(List.of("alpha: false", "first: none", "second: none"), sender.getMessages());
    }


}
