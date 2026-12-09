package net.apartium.cocoabeans.commands.parsers;

import net.apartium.cocoabeans.commands.parsers.factory.IncludeInParserFactory;
import org.jetbrains.annotations.ApiStatus;

import java.lang.annotation.*;

/**
 * Include a value in a parser, every field or method with the same {@link #value()} ends up in the same parser.
 * <p>
 * The annotated element can be a field, or a method without parameters (its return value is used).
 * Both can be static or not, and don't have to be public.
 * The value can be a single value, or a {@link java.util.Collection} of values, all of its elements are included.
 * It can't be {@code null}, nor contain {@code null}, and (each element) must be an instance of
 * {@link IncludableParser#includeType()} of the group's parser.
 * <p>
 * {@link #parser()} needs to be declared on at least one element of the group (field or method),
 * it tells what kind of parser to create. The other elements of the group can leave it out.
 * <pre>{@code
 * @IncludeInParser(value = "sound-args", parser = NamedArgumentParser.class)
 * static final OptionArgument<Integer> VOLUME = ...;
 *
 * @IncludeInParser("sound-args")
 * static final FlagArgument LOUD = NamedArgument.flag("l", "loud");
 *
 * // a collection, or a method, work too
 * @IncludeInParser("sound-args")
 * static List<NamedArgument> extraArguments() {
 *     return List.of(NamedArgument.flag("q", "quiet"));
 * }
 * }</pre>
 * @see IncludableParser
 */
@Target({ElementType.FIELD, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@CommandParserFactory(value = IncludeInParserFactory.class, scope = Scope.ALL)
@ApiStatus.AvailableSince("0.0.54")
public @interface IncludeInParser {

    /**
     * Group name, this is the keyword of the parser that is created
     * @return keyword
     */
    String value();

    /**
     * Kind of parser to create for this group, left unset it means "same as the rest of the group"
     * @return parser class
     */
    Class<? extends IncludableParser> parser() default IncludableParser.class;

    /**
     * Priority of the created parser, read from the element (field or method) that declares {@link #parser()}
     * @return priority
     */
    int priority() default 0;

    /**
     * Whether to build on a parser with the same keyword from a wider layer (the super class or the command manager)
     * instead of starting a new one
     * @return true to extend a wider parser
     */
    boolean inherit() default true;

}
