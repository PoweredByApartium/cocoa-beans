package net.apartium.cocoabeans.commands.parsers.source;

import net.apartium.cocoabeans.commands.Command;
import net.apartium.cocoabeans.commands.CommandNode;
import net.apartium.cocoabeans.commands.parsers.SourceParser;

import java.util.Map;

@Command("test")
public class CommandWithInvalidFormOfSourceParser implements CommandNode {

    @SourceParser(
            keyword = "test",
            clazz = Integer.class
    )
    public Map<Integer, Integer> to() {
        throw new UnsupportedOperationException();
    }

}
