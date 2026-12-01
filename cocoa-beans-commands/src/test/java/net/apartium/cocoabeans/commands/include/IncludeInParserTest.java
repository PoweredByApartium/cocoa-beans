package net.apartium.cocoabeans.commands.include;

import net.apartium.cocoabeans.commands.CommandTestBase;
import net.apartium.cocoabeans.commands.option.NamedArgument;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IncludeInParserTest extends CommandTestBase {

    @Test
    void allFieldKindsAreIncluded() {
        testCommandManager.addCommand(new IncludeInParserCommandTest.Basic());

        testCommandManager.handle(sender, "include", "sound -v 10 -l -p 1.5".split(" "));

        assertEquals(List.of("volume: 10", "pitch: 1.5", "loud: true"), sender.getMessages());
    }

    @Test
    void groupDeclarationCanBeOnAnyField() {
        testCommandManager.addCommand(new IncludeInParserCommandTest.Basic());

        // VOLUME and loud don't declare the parser, PITCH (declared last) does
        testCommandManager.handle(sender, "include", "sound --volume 3".split(" "));

        assertEquals(List.of("volume: 3", "pitch: null", "loud: false"), sender.getMessages());
    }

    @Test
    void subClassExtendsSuperClassGroup() {
        testCommandManager.addCommand(new IncludeInParserCommandTest.Extended());

        // loud comes from the super class, quiet from the sub class
        testCommandManager.handle(sender, "included", "quiet -q -l".split(" "));

        assertEquals(List.of("quiet: true", "loud: true"), sender.getMessages());
    }

    @Test
    void inheritExtendsParserFromTheManager() {
        testCommandManager.registerArgumentTypeHandler(new NamedArgumentParser(
                "manager-args",
                List.of(NamedArgument.flag("b", "base"))
        ));
        testCommandManager.addCommand(new IncludeInParserCommandTest.Inherit());

        testCommandManager.handle(sender, "inherit", "run -b -e".split(" "));

        assertEquals(List.of("extra: true", "base: true"), sender.getMessages());
    }

    @Test
    void noInheritStartsFresh() {
        testCommandManager.registerArgumentTypeHandler(new NamedArgumentParser(
                "manager-args",
                List.of(NamedArgument.flag("b", "base"))
        ));
        testCommandManager.addCommand(new IncludeInParserCommandTest.Fresh());

        testCommandManager.handle(sender, "fresh", "run -e".split(" "));

        assertEquals(List.of("extra: true"), sender.getMessages());
    }

}
