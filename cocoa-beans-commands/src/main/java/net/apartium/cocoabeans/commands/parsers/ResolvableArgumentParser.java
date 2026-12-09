package net.apartium.cocoabeans.commands.parsers;

import org.jetbrains.annotations.ApiStatus;

/**
 * A parser that depends on things that are only known when it is registered, such as other parsers.
 * <p>
 * Implementations are immutable, {@link #resolve(ResolutionContext)} returns a new parser.
 * It is resolved by the command manager on registration, and after each scan of a class or a method.
 * @param <T> type the parser produces
 */
@ApiStatus.AvailableSince("0.0.54")
public interface ResolvableArgumentParser<T> {

    /**
     * Whether there is nothing left to resolve
     * @return true if the parser is ready to be used
     */
    boolean isResolved();

    /**
     * Resolve everything that is left to resolve
     * @param context what can be looked up
     * @return a resolved parser with the same keyword, this parser stays as it was
     * @throws IllegalArgumentException if something can't be resolved
     */
    ArgumentParser<T> resolve(ResolutionContext context);

}
