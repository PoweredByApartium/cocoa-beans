package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;

import java.util.Collection;
import java.util.Set;

/**
 * A parser that can absorb values from fields and methods annotated with {@link IncludeInParser}.
 * <p>
 * Implementations are immutable, {@link #include(Object)} and {@link #include(Collection)} return a new parser.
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
    default ArgumentParser<?> include(V value) {
        return this.include(Set.of(value));
    }

    /**
     * Include several values in this parser, the given collection is never {@code null} nor contains {@code null}
     * @param values values to include
     * @return a new parser that contains everything this parser has, and the given values
     */
    ArgumentParser<?> include(Collection<V> values);

}
