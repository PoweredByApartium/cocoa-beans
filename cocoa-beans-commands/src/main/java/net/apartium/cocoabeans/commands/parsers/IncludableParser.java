package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;

/**
 * A parser that can absorb values from fields annotated with {@link IncludeInParser}.
 * <p>
 * Implementations are immutable, {@link #include(Object)} returns a new parser.
 * To be used as {@link IncludeInParser#parser()} an implementation also needs a public constructor
 * {@code (String keyword, int priority)} that creates an empty parser.
 * @param <V> type of values this parser can include
 */
@ApiStatus.AvailableSince("0.0.54")
public interface IncludableParser<V> {

    /**
     * Type of values this parser can include
     * @return value type
     */
    Class<V> includeType();

    /**
     * Include a value in this parser
     * @param value value to include
     * @return a new parser that contains everything this parser has, and the given value
     */
    ArgumentParser<?> include(V value);

}
