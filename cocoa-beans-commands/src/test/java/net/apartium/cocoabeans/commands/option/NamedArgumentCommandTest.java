package net.apartium.cocoabeans.commands.option;

import net.apartium.cocoabeans.commands.*;
import net.apartium.cocoabeans.commands.exception.BadCommandResponse;
import net.apartium.cocoabeans.commands.exception.ExceptionHandle;
import net.apartium.cocoabeans.commands.multilayered.PermissionFactory;
import net.apartium.cocoabeans.commands.parsers.FloatParser;
import net.apartium.cocoabeans.commands.parsers.IntParser;
import net.apartium.cocoabeans.commands.parsers.IncludeInParser;
import net.apartium.cocoabeans.commands.parsers.exception.AmbiguousMappedKeyResponse;
import net.apartium.cocoabeans.commands.parsers.exception.InvalidNamedArgumentResponse;
import net.apartium.cocoabeans.commands.parsers.exception.NoSuchElementInMapResponse;
import net.apartium.cocoabeans.commands.parsers.option.NamedArgumentParser;

@Command("named")
/* package-private */ class NamedArgumentCommandTest implements CommandNode {

    @IncludeInParser(
            value = "sound-args",
            parser = NamedArgumentParser.class
    )
    static final OptionArgument<Integer> VOLUME =
            NamedArgument.<Integer>option()
                    .form("v")
                    .forms("volume")
                    .usage("Set volume")
                    .parser(new IntParser(0))
                    .defaultValue(() -> 50)
                    .requirement(new PermissionFactory.PermissionImpl(null, "sound.volume"))
                    .build();

    @IncludeInParser("sound-args")
    static final OptionArgument<Float> PITCH =
            NamedArgument.<Float>option()
                    .form("p")
                    .forms("pitch")
                    .usage("Set pitch")
                    .parser(new FloatParser(0))
                    .valueHint("0.5-2.0")
                    .validation(pitch -> {
                        if (pitch < 0.5f || pitch > 2.0f)
                            return new BadCommandResponse(null, null, 0, "Pitch must be between 0.5 and 2.0");

                        return null;
                    })
                    .build();

    @IncludeInParser("sound-args")
    static final FlagArgument LOUD = NamedArgument.flag("l", "loud");

    @IncludeInParser(
            value = "named-args",
            parser = NamedArgumentParser.class
    )
    static final OptionArgument<Integer> NAMED_VOLUME =
            NamedArgument.<Integer>option()
                    .form("v")
                    .forms("volume")
                    .usage("Set volume")
                    .parser(new IntParser(0))
                    .build();

    @IncludeInParser("named-args")
    static final OptionArgument<Float> NAMED_PITCH =
            NamedArgument.<Float>option()
                    .form("pitch")
                    .forms()
                    .usage("Set pitch")
                    .parser(new FloatParser(0))
                    .build();

    @IncludeInParser("named-args")
    static final OptionArgument<Priority> NAMED_PRIORITY =
            NamedArgument.<Priority>option()
                    .form("p")
                    .forms("priority")
                    .usage("Set priority")
                    .parser(new Priority.Parser(0))
                    .build();

    @IncludeInParser("named-args")
    static final FlagArgument NAMED_LOUD = NamedArgument.flag("l", "loud");

    @IncludeInParser("named-args")
    static final FlagArgument NAMED_FAST = NamedArgument.flag("f", "fast");

    @SubCommand("sound <sound-args>")
    public void sound(Sender sender, CommandContext context) {
        sender.sendMessage("Sound!");
        sender.sendMessage("Volume: " + context.option(VOLUME).orDefault());
        sender.sendMessage("Pitch: " + context.option(PITCH).orNull());
        sender.sendMessage("Loud: " + context.flag(LOUD));
    }

    @SubCommand("<named-args>")
    public void named(Sender sender, CommandContext context) {
        OptionArgumentValue<Integer> option = context.option(NAMED_VOLUME);
        sender.sendMessage(
                "volume: " + (option.isSet()
                        ? option.orNull()
                        : "none"
                )
        );

        boolean loud = context.flag(NAMED_LOUD);
        sender.sendMessage("loud: " + loud);

        OptionArgumentValue<Float> pitch = context.option(NAMED_PITCH);
        sender.sendMessage(
                "pitch: " + (pitch.isSet()
                        ? pitch.orNull()
                        : "none"
                )
        );

        boolean fast = context.flag(NAMED_FAST);
        sender.sendMessage("fast: " + fast);

        OptionArgumentValue<Priority> priority = context.option(NAMED_PRIORITY);
        sender.sendMessage(
                "priority: " + (priority.isSet()
                        ? priority.orNull()
                        : "none"
                )
        );
    }

    @SubCommand("<named-args> test")
    public void named2(Sender sender, CommandContext context) {
        sender.sendMessage("test");
        named(sender, context);
    }

    @SubCommand("testB <named-args>")
    public void named3(Sender sender, CommandContext context) {
        sender.sendMessage("test2");
        named(sender, context);
    }

    @ExceptionHandle(InvalidNamedArgumentResponse.InvalidNamedArgumentException.class)
    public void invalidNamedArgument(Sender sender, InvalidNamedArgumentResponse.InvalidNamedArgumentException response) {
        if (response.getReason() instanceof AmbiguousMappedKeyResponse ambiguity) {
            sender.sendMessage("Which one did you mean? [" + String.join(", ", ambiguity.getKeys()) + "]");
            return;
        }

        if (response.getReason() instanceof NoSuchElementInMapResponse noSuchElement) {
            if (noSuchElement.getParser().getClass() == Priority.Parser.class) {
                sender.sendMessage("No such priority: \"" + noSuchElement.getAttempted() + "\"");
                return;
            }
        }

        sender.sendMessage(response.getMessage());
    }

}
